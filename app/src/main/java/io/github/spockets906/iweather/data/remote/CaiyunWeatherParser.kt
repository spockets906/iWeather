package io.github.spockets906.iweather.data.remote

import io.github.spockets906.iweather.core.model.AirQuality
import io.github.spockets906.iweather.core.model.City
import io.github.spockets906.iweather.core.model.CurrentWeather
import io.github.spockets906.iweather.core.model.DailyForecast
import io.github.spockets906.iweather.core.model.HourlyForecast
import io.github.spockets906.iweather.core.model.WeatherReport
import io.github.spockets906.iweather.core.weather.ChinaAqiCalculator
import io.github.spockets906.iweather.core.weather.WmoWeatherMapper
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

object CaiyunWeatherParser {
    private val hourFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH")
    private val dateFmt: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun parseForecast(body: String, city: City): WeatherReport {
        val root = JSONObject(body)
        if (root.optString("status") != "ok") {
            val err = root.optString("error").takeIf { it.isNotBlank() } ?: "彩云接口返回失败"
            throw IllegalArgumentException(err)
        }
        val result = root.optJSONObject("result") ?: throw IllegalArgumentException("彩云返回缺少 result")
        val rt = result.optJSONObject("realtime") ?: throw IllegalArgumentException("彩云返回缺少实时天气")
        val fd = result.optJSONObject("daily") ?: JSONObject()
        val fh = result.optJSONObject("hourly") ?: JSONObject()

        val tzId = root.optString("timezone").takeIf { it.isNotBlank() }
            ?: city.timezone
            ?: ZoneId.getAvailableZoneIds().firstOrNull {
                ZoneId.of(it).rules.getOffset(Instant.now()).totalSeconds == root.optInt("tzshift", 28800)
            }
            ?: "Asia/Shanghai"
        val zone = runCatching { ZoneId.of(tzId) }.getOrDefault(ZoneId.of("Asia/Shanghai"))
        val now = ZonedDateTime.now(zone)
        val nowKey = now.toLocalDateTime().format(hourFmt)
        val todayStr = now.toLocalDate().toString()

        val astroMap = HashMap<String, Pair<String?, String?>>()
        val astroArr = fd.optJSONArray("astro")
        if (astroArr != null) {
            for (i in 0 until astroArr.length()) {
                val item = astroArr.optJSONObject(i) ?: continue
                val d = localDateKey(item.optString("date")) ?: continue
                astroMap[d] = Pair(item.optJSONObject("sunrise")?.optString("time"), item.optJSONObject("sunset")?.optString("time"))
            }
        }
        val todaySr = astroMap[todayStr]?.first
        val todaySs = astroMap[todayStr]?.second

        val tempArr = fd.optJSONArray("temperature") ?: JSONArray()
        data class RawDay(
            val date: String,
            val maxT: Double?,
            val minT: Double?,
            val wmo: Int,
            val prob: Int?,
            val windMax: Double?,
            val uv: Double? = null,
        )
        val skyconArr = fd.optJSONArray("skycon")
        val precipArr = fd.optJSONArray("precipitation")
        val windArr = fd.optJSONArray("wind")
        val rawDays = ArrayList<RawDay>()
        for (i in 0 until tempArr.length()) {
            val item = tempArr.optJSONObject(i) ?: continue
            val d = localDateKey(item.optString("date")) ?: continue
            if (LocalDate.parse(d).isBefore(now.toLocalDate())) continue
            val skyObj = skyconArr?.optJSONObject(i)
            val skyDateMatch = localDateKey(skyObj?.optString("date")) == d
            val skycon = (if (skyDateMatch) skyObj?.optString("value") else null)
                ?: skyconByDate(skyconArr, d)
            val wmo = skyconToWmo(skycon) ?: -1
            val pItem = findDailyItem(precipArr, d)
            val prob = pItem?.optNullableDouble("probability")?.roundToInt()?.coerceIn(0, 100)
            val wItem = findDailyItem(windArr, d)
            val windMax = wItem?.optJSONObject("max")?.optNullableDouble("speed")
            rawDays.add(RawDay(d, item.optNullableDouble("max"), item.optNullableDouble("min"), wmo, prob, windMax))
            if (rawDays.size >= 15) break
        }
        if (rawDays.isEmpty()) throw IllegalArgumentException("彩云返回缺少逐日预报")

        val hTemp = HashMap<String, Double>()
        val hFeels = HashMap<String, Double>()
        val hHum = HashMap<String, Int>()
        val hPres = HashMap<String, Double>()
        val hVis = HashMap<String, Double>()
        val hProb = HashMap<String, Int>()
        val hPrecip = HashMap<String, Double>()
        val hWmo = HashMap<String, Int>()
        val hWindSpeed = HashMap<String, Double>()
        val hWindDir = HashMap<String, Int>()

        putHourlyValues(fh.optJSONArray("temperature"), zone, hourFmt) { k, v -> hTemp[k] = v }
        putHourlyValues(fh.optJSONArray("apparent_temperature"), zone, hourFmt) { k, v -> hFeels[k] = v }
        putHourlyValues(fh.optJSONArray("humidity"), zone, hourFmt) { k, v ->
            hHum[k] = (v * 100).roundToInt().coerceIn(0, 100)
        }
        putHourlyValues(fh.optJSONArray("pressure"), zone, hourFmt) { k, v ->
            hPres[k] = v / 100.0
        }
        putHourlyValues(fh.optJSONArray("visibility"), zone, hourFmt) { k, v -> hVis[k] = v }

        fh.optJSONArray("precipitation")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val key = localHourKey(obj.optString("datetime"), zone) ?: continue
                obj.optNullableDouble("probability")?.let { hProb[key] = it.roundToInt().coerceIn(0, 100) }
                obj.optNullableDouble("value")?.let { hPrecip[key] = it }
            }
        }
        fh.optJSONArray("skycon")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val key = localHourKey(obj.optString("datetime"), zone) ?: continue
                skyconToWmo(obj.optString("value"))?.let { hWmo[key] = it }
            }
        }
        fh.optJSONArray("wind")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val key = localHourKey(obj.optString("datetime"), zone) ?: continue
                obj.optJSONObject("value")?.let { w ->
                    w.optNullableDouble("speed")?.let { hWindSpeed[key] = it }
                    w.optNullableDouble("direction")?.let { hWindDir[key] = it.roundToInt() }
                }
                obj.optNullableDouble("speed")?.let { hWindSpeed[key] = it }
                obj.optNullableDouble("direction")?.let { hWindDir[key] = it.roundToInt() }
            }
        }

        val curTemp = rt.optNullableDouble("temperature")
            ?: hTemp[nowKey]
            ?: throw IllegalArgumentException("彩云返回缺少当前温度")
        val windJson = rt.optJSONObject("wind")
        val curWindSpeed = windJson?.optNullableDouble("speed")
        val curWindDir = windJson?.optNullableDouble("direction")?.roundToInt()
        val curHum = rt.optNullableDouble("humidity")?.let { (it * 100).roundToInt().coerceIn(0, 100) }
        val curFeels = rt.optNullableDouble("apparent_temperature")
        val curPressure = rt.optNullableDouble("pressure")?.div(100.0)
        val curVis = rt.optNullableDouble("visibility")
        val curCloud = rt.optNullableDouble("cloudrate")?.let { (it * 100).roundToInt().coerceIn(0, 100) }
        val curPrecip = rt.optJSONObject("precipitation")?.optJSONObject("local")?.optNullableDouble("intensity")
        val curWmo = skyconToWmo(rt.optString("skycon")) ?: hWmo[nowKey] ?: -1
        val curMinOfDay = now.hour * 60 + now.minute
        val curIsDay = isDayMinutes(curMinOfDay, todaySr, todaySs)

        val allHourly = ArrayList<HourlyForecast>()
        for (day in rawDays) {
            for (h in 0..23) {
                val key = String.format(Locale.US, "%sT%02d", day.date, h)
                val isCurrentHour = key == nowKey
                if (day.date == todayStr && h < now.hour) continue
                val isDay = isDayMinutes(h * 60 + 30, astroMap[day.date]?.first, astroMap[day.date]?.second)
                val wmo = if (isCurrentHour) curWmo else hWmo[key] ?: -1
                allHourly.add(
                    HourlyForecast(
                        time = "$key:00",
                        label = if (isCurrentHour) "现在" else "${h}时",
                        temperature = if (isCurrentHour) curTemp else hTemp[key],
                        precipitationProbability = hProb[key],
                        weatherCode = wmo,
                        isDay = isDay,
                        condition = WmoWeatherMapper.toCondition(wmo),
                        windSpeedKmh = if (isCurrentHour) curWindSpeed ?: hWindSpeed[key] else hWindSpeed[key],
                        windGustKmh = null,
                        precipitationMm = hPrecip[key],
                        uvIndex = null,
                        humidity = if (isCurrentHour) curHum ?: hHum[key] else hHum[key],
                        dewPointC = null,
                        pressureHpa = if (isCurrentHour) curPressure ?: hPres[key] else hPres[key],
                        visibilityKm = if (isCurrentHour) curVis ?: hVis[key] else hVis[key],
                        apparentTemperature = if (isCurrentHour) curFeels ?: hFeels[key] else hFeels[key],
                        windDirectionDeg = if (isCurrentHour) curWindDir ?: hWindDir[key] else hWindDir[key],
                    )
                )
            }
        }
        val hourly24 = allHourly.take(24)
        val byDate = allHourly.groupBy { it.time.take(10) }

        val daily = rawDays.mapIndexed { idx, day ->
            val hours = byDate[day.date].orEmpty()
            val mms = hours.mapNotNull { it.precipitationMm }
            val prob = day.prob ?: hours.mapNotNull { it.precipitationProbability }.maxOrNull()
            val sr = astroMap[day.date]?.first
            val ss = astroMap[day.date]?.second
            val srMin = sr?.let { clockMin(it) }
            val ssMin = ss?.let { clockMin(it) }
            DailyForecast(
                date = day.date,
                dayLabel = if (idx == 0 || day.date == todayStr) "今天" else chineseWeekday(day.date),
                weatherCode = day.wmo,
                condition = WmoWeatherMapper.toCondition(day.wmo),
                minTemp = day.minT,
                maxTemp = day.maxT,
                precipitationProbabilityMax = prob,
                sunrise = sr,
                sunset = ss,
                uvIndexMax = null,
                windSpeedMaxKmh = day.windMax ?: hours.mapNotNull { it.windSpeedKmh }.maxOrNull(),
                precipitationSumMm = if (mms.isNotEmpty()) mms.sum() else null,
                windGustMaxKmh = null,
                daylightDurationSec = if (srMin != null && ssMin != null) ((ssMin - srMin).coerceAtLeast(0) * 60).toLong() else null,
            )
        }

        val current = CurrentWeather(
            temperature = curTemp,
            apparentTemperature = curFeels,
            humidity = curHum,
            windSpeedKmh = curWindSpeed,
            windDirectionDeg = curWindDir,
            pressureHpa = curPressure,
            visibilityKm = curVis,
            uvIndex = null,
            isDay = curIsDay,
            precipitationMm = curPrecip,
            cloudCoverPercent = curCloud,
            weatherCode = curWmo,
            condition = WmoWeatherMapper.toCondition(curWmo),
            windGustKmh = null,
            dewPointC = null,
        )

        return WeatherReport(
            city = city.copy(timezone = zone.id),
            current = current,
            hourly = hourly24,
            daily = daily,
            timezone = zone.id,
            fetchedAtEpochMs = System.currentTimeMillis(),
            airQuality = parseAirQuality(rt.optJSONObject("air_quality")),
            climate = null,
            allHourly = allHourly,
            past24PrecipMm = null,
        )
    }

    private fun parseAirQuality(aq: JSONObject?): AirQuality? {
        if (aq == null) return null
        val pm25 = aq.optNullableDouble("pm25")
        val pm10 = aq.optNullableDouble("pm10")
        val o3 = aq.optNullableDouble("o3")
        val no2 = aq.optNullableDouble("no2")
        val so2 = aq.optNullableDouble("so2")
        val coUgM3 = aq.optNullableDouble("co")?.times(1000.0)
        val chnAqi = aq.optJSONObject("aqi")?.optNullableDouble("chn")?.roundToInt()
            ?: aq.optNullableDouble("aqi")?.roundToInt()
        val calc = ChinaAqiCalculator.fromConcentrations(pm25, pm10, o3, no2, so2, coUgM3)
        if (chnAqi == null) return if (pm25 == null && pm10 == null) null else calc
        return calc.copy(
            aqi = chnAqi.coerceIn(0, 500),
            levelLabel = ChinaAqiCalculator.levelLabel(chnAqi.coerceIn(0, 500)),
        )
    }

    private fun skyconToWmo(skycon: String?): Int? = when (skycon) {
        "CLEAR_DAY", "CLEAR_NIGHT" -> 0
        "PARTLY_CLOUDY_DAY", "PARTLY_CLOUDY_NIGHT" -> 2
        "CLOUDY" -> 3
        "LIGHT_HAZE", "MODERATE_HAZE", "HEAVY_HAZE", "FOG" -> 45
        "LIGHT_RAIN" -> 61
        "MODERATE_RAIN" -> 63
        "HEAVY_RAIN" -> 65
        "STORM_RAIN" -> 82
        "LIGHT_SNOW" -> 71
        "MODERATE_SNOW" -> 73
        "HEAVY_SNOW" -> 75
        "STORM_SNOW" -> 86
        "SLEET" -> 66
        "HAIL" -> 96
        "THUNDER_SHOWER", "THUNDERSTORM" -> 95
        "DUST", "SAND" -> 45
        else -> null
    }

    private fun findDailyItem(arr: JSONArray?, date: String): JSONObject? {
        if (arr == null) return null
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            if (localDateKey(obj.optString("date")) == date || localDateKey(obj.optString("datetime")) == date) return obj
        }
        return null
    }

    private fun skyconByDate(arr: JSONArray?, date: String): String? {
        if (arr == null) return null
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            if (localDateKey(obj.optString("date")) == date || localDateKey(obj.optString("datetime")) == date) {
                return obj.optString("value")
            }
        }
        return null
    }

    private inline fun putHourlyValues(arr: JSONArray?, zone: ZoneId, fmt: DateTimeFormatter, crossinline put: (String, Double) -> Unit) {
        if (arr == null) return
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val key = localHourKey(obj.optString("datetime"), zone) ?: continue
            val v = obj.optNullableDouble("value") ?: continue
            put(key, v)
        }
    }

    private fun localDateKey(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        if (raw.length >= 10 && raw[4] == '-' && raw[7] == '-') return raw.substring(0, 10)
        return null
    }

    private fun localHourKey(raw: String?, zone: ZoneId): String? {
        if (raw.isNullOrBlank()) return null
        if (raw.length >= 13 && raw[4] == '-' && raw[10] == 'T') {
            return "${raw.substring(0, 10)}T${raw.substring(11, 13)}"
        }
        return runCatching {
            OffsetDateTime.parse(raw).toInstant().atZone(zone).toLocalDateTime().format(hourFmt)
        }.getOrNull()
    }

    private fun JSONObject.optNullableDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        return optString(key).toDoubleOrNull()
    }

    private fun isDayMinutes(minOfDay: Int, sunrise: String?, sunset: String?): Boolean {
        val sr = sunrise?.let { clockMin(it) } ?: 360
        val ss = sunset?.let { clockMin(it) } ?: 1080
        return minOfDay in sr until ss
    }

    private fun clockMin(hm: String): Int? {
        val parts = hm.split(':')
        if (parts.size < 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        return h * 60 + m
    }

    private fun chineseWeekday(date: String): String = when (LocalDate.parse(date, dateFmt).dayOfWeek.value) {
        1 -> "周一"
        2 -> "周二"
        3 -> "周三"
        4 -> "周四"
        5 -> "周五"
        6 -> "周六"
        else -> "周日"
    }
}
