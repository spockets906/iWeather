package io.github.spockets906.iweather.ui.background.engine

import java.util.Calendar
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

internal object WMoon {
    data class MoonState(
        val elevationDeg: Float,
        val rotationAngleDeg: Float,
        val riseToSet: Float,
        val dateMillis: Long,
    )

    private class Crossings(
        val key: String,
        val rises: List<Double>,
        val sets: List<Double>,
    )

    @Volatile private var cachedCrossings: Crossings? = null

    fun resolveDateMillis(previewHour: Float?, timeZoneId: String?): Long {
        if (previewHour == null) return System.currentTimeMillis()
        val tz = WSolar.resolveTimeZone(timeZoneId)
        val cal = Calendar.getInstance(tz)
        val totalSec = (previewHour * 3600f).roundToInt().coerceIn(0, 86399)
        cal.set(Calendar.HOUR_OF_DAY, totalSec / 3600)
        cal.set(Calendar.MINUTE, (totalSec / 60) % 60)
        cal.set(Calendar.SECOND, totalSec % 60)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun stateAt(dateMillis: Long, latDeg: Double, lonDeg: Double): MoonState {
        val eq = position(dateMillis, latDeg, lonDeg)
        val alt = eq[0].toFloat()
        val rotationAngleDeg = -Math.toDegrees(eq[4]).toFloat()

        val cross = crossingsFor(dateMillis, latDeg, lonDeg)
        val r0 = cross.rises.lastOrNull { it <= dateMillis.toDouble() }
        val s0 = cross.sets.firstOrNull { it >= dateMillis.toDouble() }

        val far = 1.0e15
        var riseMs = r0 ?: (dateMillis.toDouble() - far)
        val setMs = s0 ?: (dateMillis.toDouble() + far)
        if (dateMillis.toDouble() < riseMs || setMs < riseMs) {
            riseMs = minOf(setMs, dateMillis.toDouble()) - 86_400_000.0
        }
        val span = setMs - riseMs
        val riseToSet = if (span > 0.0) {
            ((dateMillis.toDouble() - riseMs) / span).coerceIn(0.0, 1.0).toFloat()
        } else {
            1f
        }
        return MoonState(alt, rotationAngleDeg, riseToSet, dateMillis)
    }

    private fun crossingsFor(dateMillis: Long, latDeg: Double, lonDeg: Double): Crossings {
        val bucket = dateMillis / (30L * 60_000L)
        val key = "$bucket|${latDeg.roundToInt()}|${lonDeg.roundToInt()}"
        cachedCrossings?.let { if (it.key == key) return it }
        val start = dateMillis.toDouble() - 36.0 * 3_600_000.0
        val end = dateMillis.toDouble() + 36.0 * 3_600_000.0
        val step = 10.0 * 60_000.0
        val rises = ArrayList<Double>()
        val sets = ArrayList<Double>()
        var prevT = start
        var prevAlt = position(prevT.toLong(), latDeg, lonDeg)[0]
        var t = start + step
        while (t <= end) {
            val alt = position(t.toLong(), latDeg, lonDeg)[0]
            if (prevAlt < 0.0 && alt >= 0.0) {
                val f = -prevAlt / (alt - prevAlt)
                rises.add(prevT + f * (t - prevT))
            } else if (prevAlt >= 0.0 && alt < 0.0) {
                val f = prevAlt / (prevAlt - alt)
                sets.add(prevT + f * (t - prevT))
            }
            prevT = t
            prevAlt = alt
            t += step
        }
        val out = Crossings(key, rises, sets)
        cachedCrossings = out
        return out
    }

    // Returns [altitudeDeg, raRad, decRad, haRad, parallacticAngleRad] (geometric topocentric).
    private fun position(dateMillis: Long, latDeg: Double, lonDeg: Double): DoubleArray {
        val d = (dateMillis - 946728000000L) / 86_400_000.0
        val d0 = d + 1.5
        val deg = Math.PI / 180.0

        val nNode = (125.1228 - 0.0529538083 * d0) * deg
        val inc = 5.1454 * deg
        val wPeri = (318.0634 + 0.1643573223 * d0) * deg
        val a = 60.2666
        val e = 0.054900
        val mAnom = (115.3654 + 13.0649929509 * d0) * deg

        val ms = (356.0470 + 0.9856002585 * d0) * deg
        val ws = (282.9404 + 4.70935e-5 * d0) * deg

        var ecc = mAnom
        repeat(4) {
            ecc = ecc - (ecc - e * sin(ecc) - mAnom) / (1.0 - e * cos(ecc))
        }
        val xv = a * (cos(ecc) - e)
        val yv = a * sqrt(1.0 - e * e) * sin(ecc)
        val v = atan2(yv, xv)
        val r = hypot(xv, yv)

        var x = r * (cos(nNode) * cos(v + wPeri) - sin(nNode) * sin(v + wPeri) * cos(inc))
        var y = r * (sin(nNode) * cos(v + wPeri) + cos(nNode) * sin(v + wPeri) * cos(inc))
        var z = r * sin(v + wPeri) * sin(inc)

        val lm = nNode + wPeri + mAnom
        val ls = ms + ws
        val dm = lm - ls
        val fArg = lm - nNode
        val lonPert = (
            -1.274 * sin(mAnom - 2 * dm) + 0.658 * sin(2 * dm) - 0.186 * sin(ms) -
                0.059 * sin(2 * mAnom - 2 * dm) - 0.057 * sin(mAnom - 2 * dm + ms) +
                0.053 * sin(mAnom + 2 * dm) + 0.046 * sin(2 * dm - ms) +
                0.041 * sin(mAnom - ms) - 0.035 * sin(dm) - 0.031 * sin(mAnom + ms) -
                0.015 * sin(2 * fArg - 2 * dm) + 0.011 * sin(mAnom - 4 * dm)
            ) * deg
        val latPert = (
            -0.173 * sin(fArg - 2 * dm) - 0.055 * sin(mAnom - fArg - 2 * dm) -
                0.046 * sin(mAnom + fArg - 2 * dm) + 0.033 * sin(fArg + 2 * dm) +
                0.017 * sin(2 * mAnom + fArg)
            ) * deg
        val rPert = -0.58 * cos(mAnom - 2 * dm) - 0.46 * cos(2 * dm)

        val lon = atan2(y, x) + lonPert
        val lat = atan2(z, hypot(x, y)) + latPert
        val rr = r + rPert
        x = rr * cos(lat) * cos(lon)
        y = rr * cos(lat) * sin(lon)
        z = rr * sin(lat)

        val oec = (23.4393 - 3.563e-7 * d0) * deg
        val xe = x
        val ye = y * cos(oec) - z * sin(oec)
        val ze = y * sin(oec) + z * cos(oec)

        val gmstDeg = (18.697374558 + 24.06570982441908 * d) * 15.0
        val lst = ((gmstDeg + lonDeg) % 360.0) * deg
        val phi = latDeg * deg
        val rho = 0.996647

        val tx = xe - rho * cos(phi) * cos(lst)
        val ty = ye - rho * cos(phi) * sin(lst)
        val tz = ze - rho * sin(phi)
        val ra = atan2(ty, tx)
        val dec = atan2(tz, hypot(tx, ty))
        var ha = (lst - ra) % (2.0 * Math.PI)
        if (ha > Math.PI) ha -= 2.0 * Math.PI
        if (ha < -Math.PI) ha += 2.0 * Math.PI

        val sinAlt = sin(phi) * sin(dec) + cos(phi) * cos(dec) * cos(ha)
        val altDeg = Math.toDegrees(asin(sinAlt.coerceIn(-1.0, 1.0)))
        val q = atan2(sin(ha), cos(ha) * sin(phi) - tan(dec) * cos(phi))
        return doubleArrayOf(altDeg, ra, dec, ha, q)
    }
}
