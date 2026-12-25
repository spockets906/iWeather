package io.github.spockets906.iweather.core.weather

import io.github.spockets906.iweather.core.model.AirQuality
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

object ChinaAqiCalculator {
    private val iaqiLevels = doubleArrayOf(0.0, 50.0, 100.0, 150.0, 200.0, 300.0, 400.0, 500.0)
    private val pm25Breaks = doubleArrayOf(0.0, 35.0, 75.0, 115.0, 150.0, 250.0, 350.0, 500.0)
    private val pm10Breaks = doubleArrayOf(0.0, 50.0, 150.0, 250.0, 350.0, 420.0, 500.0, 600.0)
    private val o3Breaks = doubleArrayOf(0.0, 160.0, 200.0, 300.0, 400.0, 800.0, 1000.0, 1200.0)
    private val no2Breaks = doubleArrayOf(0.0, 100.0, 200.0, 700.0, 1200.0, 2340.0, 3090.0, 3840.0)
    private val so2Breaks = doubleArrayOf(0.0, 150.0, 500.0, 650.0, 800.0, 1600.0, 2100.0, 2620.0)
    private val coBreaksMg = doubleArrayOf(0.0, 5.0, 10.0, 35.0, 60.0, 90.0, 120.0, 150.0)

    val aqiColors = listOf(0xFF34C759L, 0xFFFFD60AL, 0xFFFF9F0AL, 0xFFFF3B30L, 0xFFBF40BFL, 0xFF8E1C2EL)
    val levelColors = listOf(0xFF34C759L, 0xFFFFD60AL, 0xFFFF9F0AL, 0xFFFF3B30L, 0xFFBF40BFL, 0xFFD93025L)

    private fun iaqi(conc: Double, breaks: DoubleArray): Double {
        if (conc.isNaN() || conc <= 0.0) return 0.0
        for (i in 0 until breaks.size - 1) {
            if (conc <= breaks[i + 1]) {
                return (iaqiLevels[i + 1] - iaqiLevels[i]) / (breaks[i + 1] - breaks[i]) * (conc - breaks[i]) + iaqiLevels[i]
            }
        }
        return 500.0
    }

    fun levelLabel(aqi: Int): String = when {
        aqi <= 50 -> "优"
        aqi <= 100 -> "良"
        aqi <= 150 -> "轻度污染"
        aqi <= 200 -> "中度污染"
        aqi <= 300 -> "重度污染"
        else -> "严重污染"
    }

    fun levelColor(aqi: Int): Long = when {
        aqi <= 50 -> levelColors[0]
        aqi <= 100 -> levelColors[1]
        aqi <= 150 -> levelColors[2]
        aqi <= 200 -> levelColors[3]
        aqi <= 300 -> levelColors[4]
        else -> levelColors[5]
    }

    fun levelAdvice(aqi: Int): String = when {
        aqi <= 50 -> "空气质量令人满意，基本无空气污染。"
        aqi <= 100 -> "空气质量可接受，极少数异常敏感人群应减少户外活动。"
        aqi <= 150 -> "易感人群症状有轻度加剧，儿童、老年人及心脏病、呼吸系统疾病患者应减少长时间、高强度的户外锻炼。"
        aqi <= 200 -> "进一步加剧易感人群症状，一般人群适量减少户外运动。"
        aqi <= 300 -> "心脏病和肺病患者症状显著加剧，一般人群应减少户外运动。"
        else -> "健康人群运动耐受力降低，应避免户外活动。"
    }

    fun fromPm(pm25: Double, pm10: Double): Int {
        val a = iaqi(pm25, pm25Breaks)
        val b = iaqi(pm10, pm10Breaks)
        return round(max(a, b)).toInt().coerceIn(0, 500)
    }

