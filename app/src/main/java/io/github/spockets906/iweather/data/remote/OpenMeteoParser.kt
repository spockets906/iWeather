package io.github.spockets906.iweather.data.remote

import io.github.spockets906.iweather.core.model.AirQuality
import io.github.spockets906.iweather.core.model.City
import io.github.spockets906.iweather.core.model.CurrentWeather
import io.github.spockets906.iweather.core.model.DailyForecast
import io.github.spockets906.iweather.core.model.HistoricalClimate
import io.github.spockets906.iweather.core.model.HourlyForecast
import io.github.spockets906.iweather.core.model.WeatherReport
import io.github.spockets906.iweather.core.weather.ChinaAqiCalculator
import io.github.spockets906.iweather.core.weather.WmoWeatherMapper
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object OpenMeteoParser {
    fun parseForecast(
        body: String,
        city: City,
        fetchedAtEpochMs: Long = System.currentTimeMillis(),
    ): WeatherReport {
        val root = JSONObject(body)
        val currentJson = root.getJSONObject("current")
        val timezone = root.optString("timezone", city.timezone ?: "Asia/Shanghai")
        val hourlyJson = root.getJSONObject("hourly")
        val dailyJson = root.getJSONObject("daily")

        val hourlyTimes = hourlyJson.getJSONArray("time")
        val currentTime = currentJson.optString("time")
        val rawCurrentIndex = findCurrentHourIndex(hourlyTimes, currentTime)
        var validCount = 0
        for (i in 0 until hourlyTimes.length()) {
            if (hourlyJson.optDoubleAt("temperature_2m", i) != null) validCount = i + 1
        }
        val currentIndex = rawCurrentIndex.coerceIn(0, (validCount - 1).coerceAtLeast(0))

        fun hourlyAt(i: Int): HourlyForecast {
            val time = hourlyTimes.getString(i)
            val code = hourlyJson.optIntAt("weather_code", i)
            val isDay = (hourlyJson.optIntAt("is_day", i) ?: 1) == 1
            val hour = time.substringAfter('T', "").take(2).toIntOrNull() ?: 0
            return HourlyForecast(
                time = time,
                label = if (i == currentIndex) "现在" else "${hour}时",
                temperature = hourlyJson.optDoubleAt("temperature_2m", i),
                precipitationProbability = hourlyJson.optIntAt("precipitation_probability", i),
                weatherCode = code ?: -1,
                isDay = isDay,
                condition = WmoWeatherMapper.toCondition(code ?: -1),
                windSpeedKmh = hourlyJson.optDoubleAt("wind_speed_10m", i),
                windGustKmh = hourlyJson.optDoubleAt("wind_gusts_10m", i),
                precipitationMm = hourlyJson.optDoubleAt("precipitation", i),
                uvIndex = hourlyJson.optDoubleAt("uv_index", i),
                humidity = hourlyJson.optIntAt("relative_humidity_2m", i),
                dewPointC = hourlyJson.optDoubleAt("dew_point_2m", i),
                pressureHpa = hourlyJson.optDoubleAt("pressure_msl", i),
                visibilityKm = hourlyJson.optDoubleAt("visibility", i)?.div(1000.0),
                apparentTemperature = hourlyJson.optDoubleAt("apparent_temperature", i),
                windDirectionDeg = hourlyJson.optIntAt("wind_direction_10m", i),
            )
        }

        val curTempFallback = currentJson.optNullableDouble("temperature_2m")
            ?: throw IllegalArgumentException("Open-Meteo 返回缺少当前温度")
        val allHourly = buildList {
            for (i in 0 until validCount) {
                add(hourlyAt(i))
            }
        }
        val hourly = allHourly.drop(currentIndex).take(24)

        val dailyDates = dailyJson.getJSONArray("time")
        val daily = buildList {
            for (i in 0 until dailyDates.length()) {
                val date = dailyDates.optString(i, "")
                if (date.isBlank()) continue
                val code = dailyJson.optIntAt("weather_code", i)
                add(
                    DailyForecast(
                        date = date,
                        dayLabel = if (i == 0) "今天" else chineseWeekday(date),
                        weatherCode = code ?: -1,
                        condition = WmoWeatherMapper.toCondition(code ?: -1),
                        minTemp = dailyJson.optDoubleAt("temperature_2m_min", i),
                        maxTemp = dailyJson.optDoubleAt("temperature_2m_max", i),
                        precipitationProbabilityMax = dailyJson.optIntAt("precipitation_probability_max", i),
                        sunrise = dailyJson.optStringAt("sunrise", i)?.substringAfter('T', "")?.takeIf { it.isNotBlank() },
                        sunset = dailyJson.optStringAt("sunset", i)?.substringAfter('T', "")?.takeIf { it.isNotBlank() },
                        uvIndexMax = dailyJson.optDoubleAt("uv_index_max", i),
                        windSpeedMaxKmh = dailyJson.optDoubleAt("wind_speed_10m_max", i),
                        precipitationSumMm = dailyJson.optDoubleAt("precipitation_sum", i),
                        windGustMaxKmh = dailyJson.optDoubleAt("wind_gusts_10m_max", i),
                        daylightDurationSec = dailyJson.optDoubleAt("daylight_duration", i)?.toLong(),
                    )
                )
            }
        }

        val resolvedCity = city.copy(timezone = timezone)
        val curCode = currentJson.optNullableDouble("weather_code")?.toInt()
        val current = CurrentWeather(
            temperature = curTempFallback,
            apparentTemperature = currentJson.optNullableDouble("apparent_temperature"),
            humidity = currentJson.optNullableInt("relative_humidity_2m"),
            windSpeedKmh = currentJson.optNullableDouble("wind_speed_10m"),
            windDirectionDeg = currentJson.optNullableInt("wind_direction_10m"),
            pressureHpa = currentJson.optNullableDouble("pressure_msl"),
            visibilityKm = currentJson.optNullableDouble("visibility")?.div(1000.0),
            uvIndex = currentJson.optNullableDouble("uv_index") ?: hourlyJson.optDoubleAt("uv_index", currentIndex),
            isDay = currentJson.optInt("is_day", 1) == 1,
            precipitationMm = currentJson.optNullableDouble("precipitation"),
            cloudCoverPercent = currentJson.optNullableInt("cloud_cover"),
            weatherCode = curCode ?: -1,
            condition = WmoWeatherMapper.toCondition(curCode ?: -1),
            windGustKmh = currentJson.optNullableDouble("wind_gusts_10m"),
            dewPointC = currentJson.optNullableDouble("dew_point_2m"),
        )

        val pastValues = (maxOf(0, currentIndex - 24) until currentIndex)
            .mapNotNull { hourlyJson.optDoubleAt("precipitation", it) }
        val pastPrecip: Double? = if (pastValues.isEmpty()) null else pastValues.sum()

        return WeatherReport(
            city = resolvedCity,
            current = current,
            hourly = hourly,
            daily = daily,
            timezone = timezone,
            fetchedAtEpochMs = fetchedAtEpochMs,
            allHourly = allHourly,
            past24PrecipMm = pastPrecip,
        )
    }

    fun parseAirQuality(body: String): AirQuality? {
        val current = JSONObject(body).optJSONObject("current") ?: return null
        val pm25 = current.optNullableDouble("pm2_5")
        val pm10 = current.optNullableDouble("pm10")
        val o3 = current.optNullableDouble("ozone")
        val no2 = current.optNullableDouble("nitrogen_dioxide")
        val so2 = current.optNullableDouble("sulphur_dioxide")
        val co = current.optNullableDouble("carbon_monoxide")
        if (listOf(pm25, pm10, o3, no2, so2, co).all { it == null }) {
            val fallbackAqi = current.optNullableDouble("us_aqi")?.let { Math.round(it).toInt().coerceIn(0, 500) } ?: return null
            return AirQuality(
                aqi = fallbackAqi,
                levelLabel = ChinaAqiCalculator.levelLabel(fallbackAqi),
                primaryPollutant = null,
                pm25 = null,
                pm10 = null,
                ozone = null,
                no2 = null,
                so2 = null,
                coUgM3 = null,
            )
        }
        return ChinaAqiCalculator.fromConcentrations(pm25, pm10, o3, no2, so2, co)
    }

    fun parseClimateArchive(body: String): HistoricalClimate {
        val daily = JSONObject(body).optJSONObject("daily") ?: return HistoricalClimate()
        val times = daily.optJSONArray("time") ?: return HistoricalClimate()
        val maxTemps = daily.optJSONArray("temperature_2m_max")
        val precips = daily.optJSONArray("precipitation_sum")
        val tempBuckets = HashMap<String, MutableList<Double>>()
        val precipBuckets = HashMap<String, MutableList<Double>>()
        for (i in 0 until times.length()) {
            val t = maxTemps?.let { arr -> if (i < arr.length() && !arr.isNull(i)) arr.optDouble(i, Double.NaN) else Double.NaN } ?: Double.NaN
            val p = precips?.let { arr -> if (i < arr.length() && !arr.isNull(i)) arr.optDouble(i, Double.NaN) else Double.NaN } ?: Double.NaN
            if (!t.isNaN() || !p.isNaN()) {
                val date = try {
                    LocalDate.parse(times.getString(i))
                } catch (_: Exception) {
                    continue
                }
                val key = "${date.monthValue}-${date.dayOfMonth}"
                if (!t.isNaN()) tempBuckets.getOrPut(key) { ArrayList() }.add(t)
                if (!p.isNaN()) precipBuckets.getOrPut(key) { ArrayList() }.add(p)
            }
        }
        val maxMap = tempBuckets.mapValues { (_, v) -> v.average() }
        val pMap = precipBuckets.mapValues { (_, v) -> v.average() }
        return HistoricalClimate(maxTempByMonthDay = maxMap, precipByMonthDay = pMap)
    }

    fun parseCities(body: String): List<City> {
        val results = JSONObject(body).optJSONArray("results") ?: return emptyList()
        return buildList {
            for (i in 0 until results.length()) {
                val item = results.getJSONObject(i)
                val lat = item.getDouble("latitude")
                val lon = item.getDouble("longitude")
                add(
                    City(
                        id = City.createId(lat, lon),
                        name = item.optString("name", "未知城市"),
                        admin1 = item.optString("admin1").takeIf { it.isNotBlank() && it != "null" },
                        country = item.optString("country").takeIf { it.isNotBlank() && it != "null" },
                        latitude = lat,
                        longitude = lon,
                        timezone = item.optString("timezone").takeIf { it.isNotBlank() },
                    )
                )
            }
        }
    }

    private fun findCurrentHourIndex(times: JSONArray, currentTime: String): Int {
        for (i in 0 until times.length()) {
            if (times.getString(i) == currentTime) return i
        }
        val hourPrefix = currentTime.take(13)
        for (i in 0 until times.length()) {
            if (times.getString(i).take(13) == hourPrefix) return i
        }
        return 0
    }

    private fun chineseWeekday(date: String): String = when (
        LocalDate.parse(date, DateTimeFormatter.ISO_LOCAL_DATE).dayOfWeek.value
    ) {
        1 -> "周一"
        2 -> "周二"
        3 -> "周三"
        4 -> "周四"
        5 -> "周五"
        6 -> "周六"
        else -> "周日"
    }

    private fun JSONObject.optNullableDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        return optDouble(key, Double.NaN).takeUnless { it.isNaN() }
    }

    private fun JSONObject.optDoubleAt(key: String, index: Int): Double? {
        val arr = optJSONArray(key) ?: return null
        if (index >= arr.length() || arr.isNull(index)) return null
        return arr.optDouble(index, Double.NaN).takeUnless { it.isNaN() }
    }

    private fun JSONObject.optIntAt(key: String, index: Int): Int? {
        val arr = optJSONArray(key) ?: return null
        if (index >= arr.length() || arr.isNull(index)) return null
        return arr.optString(index, null)?.toDoubleOrNull()?.toInt()
    }

    private fun JSONObject.optNullableInt(key: String): Int? =
        optNullableDouble(key)?.toInt()

    private fun JSONObject.optStringAt(key: String, index: Int): String? {
        val arr = optJSONArray(key) ?: return null
        if (index >= arr.length() || arr.isNull(index)) return null
        return arr.optString(index, null)
    }
}
