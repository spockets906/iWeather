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
import kotlin.math.max
import kotlin.math.roundToInt

object XiaomiWeatherParser {
    private val hourFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH")
    private val dateFmt: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun parseForecast(body: String, city: City): WeatherReport {
        val root = JSONObject(body)
        val currentJson = root.optJSONObject("current")
            ?: throw IllegalArgumentException("小米天气返回缺少 current")
        val tempValue = currentJson.optJSONObject("temperature")?.optString("value").orEmpty()
        val curTemp = tempValue.toDoubleOrNull()
            ?: throw IllegalArgumentException("小米天气返回缺少温度")

        val curPub = parseOdt(currentJson.optString("pubTime"))
        val offset = curPub?.offset ?: ZoneOffset.ofHours(8)
        val zone = resolveZone(city.timezone, offset)
        val localNow = ZonedDateTime.now(zone)
        val today = curPub?.atZoneSameInstant(zone)?.toLocalDate() ?: localNow.toLocalDate()
        val nowHour = localNow.hour

        val fd = root.optJSONObject("forecastDaily") ?: JSONObject()
        val fh = root.optJSONObject("forecastHourly") ?: JSONObject()

        val srArr = fd.optJSONObject("sunRiseSet")?.optJSONArray("value")
        val tempArr = fd.optJSONObject("temperature")?.optJSONArray("value") ?: JSONArray()
        val weatherArr = fd.optJSONObject("weather")?.optJSONArray("value") ?: JSONArray()
        val probArr = fd.optJSONObject("precipitationProbability")?.optJSONArray("value")
        val windSpeedObj = fd.optJSONObject("wind")?.optJSONObject("speed")?.optJSONArray("value")

        data class RawDay(
            val date: String,
            val maxT: Double?,
            val minT: Double?,
            val fromWmo: Int,
            val toWmo: Int,
            val sunrise: String?,
            val sunset: String?,
            val prob: Int?,
            val windMax: Double?,
        )

        val rawDays = ArrayList<RawDay>()
        for (i in 0 until tempArr.length()) {
            val item = tempArr.optJSONObject(i) ?: continue
            val sr = srArr?.optJSONObject(i)
            val fromIso = sr?.optString("from").orEmpty()
            val toIso = sr?.optString("to").orEmpty()
            val date = fromIso.takeIf { it.length >= 10 }?.substring(0, 10)
                ?: today.plusDays(rawDays.size.toLong()).toString()
            val d = runCatching { LocalDate.parse(date) }.getOrNull() ?: continue
            if (d.isBefore(today)) continue
            val maxT = item.optString("from").toDoubleOrNull()
            val minT = item.optString("to").toDoubleOrNull()
            val wObj = weatherArr.optJSONObject(i)
            val fromCode = wObj?.optString("from")?.toIntOrNull()
            val toCode = wObj?.optString("to")?.toIntOrNull() ?: fromCode
            val fromWmo = xiaomiToWmo(fromCode) ?: -1
            val toWmo = xiaomiToWmo(toCode) ?: -1
            val prob = probArr?.opt(i)?.toString()?.toDoubleOrNull()?.roundToInt()?.coerceIn(0, 100)
            val ws = windSpeedObj?.optJSONObject(i)
            val windMax = listOfNotNull(
                ws?.optString("from")?.toDoubleOrNull(),
                ws?.optString("to")?.toDoubleOrNull(),
            ).maxOrNull()
            val sunrise = clockHm(fromIso)
            val sunset = clockHm(toIso)
            rawDays.add(RawDay(date, maxT, minT, fromWmo, toWmo, sunrise, sunset, prob, windMax))
            if (rawDays.size >= 10) break
        }
        if (rawDays.isEmpty()) throw IllegalArgumentException("小米天气返回缺少逐日预报")

        // 三个数组各自有 pubTime/datetime，分别按本地小时键对齐，避免错位。
        val fhTempObj = fh.optJSONObject("temperature")
        val fhTemps = fhTempObj?.optJSONArray("value")
        val fhWeatherObj = fh.optJSONObject("weather")
        val fhWeather = fhWeatherObj?.optJSONArray("value")
        val fhWind = fh.optJSONObject("wind")?.optJSONArray("value")

        val tempByKey = HashMap<String, Double>()
        val wmoByKey = HashMap<String, Int>()
        val windByKey = HashMap<String, Pair<Double?, Int?>>()

        val fhTempPub = parseOdt(fhTempObj?.optString("pubTime").orEmpty())
        if (fhTemps != null && fhTempPub != null) {
            for (i in 0 until fhTemps.length()) {
                val t = fhTemps.opt(i)?.toString()?.toDoubleOrNull() ?: continue
                val odt = parseOdt(fhTemps.optJSONObject(i)?.optString("datetime")) ?: (fhTempPub.plusHours(i.toLong()))
                tempByKey[odt.atZoneSameInstant(zone).toLocalDateTime().format(hourFmt)] = t
            }
        }
        val fhWeatherPub = parseOdt(fhWeatherObj?.optString("pubTime").orEmpty())
        if (fhWeather != null && fhWeatherPub != null) {
            for (i in 0 until fhWeather.length()) {
                val cell = fhWeather.opt(i)
                val cellObj = cell as? JSONObject
                val xmCode = (cellObj?.optString("value") ?: cell?.toString())?.toIntOrNull() ?: continue
                val wmo = xiaomiToWmo(xmCode) ?: continue
                val odt = parseOdt(cellObj?.optString("datetime")) ?: fhWeatherPub.plusHours(i.toLong())
                wmoByKey[odt.atZoneSameInstant(zone).toLocalDateTime().format(hourFmt)] = wmo
            }
        }
        if (fhWind != null) {
            for (i in 0 until fhWind.length()) {
                val wObj = fhWind.optJSONObject(i) ?: continue
                val odt = parseOdt(wObj.optString("datetime")) ?: continue
                val key = odt.atZoneSameInstant(zone).toLocalDateTime().format(hourFmt)
                val speed = wObj.optString("speed").toDoubleOrNull()
                val dir = wObj.optString("direction").toDoubleOrNull()?.roundToInt()
                windByKey[key] = Pair(speed, dir)
            }
        }

        val baseAir = parseAirQuality(body)
        val curHum = currentJson.optJSONObject("humidity")?.optString("value")?.toDoubleOrNull()?.roundToInt()?.coerceIn(0, 100)
        val curFeels = currentJson.optJSONObject("feelsLike")?.optString("value")?.toDoubleOrNull()
        val curPressure = currentJson.optJSONObject("pressure")?.optString("value")?.toDoubleOrNull()
        val windJson = currentJson.optJSONObject("wind")
        val curWindSpeed = windJson?.optJSONObject("speed")?.optString("value")?.toDoubleOrNull()
        val curWindGust = windJson?.optJSONObject("gust")?.optString("value")?.toDoubleOrNull()
        val curWindDir = windJson?.optJSONObject("direction")?.optString("value")?.toDoubleOrNull()?.roundToInt()
        val curVis = currentJson.optJSONObject("visibility")?.optString("value")?.toDoubleOrNull()
        val curUv = currentJson.optString("uvIndex").toDoubleOrNull()
        val curPrecip = currentJson.optJSONObject("precipitation")?.optString("value")?.toDoubleOrNull()
        val curCloud = currentJson.optJSONObject("cloudCover")?.optString("value")?.toIntOrNull()
            ?: currentJson.optString("cloudCover").toIntOrNull()
        val curDew = currentJson.optJSONObject("dewPoint")?.optString("value")?.toDoubleOrNull()
        val curWmo = xiaomiToWmo(currentJson.optString("weather").toIntOrNull())
        val firstSr = rawDays.first().sunrise
        val firstSs = rawDays.first().sunset
        val curIsDay = isDayMinutes(localNow.hour * 60 + localNow.minute, firstSr, firstSs)

        val hourlyAll = buildList {
            for (day in rawDays) {
                for (h in 0..23) {
                    val key = String.format(java.util.Locale.US, "%sT%02d", day.date, h)
                    val isDay = isDayMinutes(h * 60 + 30, day.sunrise, day.sunset)
                    val isCurrentHour = day.date == today.toString() && h == nowHour
                    val wind = windByKey[key]
                    val wmo = if (isCurrentHour) curWmo else wmoByKey[key]
                    add(
                        HourlyForecast(
                            time = "$key:00",
                            label = if (isCurrentHour) "现在" else "${h}时",
                            temperature = if (isCurrentHour) curTemp else tempByKey[key],
                            precipitationProbability = null,
                            weatherCode = wmo ?: -1,
                            isDay = if (isCurrentHour) curIsDay else isDay,
                            condition = WmoWeatherMapper.toCondition(wmo ?: -1),
                            windSpeedKmh = if (isCurrentHour) curWindSpeed else wind?.first,
                            windGustKmh = if (isCurrentHour) curWindGust else null,
                            precipitationMm = null,
                            uvIndex = if (isCurrentHour) curUv else null,
                            humidity = if (isCurrentHour) curHum else null,
                            dewPointC = if (isCurrentHour) curDew else null,
                            pressureHpa = if (isCurrentHour) curPressure else null,
                            visibilityKm = if (isCurrentHour) curVis else null,
                            apparentTemperature = if (isCurrentHour) curFeels else null,
                            windDirectionDeg = if (isCurrentHour) curWindDir else wind?.second,
                        )
                    )
                }
            }
        }

        val nowIsoPrefix = String.format(java.util.Locale.US, "%sT%02d:00", today.toString(), nowHour)
        val currentIndex = hourlyAll.indexOfFirst { it.time == nowIsoPrefix }.coerceAtLeast(0)
        val hourly24 = hourlyAll.drop(currentIndex).take(24)

        val daily = buildList {
            for (di in rawDays.indices) {
                val day = rawDays[di]
                val wmo = dominantWmo(day.fromWmo, day.toWmo)
                val srMin = day.sunrise?.let { clockMin(it) }
                val ssMin = day.sunset?.let { clockMin(it) }
                add(
                    DailyForecast(
                        date = day.date,
                        dayLabel = if (di == 0) "今天" else chineseWeekday(day.date),
                        weatherCode = wmo,
                        condition = WmoWeatherMapper.toCondition(wmo),
                        minTemp = day.minT,
                        maxTemp = day.maxT,
                        precipitationProbabilityMax = day.prob,
                        sunrise = day.sunrise,
                        sunset = day.sunset,
                        uvIndexMax = null,
                        windSpeedMaxKmh = day.windMax,
                        precipitationSumMm = null,
                        windGustMaxKmh = null,
                        daylightDurationSec = if (srMin != null && ssMin != null) ((ssMin - srMin).coerceAtLeast(0) * 60).toLong() else null,
                    )
                )
            }
        }

        val current = CurrentWeather(
            temperature = curTemp,
            apparentTemperature = curFeels,
            humidity = curHum,
            windSpeedKmh = curWindSpeed,
            windDirectionDeg = curWindDir,
            pressureHpa = curPressure,
            visibilityKm = curVis,
            uvIndex = curUv,
            isDay = curIsDay,
            precipitationMm = curPrecip,
            cloudCoverPercent = curCloud,
            weatherCode = curWmo ?: -1,
            condition = WmoWeatherMapper.toCondition(curWmo ?: -1),
            windGustKmh = curWindGust,
            dewPointC = curDew,
        )

        return WeatherReport(
            city = city.copy(timezone = zone.id),
            current = current,
            hourly = hourly24,
            daily = daily,
            timezone = zone.id,
            fetchedAtEpochMs = System.currentTimeMillis(),
            airQuality = baseAir,
            climate = null,
            allHourly = hourlyAll,
            past24PrecipMm = null,
        )
    }

