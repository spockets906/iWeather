package io.github.spockets906.iweather.data.remote

import io.github.spockets906.iweather.core.model.AirQuality
import io.github.spockets906.iweather.core.model.City
import io.github.spockets906.iweather.core.model.HourlyForecast
import io.github.spockets906.iweather.core.model.WeatherReport
import io.github.spockets906.iweather.data.repository.WeatherSource
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class OpenMeteoApi(private val client: OkHttpClient) {
    suspend fun fetchForecast(
        city: City,
        forceRefresh: Boolean = false,
        source: WeatherSource = WeatherSource.XIAOMI,
        caiyunApiKey: String = "",
    ): WeatherReport =
        withContext(Dispatchers.IO) {
            coroutineScope {
                val aqDeferred = async {
                    withTimeoutOrNull(AQI_TIMEOUT_MS) {
                        var result: AirQuality? = null
                        for (attempt in 0 until 2) {
                            if (attempt > 0) delay(800L)
                            result = runCatching { fetchAirQuality(city, forceRefresh) }.getOrNull()
                            if (result != null) break
                        }
                        result
                    }
                }

                if (source == WeatherSource.CAIYUN) {
                    val key = caiyunApiKey.trim()
                    require(key.isNotEmpty()) { "请先填写彩云 API Key" }
                    val body = executeGet(caiyunWeatherUrl(city, key), "彩云天气")
                    val report = CaiyunWeatherParser.parseForecast(body, city)
                    return@coroutineScope report.copy(
                        airQuality = report.airQuality ?: aqDeferred.await(),
                    )
                }

                if (source == WeatherSource.OPEN_METEO) {
                    val body = executeGet(openMeteoForecastUrl(city), "Open-Meteo", bypassCache = forceRefresh)
                    val base = OpenMeteoParser.parseForecast(body, city)
                    return@coroutineScope base.copy(
                        airQuality = base.airQuality ?: aqDeferred.await(),
                    )
                }

                val precipDeferred = async {
                    withTimeoutOrNull(OPTIONAL_EXTRA_TIMEOUT_MS) {
                        runCatching { fetchEnsemblePrecip(city, forceRefresh) }.getOrNull()
                    }
                }

                runCatching {
                    val body = executeGet(xiaomiForecastUrl(city), "小米天气")
                    XiaomiWeatherParser.parseForecast(body, city)
                }.getOrNull()?.let { xm ->
                    val withPrecip = precipDeferred.await()?.let { mergePrecip(xm, it) } ?: xm
                    return@coroutineScope withPrecip.copy(
                        airQuality = withPrecip.airQuality ?: aqDeferred.await(),
                    )
                }

                val body = executeGet(openMeteoForecastUrl(city), "Open-Meteo", bypassCache = forceRefresh)
                val base = OpenMeteoParser.parseForecast(body, city)
                base.copy(
                    airQuality = base.airQuality ?: aqDeferred.await(),
                )
            }
        }

    private class EnsemblePrecip(
        val hourly: Map<String, Pair<Int?, Double?>>,
        val past24Mm: Double?,
    )

    private suspend fun fetchEnsemblePrecip(city: City, forceRefresh: Boolean): EnsemblePrecip = withContext(Dispatchers.IO) {
        val url = HttpUrl.Builder()
            .scheme("https")
            .host("ensemble-api.open-meteo.com")
            .addPathSegments("v1/ensemble")
            .addQueryParameter("latitude", city.latitude.toString())
            .addQueryParameter("longitude", city.longitude.toString())
            .addQueryParameter("hourly", "precipitation")
            .addQueryParameter("models", "gfs_seamless")
            .addQueryParameter("forecast_days", "10")
            .addQueryParameter("past_hours", "24")
            .addQueryParameter("timezone", "auto")
            .build()
        val root = JSONObject(executeGet(url, "Ensemble", bypassCache = forceRefresh))
        val hourlyJson = root.getJSONObject("hourly")
        val times = hourlyJson.getJSONArray("time")
        val mmArr = hourlyJson.optJSONArray("precipitation")
        val memberArrays = ArrayList<org.json.JSONArray>()
        val keys = hourlyJson.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (k.startsWith("precipitation_member")) {
                hourlyJson.optJSONArray(k)?.let { memberArrays.add(it) }
            }
        }
        val map = HashMap<String, Pair<Int?, Double?>>(times.length())
        for (i in 0 until times.length()) {
            val rawMm = if (mmArr != null && i < mmArr.length() && !mmArr.isNull(i)) {
                mmArr.optDouble(i, Double.NaN).takeUnless { it.isNaN() }
            } else null
            var count = 0
            var wet = 0
            for (arr in memberArrays) {
                if (i < arr.length() && !arr.isNull(i)) {
                    val v = arr.optDouble(i, Double.NaN)
                    if (!v.isNaN()) {
                        count++
                        if (v >= 0.1) wet++
                    }
                }
            }
            val prob = if (count > 0) (wet * 100.0 / count).toInt().coerceIn(0, 100) else null
            if (prob != null || rawMm != null) {
                map[times.getString(i).take(16)] = Pair(prob, rawMm)
            }
        }
        val zone = runCatching { ZoneId.of(root.optString("timezone")) }.getOrDefault(ZoneId.of("Asia/Shanghai"))
        val nowKey = LocalDateTime.now(zone).format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"))
        val nowIdx = (0 until times.length()).indexOfFirst { times.getString(it).take(16) == nowKey }.coerceAtLeast(0)
        val pastValues = (maxOf(0, nowIdx - 24) until nowIdx).mapNotNull { i ->
            if (mmArr != null && i < mmArr.length() && !mmArr.isNull(i)) {
                mmArr.optDouble(i, Double.NaN).takeUnless { it.isNaN() }
            } else null
        }
        val pastMm: Double? = if (pastValues.isEmpty()) null else pastValues.sum()
        EnsemblePrecip(map, pastMm)
    }

    private fun mergePrecip(report: WeatherReport, data: EnsemblePrecip): WeatherReport {
        fun mergeHour(h: HourlyForecast): HourlyForecast {
            val p = data.hourly[h.time.take(16)] ?: return h
            return h.copy(
                precipitationProbability = p.first ?: h.precipitationProbability,
                precipitationMm = p.second ?: h.precipitationMm,
            )
        }
        val mergedAll = report.allHourly.map(::mergeHour)
        val mergedHourly = report.hourly.map(::mergeHour)
        val byDate = mergedAll.groupBy { it.time.take(10) }
        val mergedDaily = report.daily.map { d ->
            val hours = byDate[d.date]
            if (hours.isNullOrEmpty()) d else {
                val mms = hours.map { it.precipitationMm }
                d.copy(
                    precipitationProbabilityMax = hours.mapNotNull { it.precipitationProbability }.maxOrNull()
                        ?: d.precipitationProbabilityMax,
                    precipitationSumMm = if (mms.isNotEmpty() && mms.all { it != null }) mms.filterNotNull().sum() else d.precipitationSumMm,
                )
            }
        }
        val pastMm = data.past24Mm ?: report.past24PrecipMm
        return report.copy(
            hourly = mergedHourly,
            allHourly = mergedAll,
            daily = mergedDaily,
            past24PrecipMm = pastMm,
        )
    }

    private fun caiyunWeatherUrl(city: City, token: String): HttpUrl =
        HttpUrl.Builder()
            .scheme("https")
            .host("api.caiyunapp.com")
            .addPathSegment("v2.6")
            .addPathSegment(token)
            .addPathSegment("${city.longitude},${city.latitude}")
            .addPathSegment("weather")
            .addQueryParameter("dailysteps", "15")
            .addQueryParameter("hourlysteps", "240")
            .addQueryParameter("unit", "metric:v2")
            .addQueryParameter("lang", "zh_CN")
            .build()

    private fun xiaomiForecastUrl(city: City): HttpUrl {
        val isChina = city.country.let { it == "中国" || it == "China" || it == "CN" || it.isNullOrBlank() }
        return HttpUrl.Builder()
            .scheme("https")
            .host("weatherapi.market.xiaomi.com")
            .addPathSegments("wtr-v3/weather/all")
            .addQueryParameter("latitude", city.latitude.toString())
            .addQueryParameter("longitude", city.longitude.toString())
            .addQueryParameter("appKey", "weather20151024")
            .addQueryParameter("sign", "zUFJoAR2ZVrDy1vF3D07")
            .addQueryParameter("isGlobal", if (isChina) "false" else "true")
            .addQueryParameter("locale", "zh_cn")
            .build()
    }

    private fun openMeteoForecastUrl(city: City): HttpUrl =
        HttpUrl.Builder()
            .scheme("https")
            .host("api.open-meteo.com")
            .addPathSegments("v1/forecast")
            .addQueryParameter("latitude", city.latitude.toString())
            .addQueryParameter("longitude", city.longitude.toString())
            .addQueryParameter(
                "current",
                "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,weather_code,cloud_cover,pressure_msl,wind_speed_10m,wind_direction_10m,visibility,wind_gusts_10m,dew_point_2m",
            )
            .addQueryParameter(
                "hourly",
                "temperature_2m,apparent_temperature,precipitation_probability,precipitation,weather_code,is_day,uv_index,wind_speed_10m,wind_gusts_10m,relative_humidity_2m,dew_point_2m,pressure_msl,visibility",
            )
            .addQueryParameter(
                "daily",
                "weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,uv_index_max,precipitation_probability_max,wind_speed_10m_max,precipitation_sum,wind_gusts_10m_max,daylight_duration",
            )
            .addQueryParameter("timezone", "auto")
            .addQueryParameter("forecast_days", "10")
            .addQueryParameter("past_hours", "24")
            .build()

    private suspend fun fetchAirQuality(city: City, forceRefresh: Boolean = false) = withContext(Dispatchers.IO) {
        val url = HttpUrl.Builder()
            .scheme("https")
            .host("air-quality-api.open-meteo.com")
            .addPathSegments("v1/air-quality")
            .addQueryParameter("latitude", city.latitude.toString())
            .addQueryParameter("longitude", city.longitude.toString())
            .addQueryParameter(
                "current",
                "pm10,pm2_5,carbon_monoxide,nitrogen_dioxide,sulphur_dioxide,ozone,us_aqi",
            )
            .addQueryParameter("timezone", "auto")
            .build()
        OpenMeteoParser.parseAirQuality(executeGet(url, "Open-Meteo AirQuality", bypassCache = forceRefresh))
    }

    suspend fun searchCities(query: String): List<City> {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return emptyList()
        return withContext(Dispatchers.IO) {
            val url = HttpUrl.Builder()
                .scheme("https")
                .host("geocoding-api.open-meteo.com")
                .addPathSegments("v1/search")
                .addQueryParameter("name", trimmed)
                .addQueryParameter("count", "12")
                .addQueryParameter("language", "zh")
                .addQueryParameter("format", "json")
                .build()
            OpenMeteoParser.parseCities(executeGet(url))
        }
    }

    private suspend fun executeGet(
        url: HttpUrl,
        label: String = "Open-Meteo",
        bypassCache: Boolean = false,
    ): String {
        val request = Request.Builder().url(url)
            .apply { if (bypassCache) header("Cache-Control", "no-cache") }
            .get()
            .build()
        return suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) continuation.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use {
                        if (!continuation.isActive) return
                        if (!it.isSuccessful) {
                            continuation.resumeWithException(
                                IOException("${label} 请求失败：HTTP ${it.code}")
                            )
                            return
                        }
                        val body = it.body?.string()
                        if (body.isNullOrBlank()) {
                            continuation.resumeWithException(IOException("天气接口返回为空"))
                        } else {
                            continuation.resume(body)
                        }
                    }
                }
            })
        }
    }

    private companion object {
        const val OPTIONAL_EXTRA_TIMEOUT_MS = 3_000L
        const val AQI_TIMEOUT_MS = 7_000L
    }
}