    fun fromConcentrations(
        pm25: Double?,
        pm10: Double?,
        ozone: Double?,
        no2: Double?,
        so2: Double?,
        coUgM3: Double?,
    ): AirQuality {
        val candidates = listOfNotNull(
            pm25?.let { Triple("PM2.5", it, pm25Breaks) },
            pm10?.let { Triple("PM10", it, pm10Breaks) },
            ozone?.let { Triple("O₃", it, o3Breaks) },
            no2?.let { Triple("NO₂", it, no2Breaks) },
            so2?.let { Triple("SO₂", it, so2Breaks) },
            coUgM3?.let { Triple("CO", it / 1000.0, coBreaksMg) },
        )
        var bestName: String? = null
        var best = 0.0
        for ((name, value, breaks) in candidates) {
            val sub = iaqi(value, breaks)
            if (bestName == null || sub > best) {
                best = sub
                bestName = name
            }
        }
        val aqi = round(best).toInt().coerceIn(0, 500)
        return AirQuality(
            aqi = aqi,
            levelLabel = levelLabel(aqi),
            primaryPollutant = bestName,
            pm25 = pm25,
            pm10 = pm10,
            ozone = ozone,
            no2 = no2,
            so2 = so2,
            coUgM3 = coUgM3,
        )
    }
}

object WeatherMath {
    val moonNames = listOf("新月", "娥眉月", "上弦月", "盈凸月", "满月", "亏凸月", "下弦月", "残月")

    fun beaufort(kmh: Double): Int = when {
        kmh < 1 -> 0
        kmh < 6 -> 1
        kmh < 12 -> 2
        kmh < 20 -> 3
        kmh < 29 -> 4
        kmh < 39 -> 5
        kmh < 50 -> 6
        kmh < 62 -> 7
        kmh < 75 -> 8
        kmh < 89 -> 9
        kmh < 103 -> 10
        kmh < 118 -> 11
        else -> 12
    }

    fun beaufort(kmh: Double?): Int? = kmh?.let { beaufort(it) }

    fun windDirectionLabel(deg: Double): String {
        val labels = listOf("北风", "东北风", "东风", "东南风", "南风", "西南风", "西风", "西北风")
        val norm = ((deg % 360.0) + 360.0) % 360.0
        return labels[(round(norm / 45.0).toInt() % 8)]
    }

    fun windDirectionLabel(deg: Double?): String = deg?.let { windDirectionLabel(it) } ?: "--"

    fun precipText(mm: Double): String = when {
        mm <= 0.0 -> "0"
        mm < 1.0 -> String.format(Locale.US, "%.1f", mm).trimEnd('0').trimEnd('.')
        else -> round(mm).toInt().toString()
    }

    fun precipText(mm: Double?): String = mm?.let { precipText(it) } ?: "--"

    fun uvLevelLabel(uv: Double): String = when {
        uv < 3 -> "低"
        uv < 6 -> "中等"
        uv < 8 -> "高"
        uv < 11 -> "很高"
        else -> "极高"
    }

    fun uvLevelLabel(uv: Double?): String = uv?.let { uvLevelLabel(it) } ?: "--"

    fun uvColor(uv: Double): Long = when {
        uv < 3 -> 0xFF34C759L
        uv < 6 -> 0xFFFFD60AL
        uv < 8 -> 0xFFFF9F0AL
        uv < 11 -> 0xFFFF3B30L
        else -> 0xFFAF52DEL
    }