    fun parseAirQuality(body: String): AirQuality? {
        val obj = JSONObject(body).optJSONObject("aqi") ?: return null
        if (obj.optInt("status", 0) != 0) return null
        val aqiVal = obj.optString("aqi").toIntOrNull() ?: return null
        val pm25 = obj.optString("pm25").toDoubleOrNull()
        val pm10 = obj.optString("pm10").toDoubleOrNull()
        val o3 = obj.optString("o3").toDoubleOrNull()
        val no2 = obj.optString("no2").toDoubleOrNull()
        val so2 = obj.optString("so2").toDoubleOrNull()
        // Xiaomi reports CO in mg/m³, model uses µg/m³
        val coUgM3 = obj.optString("co").toDoubleOrNull()?.times(1000.0)
        val calc = ChinaAqiCalculator.fromConcentrations(pm25, pm10, o3, no2, so2, coUgM3)
        val aqi = aqiVal.coerceIn(0, 500)
        return calc.copy(
            aqi = aqi,
            levelLabel = ChinaAqiCalculator.levelLabel(aqi),
            primaryPollutant = obj.optString("primary").takeIf { it.isNotBlank() } ?: calc.primaryPollutant,
        )
    }

    private fun xiaomiToWmo(xm: Int?): Int? = when (xm) {
        0 -> 0
        1 -> 2
        2 -> 3
        3 -> 80
        4 -> 95
        5 -> 96
        6 -> 68
        7 -> 61
        8 -> 63
        9, 10, 11, 12 -> 65
        13 -> 85
        14 -> 71
        15 -> 73
        16, 17 -> 75
        18, 32, 35, 49, 57, 58 -> 45
        19 -> 66
        20, 29, 30, 31 -> 45
        21 -> 61
        22 -> 63
        23, 24, 25 -> 65
        26 -> 71
        27 -> 73
        28 -> 75
        33 -> 95
        34 -> 71
        53, 54, 55, 56 -> 45
        301 -> 61
        302 -> 71
        else -> null
    }

