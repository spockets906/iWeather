package io.github.spockets906.iweather.ui.background.engine

import android.content.Context
import io.github.spockets906.iweather.core.model.WeatherCondition
import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

internal object WSolar {
    class SkyStops(val degs: FloatArray, val am: Array<FloatArray>, val pm: Array<FloatArray>)

    @Volatile private var skyCache: Map<String, SkyStops>? = null

    fun currentLocalHour(timeZoneId: String? = null): Float {
        val tz = resolveTimeZone(timeZoneId)
        val c = Calendar.getInstance(tz)
        return c.get(Calendar.HOUR_OF_DAY) + c.get(Calendar.MINUTE) / 60f + c.get(Calendar.SECOND) / 3600f
    }

    internal fun resolveTimeZone(id: String?): TimeZone {
        if (id.isNullOrBlank()) return TimeZone.getDefault()
        val tz = TimeZone.getTimeZone(id)
        if (tz.id == "GMT" && id != "GMT" && !id.startsWith("GMT+") && !id.startsWith("GMT-")) {
            return TimeZone.getDefault()
        }
        return tz
    }

    fun moonPhaseIndex(nowMillis: Long = System.currentTimeMillis()): Int {
        val epochNew = 947182440000L
        val synodic = 29.530588853 * 86400000.0
        val raw = (nowMillis - epochNew) % synodic
        val frac = (if (raw < 0) raw + synodic else raw) / synodic
        return (frac * 28.0).roundToInt() % 28
    }

    fun moonPhaseName(index: Int): String = when (index.coerceIn(0, 27)) {
        0 -> "新月"
        in 1..6 -> "娥眉月"
        7 -> "上弦月"
        in 8..13 -> "盈凸月"
        14 -> "满月"
        in 15..20 -> "亏凸月"
        21 -> "下弦月"
        else -> "残月"
    }

    fun parseClockHour(s: String?): Float? {
        if (s.isNullOrBlank()) return null
        val t = s.substringAfterLast('T').trim()
        val parts = t.split(':')
        if (parts.size < 2) return null
        val h = parts[0].toFloatOrNull() ?: return null
        val m = parts[1].toFloatOrNull() ?: return null
        if (h !in 0f..24f || m !in 0f..60f) return null
        return h + m / 60f
    }

    fun solarElevation(hour: Float, sunrise: Float = 6f, sunset: Float = 18f): Float {
        val sr = sunrise.coerceIn(2f, 10f)
        val ss = sunset.coerceIn(sr + 4f, 22f)
        val h = ((hour % 24f) + 24f) % 24f
        return if (h in sr..ss) {
            val f = (h - sr) / (ss - sr)
            (45f * sin(PI.toFloat() * f))
        } else {
            val nightLen = 24f - (ss - sr)
            val nf = if (h > ss) (h - ss) / nightLen else (h + 24f - ss) / nightLen
            -45f * sin(PI.toFloat() * nf)
        }
    }