    fun tempGradientColor(celsius: Double): Long {
        val stops = listOf(
            -15.0 to 0xFF5E5CE6L,
            -5.0 to 0xFF3D7BF7L,
            5.0 to 0xFF55C2F5L,
            14.0 to 0xFF8BD86AL,
            21.0 to 0xFFFFD60AL,
            28.0 to 0xFFFF9F0AL,
            36.0 to 0xFFFF453AL,
        )
        if (celsius <= stops.first().first) return stops.first().second
        for (i in 0 until stops.size - 1) {
            val (t0, c0) = stops[i]
            val (t1, c1) = stops[i + 1]
            if (celsius <= t1) {
                val f = ((celsius - t0) / (t1 - t0)).coerceIn(0.0, 1.0).toFloat()
                val a = (c0 shr 24) and 0xFFL
                val r = (((c0 shr 16) and 0xFF) * (1 - f) + ((c1 shr 16) and 0xFF) * f).toLong()
                val g = (((c0 shr 8) and 0xFF) * (1 - f) + ((c1 shr 8) and 0xFF) * f).toLong()
                val b = ((c0 and 0xFF) * (1 - f) + (c1 and 0xFF) * f).toLong()
                return (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return stops.last().second
    }

    fun clockFromMinutes(minOfDay: Int): String = String.format(Locale.US, "%02d:%02d", minOfDay / 60, minOfDay % 60)

    fun formatDuration(millis: Long): String {
        val totalMin = (millis / 60000L).coerceAtLeast(0L)
        val h = totalMin / 60
        val m = totalMin % 60
        return if (h > 0) "${h}小时${m}分钟" else "${m}分钟"
    }

    fun localNow(reportTz: String, nowMillis: Long): ZonedDateTime =
        Instant.ofEpochMilli(nowMillis).atZone(ZoneId.of(reportTz))

    fun todayStartMillis(reportTz: String, dayOffset: Long = 0L, nowMillis: Long): Long {
        val d = Instant.ofEpochMilli(nowMillis).atZone(ZoneId.of(reportTz)).toLocalDate().plusDays(dayOffset)
        return d.atStartOfDay(ZoneId.of(reportTz)).toInstant().toEpochMilli()
    }

    fun clockMillisToLocal(millis: Long, tzId: String): String {
        val z = Instant.ofEpochMilli(millis).atZone(ZoneId.of(tzId))
        return String.format(Locale.US, "%02d:%02d", z.hour, z.minute)
    }

    fun clockToEpoch(localDate: LocalDate, clock: String?, tzId: String): Long? {
        if (clock == null) return null
        val h = clock.substringBefore(':').toIntOrNull() ?: return null
        val m = clock.substringAfter(':', "0").toIntOrNull() ?: return null
        return localDate.atTime(h, m).atZone(ZoneId.of(tzId)).toInstant().toEpochMilli()
    }

    private const val SYNODIC_MS = 29.530588853 * 86400000.0
    private const val NEW_MOON_EPOCH = 947182440000L

    fun moonPhaseFraction(millis: Long): Double {
        val raw = (millis - NEW_MOON_EPOCH) % SYNODIC_MS
        return (if (raw < 0) raw + SYNODIC_MS else raw) / SYNODIC_MS
    }

    fun moonIllumination(millis: Long): Double {
        val angle = 2.0 * PI * moonPhaseFraction(millis)
        return (1.0 - cos(angle)) / 2.0
    }

    fun moonPhaseName(millis: Long): String {
        val idx = (moonPhaseFraction(millis) * 28.0).roundToInt() % 28
        return when (idx) {
            0 -> "新月"
            in 1..6 -> "娥眉月"
            7 -> "上弦月"
            in 8..13 -> "盈凸月"
            14 -> "满月"
            in 15..20 -> "亏凸月"
            21 -> "下弦月"
            else -> "残月"
        }
    }

    fun moonIsWaning(millis: Long): Boolean = moonPhaseFraction(millis) > 0.5

    fun moonPhaseAge(millis: Long): Double = moonPhaseFraction(millis) * 29.530588853

    fun nextPhaseMillis(millis: Long, targetFraction: Double): Long {
        val cur = moonPhaseFraction(millis)
        var delta = targetFraction - cur
        while (delta <= 0.0) delta += 1.0
        return millis + (delta * SYNODIC_MS).roundToLongSafe()
    }

    fun nextFullMoonMillis(millis: Long): Long = nextPhaseMillis(millis, 0.5)
    fun nextNewMoonMillis(millis: Long): Long = nextPhaseMillis(millis, 0.0)
    fun nextFullMoonDays(millis: Long, tzId: String): Int {
        val zone = ZoneId.of(tzId)
        val today = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        val fullDate = Instant.ofEpochMilli(nextFullMoonMillis(millis)).atZone(zone).toLocalDate()
        return java.time.temporal.ChronoUnit.DAYS.between(today, fullDate).toInt().coerceAtLeast(0)
    }

    private fun Double.roundToLongSafe(): Long = if (this.isNaN() || this.isInfinite()) 0L else kotlin.math.round(this).toLong()

    fun moonDistanceKm(millis: Long): Double {
        val days = millis / 86400000.0 - 10957.5
        val meanAnomaly = Math.toRadians(((134.963 + 13.064993 * days) % 360.0 + 360.0) % 360.0)
        val elong = Math.toRadians(((297.85 + 12.190749 * days) % 360.0 + 360.0) % 360.0)
        return 385000.6 - 20905.4 * cos(meanAnomaly) - 3699.1 * cos(2 * elong - meanAnomaly) - 2955.9 * cos(2 * elong)
    }

    private fun normalizeDeg(d: Double): Double = ((d % 360.0) + 360.0) % 360.0

    private class EqCoord(val raHours: Double, val decDeg: Double, val distKm: Double)

    private fun moonEquatorial(millis: Long): EqCoord {
        val t = (millis / 86400000.0 + 2440587.5 - 2451545.0) / 36525.0
        val lp = normalizeDeg(218.3164477 + 481267.88123421 * t - 0.0015786 * t * t)
        val d = Math.toRadians(normalizeDeg(297.8501921 + 445267.1114034 * t - 0.0018819 * t * t))
        val m = Math.toRadians(normalizeDeg(357.5291092 + 35999.0502909 * t - 0.0001536 * t * t))
        val mp = Math.toRadians(normalizeDeg(134.9633964 + 477198.8675055 * t + 0.0087414 * t * t))
        val f = Math.toRadians(normalizeDeg(93.2720950 + 483202.0175233 * t - 0.0036539 * t * t))

        val lon = lp +
            6.288774 * sin(mp) +
            1.274027 * sin(2 * d - mp) +
            0.658314 * sin(2 * d) +
            0.213618 * sin(2 * mp) -
            0.185116 * sin(m) -
            0.114332 * sin(2 * f) +
            0.058793 * sin(2 * d - 2 * mp) +
            0.057066 * sin(2 * d - m - mp) +
            0.053322 * sin(2 * d + mp) +
            0.045758 * sin(2 * d - m)
        val lat = 5.128122 * sin(f) + 0.280602 * sin(mp + f) + 0.277693 * sin(mp - f) +
            0.173237 * sin(2 * d - f) + 0.055413 * sin(2 * d - mp + f) + 0.046271 * sin(2 * d - mp - f)
        val dist = 385000.56 - 20905.35518 * cos(mp) - 3699.110933 * cos(2 * d - mp) -
            2955.967562 * cos(2 * d) - 569.925126 * cos(2 * mp)

        val lambda = Math.toRadians(lon)
        val beta = Math.toRadians(lat)
        val eps = Math.toRadians(23.4392911 - 0.0130042 * t)
        val x = cos(beta) * cos(lambda)
        val y = cos(beta) * sin(lambda) * cos(eps) - sin(beta) * sin(eps)
        val z = cos(beta) * sin(lambda) * sin(eps) + sin(beta) * cos(eps)
        val ra = normalizeDeg(Math.toDegrees(atan2(y, x))) / 15.0
        val dec = Math.toDegrees(asin(z))
        return EqCoord(ra, dec, dist)
    }

    private fun gmstHours(millis: Long): Double {
        val jd = millis / 86400000.0 + 2440587.5
        val d = jd - 2451545.0
        return normalizeDeg(280.46061837 + 360.98564736629 * d) / 15.0
    }

    fun moonAltitudeDeg(millis: Long, latDeg: Double, lonDeg: Double): Double {
        val eq = moonEquatorial(millis)
        val lst = normalizeDeg((gmstHours(millis) + lonDeg / 15.0) * 15.0)
        val ha = Math.toRadians(normalizeDeg(lst - eq.raHours * 15.0))
        val dec = Math.toRadians(eq.decDeg)
        val phi = Math.toRadians(latDeg)
        var alt = asin(sin(phi) * sin(dec) + cos(phi) * cos(dec) * cos(ha))
        val parallax = asin(min(1.0, 6378.14 / eq.distKm))
        alt -= parallax * cos(alt)
        return Math.toDegrees(alt)
    }

    private fun sunEquatorial(millis: Long): Pair<Double, Double> {
        val jd = millis / 86400000.0 + 2440587.5
        val n = jd - 2451545.0
        val l = Math.toRadians(normalizeDeg(280.460 + 0.9856474 * n))
        val g = Math.toRadians(normalizeDeg(357.528 + 0.9856003 * n))
        val lambda = l + Math.toRadians(1.915) * sin(g) + Math.toRadians(0.020) * sin(2 * g)
        val eps = Math.toRadians(23.439 - 0.0000004 * n)
        val ra = atan2(cos(eps) * sin(lambda), cos(lambda))
        val dec = asin(sin(eps) * sin(lambda))
        return ra to dec
    }

    fun solarElevationDeg(millis: Long, latDeg: Double, lonDeg: Double): Double {
        val (ra, dec) = sunEquatorial(millis)
        val lst = Math.toRadians(normalizeDeg((gmstHours(millis) + lonDeg / 15.0) * 15.0))
        val ha = lst - ra
        val phi = Math.toRadians(latDeg)
        val alt = asin(sin(phi) * sin(dec) + cos(phi) * cos(dec) * cos(ha))
        val altDeg = Math.toDegrees(alt)
        return altDeg + if (altDeg > -0.6) (0.016667 / tan(Math.toRadians(max(0.5, altDeg)))) else 0.0
    }

    private fun findCrossing(
        startMs: Long,
        endMs: Long,
        stepMs: Long,
        threshold: Double,
        rising: Boolean,
        altitudeAt: (Long) -> Double,
    ): Long? {
        var prevT = startMs
        var prevV = altitudeAt(prevT) - threshold
        var t = startMs + stepMs
        while (t <= endMs) {
            val v = altitudeAt(t) - threshold
            if ((rising && prevV < 0 && v >= 0) || (!rising && prevV > 0 && v <= 0)) {
                val f = if (v - prevV != 0.0) (-prevV / (v - prevV)) else 0.5
                return (prevT + f * (t - prevT)).toLong()
            }
            prevT = t
            prevV = v
            t += stepMs
        }
        return null
    }

    class MoonEvents(
        val moonriseToday: Long?,
        val moonsetToday: Long?,
        val nextMoonrise: Long?,
        val nextMoonset: Long?,
        val nextMoonEventLabel: String,
        val nextMoonEventTime: String,
    )

    fun moonEvents(tzId: String, lat: Double, lon: Double, nowMillis: Long): MoonEvents {
        val zone = ZoneId.of(tzId)
        val localNow = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val dayStart = localNow.toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
        val endStart = dayStart + 86400000L
        val moonriseToday = findCrossing(dayStart, endStart, 5 * 60000L, 0.0, true) { moonAltitudeDeg(it, lat, lon) }
        val moonsetToday = findCrossing(dayStart, endStart, 5 * 60000L, 0.0, false) { moonAltitudeDeg(it, lat, lon) }
        val nextRise = findCrossing(nowMillis, nowMillis + 3 * 86400000L, 4 * 60000L, 0.0, true) { moonAltitudeDeg(it, lat, lon) }
        val nextSet = findCrossing(nowMillis, nowMillis + 3 * 86400000L, 4 * 60000L, 0.0, false) { moonAltitudeDeg(it, lat, lon) }
        val riseLabel = nextRise?.let { clockMillisToLocal(it, tzId) } ?: "--"
        val setLabel = nextSet?.let { clockMillisToLocal(it, tzId) } ?: "--"
        val label: String
        val time: String
        if (nextSet != null && (nextRise == null || nextSet < nextRise)) {
            label = "下次月落"
            time = setLabel
        } else {
            label = "下次月出"
            time = riseLabel
        }
        return MoonEvents(moonriseToday, moonsetToday, nextRise, nextSet, label, time)
    }

    class SunDay(
        val dawn: Long?,
        val sunrise: Long?,
        val sunset: Long?,
        val dusk: Long?,
        val solarNoon: Long?,
    ) {
        val dayLengthMillis: Long?
            get() = if (sunrise != null && sunset != null && sunset > sunrise) sunset - sunrise else null
    }

    fun sunDay(localDate: LocalDate, tzId: String, lat: Double, lon: Double): SunDay {
        val zone = ZoneId.of(tzId)
        val start = localDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = start + 86400000L
        val fn: (Long) -> Double = { solarElevationDeg(it, lat, lon) }
        val dawn = findCrossing(start, end, 2 * 60000L, -6.0, true, fn)
        val sunrise = findCrossing(start, end, 2 * 60000L, -0.833, true, fn)
        val sunset = findCrossing(start, end, 2 * 60000L, -0.833, false, fn)
        val dusk = findCrossing(start, end, 2 * 60000L, -6.0, false, fn)
        var bestT = start + 12 * 3600000L
        var bestAlt = -90.0
        var t = start
        while (t <= end) {
            val alt = solarElevationDeg(t, lat, lon)
            if (alt > bestAlt) {
                bestAlt = alt
                bestT = t
            }
            t += 60000L
        }
        return SunDay(dawn, sunrise, sunset, dusk, bestT)
    }
}