    private fun wmoSeverity(code: Int): Int = when (code) {
        95, 96, 99 -> 100
        65, 82, 75, 67 -> 90
        63, 73, 81, 86, 68 -> 80
        61, 80, 71, 85, 66, 56, 57 -> 70
        51, 53, 55 -> 60
        45, 48 -> 50
        3 -> 30
        2 -> 20
        1 -> 10
        -1 -> -1
        else -> 5
    }

    private fun dominantWmo(fromWmo: Int, toWmo: Int): Int {
        if (fromWmo < 0) return toWmo
        if (toWmo < 0) return fromWmo
        return if (wmoSeverity(toWmo) > wmoSeverity(fromWmo)) toWmo else fromWmo
    }

    private fun isDayMinutes(minOfDay: Int, sunrise: String?, sunset: String?): Boolean {
        val sr = sunrise?.let { clockMin(it) } ?: 360
        val ss = sunset?.let { clockMin(it) } ?: 1080
        return minOfDay in sr until ss
    }

    private fun clockHm(iso: String): String? {
        if (iso.length < 16 || !iso.contains('T')) return null
        val hm = iso.substringAfter('T').take(5)
        return if (hm.matches(Regex("\\d{2}:\\d{2}"))) hm else null
    }

    private fun clockMin(hm: String): Int? {
        val p = hm.split(':')
        if (p.size < 2) return null
        val h = p[0].toIntOrNull() ?: return null
        val m = p[1].toIntOrNull() ?: return null
        return h * 60 + m
    }