    fun smoothstep(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private data class Key(
        val hour: Float, val cx: Float, val cy: Float, val rayAngle: Float,
        val rainbowOp: Float, val irisLen: Float, val raysR: Float, val raysA: Float,
    )

    private val portraitKeys = arrayOf(
        Key(0f, -2f, 0.5f, 80f, 0f, 0f, 1f, 0f),
        Key(6f, -2f, 0.3f, 80f, 0f, 0f, 0.99f, 0f),
        Key(6.5f, -0.3f, 0.12f, 45f, 0.12f, 0f, 0.35f, 0.2f),
        Key(7.5f, 0f, 0.05f, 40f, 0.25f, 25.8f, 0.7f, 0.2f),
        Key(12f, 0.5f, 0.02f, 0f, 0.3f, 15f, 0.7f, 0.22f),
        Key(16.5f, 1f, 0.05f, -40f, 0.25f, 5f, 0.7f, 0.2f),
        Key(17.5f, 1.3f, 0.12f, -45f, 0.12f, 0f, 0.35f, 0.2f),
        Key(18f, 3f, 0.3f, -80f, 0f, 0f, 0f, 0f),
        Key(24f, 3f, 0.5f, -80f, 0f, 0f, 0f, 0f),
    )

    private val landscapeKeys = arrayOf(
        Key(0f, -2f, 0.5f, 80f, 0f, 0f, 1f, 0f),
        Key(6f, -2f, 0.35f, 80f, 0f, 0f, 0.99f, 0f),
        Key(6.5f, -0.45f, 0.25f, 45f, 0.12f, 0f, 0.35f, 0.2f),
        Key(7.5f, -0.1f, 0.18f, 40f, 0.25f, 25.8f, 0.7f, 0.2f),
        Key(12f, 0.5f, 0.1f, 0f, 0.3f, 15f, 0.7f, 0.22f),
        Key(16.5f, 1.1f, 0.18f, -40f, 0.25f, 5f, 0.7f, 0.2f),
        Key(17.5f, 1.55f, 0.25f, -45f, 0.12f, 0f, 0.35f, 0.2f),
        Key(18f, 3f, 0.35f, -80f, 0f, 0f, 0f, 0f),
        Key(24f, 3f, 0.5f, -80f, 0f, 0f, 0f, 0f),
    )

    class SunPath(
        val cx: Float, val cy: Float, val rayAngleDeg: Float, val rainbowOp: Float,
        val irisLen: Float, val raysR: Float, val raysAlpha: Float,
    )

    fun sampleSunPath(hour: Float, landscape: Boolean): SunPath {
        val keys = if (landscape) landscapeKeys else portraitKeys
        val h = ((hour % 24f) + 24f) % 24f
        var i = 0
        while (i < keys.size - 2 && h > keys[i + 1].hour) i++
        val a = keys[i]
        val b = keys[i + 1]
        val t = ((h - a.hour) / (b.hour - a.hour)).coerceIn(0f, 1f)
        return SunPath(
            a.cx + (b.cx - a.cx) * t,
            a.cy + (b.cy - a.cy) * t,
            a.rayAngle + (b.rayAngle - a.rayAngle) * t,
            a.rainbowOp + (b.rainbowOp - a.rainbowOp) * t,
            a.irisLen + (b.irisLen - a.irisLen) * t,
            a.raysR + (b.raysR - a.raysR) * t,
            a.raysA + (b.raysA - a.raysA) * t,
        )
    }

    fun gradientKey(cond: WeatherCondition): String = when (cond) {
        WeatherCondition.CLEAR -> "clear"
        WeatherCondition.MOSTLY_CLEAR -> "mostlyClear"
        WeatherCondition.PARTLY_CLOUDY -> "partlyCloudy"
        WeatherCondition.MOSTLY_CLOUDY -> "mostlyCloudy"
        WeatherCondition.OVERCAST -> "cloudy"
        WeatherCondition.FOG -> "foggy"
        WeatherCondition.DRIZZLE -> "drizzle"
        WeatherCondition.FREEZING_DRIZZLE -> "freezingDrizzle"
        WeatherCondition.RAIN -> "rain"
        WeatherCondition.FREEZING_RAIN -> "freezingRain"
        WeatherCondition.HEAVY_RAIN -> "heavyRain"
        WeatherCondition.RAIN_SHOWERS -> "sunShowers"
        WeatherCondition.SNOW -> "snow"
        WeatherCondition.HEAVY_SNOW -> "heavySnow"
        WeatherCondition.SNOW_SHOWERS -> "flurries"
        WeatherCondition.THUNDERSTORM -> "thunderstorms"
        WeatherCondition.THUNDERSTORM_HAIL -> "strongStorms"
        WeatherCondition.UNKNOWN -> "cloudy"
    }

    private fun loadStops(context: Context): Map<String, SkyStops> {
        skyCache?.let { return it }
        synchronized(this) {
            skyCache?.let { return it }
            val txt = context.assets.open("weather_bg/configs/sky_gradients.json").use {
                String(it.readBytes(), Charsets.UTF_8)
            }
            val root = JSONObject(txt)
            val map = HashMap<String, SkyStops>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val name = keys.next()
                val obj = root.getJSONObject(name)
                val amArr = obj.getJSONArray("am")
                val n = amArr.length()
                val degs = FloatArray(n)
                val am = Array(n) { FloatArray(10) }
                val pmArr = obj.getJSONArray("pm")
                val pm = Array(n) { FloatArray(10) }
                for (i in 0 until n) {
                    val ra = amArr.getJSONArray(i)
                    degs[i] = ra.getDouble(0).toFloat()
                    am[i][9] = ra.getDouble(1).toFloat()
                    pm[i][9] = pmArr.getJSONArray(i).getDouble(1).toFloat()
                    for (j in 0 until 9) {
                        am[i][j] = ra.getDouble(j + 2).toFloat()
                        pm[i][j] = pmArr.getJSONArray(i).getDouble(j + 2).toFloat()
                    }
                }
                map[name] = SkyStops(degs, am, pm)
            }
            skyCache = map
            return map
        }
    }

    private fun interpRow(rows: Array<FloatArray>, degs: FloatArray, elev: Float): FloatArray {
        val n = degs.size
        if (elev <= degs[0]) return rows[0].copyOf()
        if (elev >= degs[n - 1]) return rows[n - 1].copyOf()
        var i = 1
        while (i < n && degs[i] < elev) i++
        val a = rows[i - 1]
        val b = rows[i]
        val span = degs[i] - degs[i - 1]
        val t = if (abs(span) < 1e-4f) 0f else (elev - degs[i - 1]) / span
        val out = FloatArray(10)
        for (j in out.indices) out[j] = a[j] + (b[j] - a[j]) * t
        return out
    }

    // Returns [topR,G,B, midR,G,B, botR,G,B, midPoint] in sRGB 0..1.
    fun skyGradient(context: Context, cond: WeatherCondition, elevDeg: Float, isPM: Boolean): FloatArray? {
        val map = try { loadStops(context) } catch (_: Exception) { return null }
        val st = map[gradientKey(cond)] ?: map["clear"] ?: return null
        val e = elevDeg.coerceIn(-45f, 80f)
        val am = interpRow(st.am, st.degs, e)
        val pm = interpRow(st.pm, st.degs, e)
        return if (isPM) pm else am
    }
}