    private fun parseOdt(s: String?): OffsetDateTime? {
        if (s.isNullOrBlank()) return null
        return runCatching { OffsetDateTime.parse(s) }.getOrNull()
    }

    private fun resolveZone(cityTz: String?, offset: ZoneOffset): ZoneId {
        val fromCity = cityTz?.let { runCatching { ZoneId.of(it) }.getOrNull() }
        if (fromCity != null) {
            val cityOffset = fromCity.getRules().getOffset(Instant.now())
            if (cityOffset == offset) return fromCity
        }
        if (offset == ZoneOffset.ofHours(8)) return ZoneId.of("Asia/Shanghai")
        val now = Instant.now()
        val match = ZoneId.getAvailableZoneIds()
            .filter { !it.startsWith("Etc/") }
            .sorted()
            .firstOrNull { ZoneId.of(it).rules.getOffset(now) == offset }
        return match?.let { ZoneId.of(it) } ?: ZoneId.ofOffset("GMT", offset)
    }

    private fun chineseWeekday(date: String): String = when (
        LocalDate.parse(date, dateFmt).dayOfWeek.value
    ) {
        1 -> "周一"
        2 -> "周二"
        3 -> "周三"
        4 -> "周四"
        5 -> "周五"
        6 -> "周六"
        else -> "周日"
    }
}
