package io.github.spockets906.iweather.ui.background.engine

import android.content.Context
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

internal class WConfigPack private constructor(
    private val buf: ByteBuffer,
    private val recordsOffset: Int,
    private val recordCount: Int,
    private val valuesStride: Int,
    private val strings: Array<String>,
) {
    data class CloudSlot(val filename: String, val count: Int)

    class Resolved internal constructor(
        val tag: Int,
        val elevDeg: Float,
        val windKmh: Float,
        val landscape: Boolean,
        val isPM: Int,
        val layers: ByteArray,
        val clouds: List<CloudSlot>,
        val moonImageName: String,
        val values: FloatArray,
        private val strings: Array<String>,
    ) {
        fun f(idx: Int): Float = values[idx]
        fun gradRgba(off: Int): FloatArray = floatArrayOf(
            values[WConfigLayout.GRAD_OFFSET + off],
            values[WConfigLayout.GRAD_OFFSET + off + 1],
            values[WConfigLayout.GRAD_OFFSET + off + 2],
            values[WConfigLayout.GRAD_OFFSET + off + 3],
        )
        val gradTop: FloatArray get() = gradRgba(0)
        val gradMid: FloatArray get() = gradRgba(4)
        val gradBottom: FloatArray get() = gradRgba(8)
        val midPoint: Float get() = values[WConfigLayout.GRAD_OFFSET + 12]

        // Raw Config.layers byte accessors (relative byte offsets inside 24-byte layers block).
        fun lb(rel: Int): Int = layers[rel].toInt() and 0xFF
        val rainEnabled: Boolean get() = lb(WConfigLayout.LB_RAIN_ENABLED) != 0
        val snowEnabled: Boolean get() = lb(WConfigLayout.LB_SNOW_ENABLED) != 0
        val fogEnabled: Boolean get() = lb(WConfigLayout.LB_FOG_ENABLED) != 0
        val lightningEnabled: Boolean get() = lb(WConfigLayout.LB_LIGHTNING_ENABLED) != 0
        val lightningCloudFlashEnabled: Boolean get() = lb(WConfigLayout.LB_LIGHTNING_CLOUD_FLASH_ENABLED) != 0
        val starsEnabled: Boolean get() = lb(WConfigLayout.LB_STARS_ENABLED) != 0
        val shootingStarEnabled: Boolean get() = lb(WConfigLayout.LB_SHOOTING_STAR_ENABLED) != 0
        val sunRaysEnabled: Boolean get() = lb(WConfigLayout.LB_SUN_RAYS_ENABLED) != 0
        val sunSpikeBallEnabled: Boolean get() = lb(WConfigLayout.LB_SUN_SPIKE_BALL_ENABLED) != 0
        val sunRainbowEnabled: Boolean get() = lb(WConfigLayout.LB_SUN_RAINBOW_ENABLED) != 0
        val sunIrisEnabled: Boolean get() = lb(WConfigLayout.LB_SUN_IRIS_ENABLED) != 0
        val moonEnabled: Boolean get() = lb(WConfigLayout.LB_MOON_ENABLED) != 0
        val hailEnabled: Boolean get() = lb(WConfigLayout.LB_HAIL_ENABLED) != 0
        val sleetEnabled: Boolean get() = lb(WConfigLayout.LB_SLEET_ENABLED) != 0
        val windEnabled: Boolean get() = lb(WConfigLayout.LB_WIND_ENABLED) != 0
        val fringeEnabled: Boolean get() = lb(WConfigLayout.LB_FRINGE_ENABLED) != 0
        val foregroundParticlesEnabled: Boolean get() = lb(WConfigLayout.LB_FOREGROUND_PARTICLES_ENABLED) != 0
        val cloudBlanketEnabled: Boolean get() = lb(WConfigLayout.LB_CLOUD_BLANKET) != 0
        val cloudBBGEnabled: Boolean get() = lb(WConfigLayout.LB_CLOUD_BBG) != 0
        val cloudBGEnabled: Boolean get() = lb(WConfigLayout.LB_CLOUD_BG) != 0
        val cloudFGEnabled: Boolean get() = lb(WConfigLayout.LB_CLOUD_FG) != 0
        val cloudFFGEnabled: Boolean get() = lb(WConfigLayout.LB_CLOUD_FFG) != 0
        val collisionType: Int get() = lb(WConfigLayout.LB_COLLISION_TYPE)
    }

    private fun recBase(i: Int) = recordsOffset + i * WConfigLayout.RECORD_SIZE
    private fun strAt(idx: Int): String = if (idx in strings.indices) strings[idx] else ""

    private fun cloudSlot(b: Int, slot: Int): CloudSlot {
        val off = b + 40 + slot * 4
        val sIdx = buf.getShort(off).toInt() and 0xFFFF
        val cnt = buf.getShort(off + 2).toInt() and 0xFFFF
        return CloudSlot(strAt(sIdx), cnt)
    }

    fun resolve(
        tag: Int,
        elevDeg: Float,
        windKmh: Float,
        landscape: Boolean = true,
        cloudKind: Int = 0,
    ): Resolved {
        // Pick nearest elevation among dumped elevations for (tag, cloudKind, landscape) at wind=0.
        var best0 = -1
        var bestScore0 = Float.MAX_VALUE
        for (i in 0 until recordCount) {
            val b = recBase(i)
            if ((buf.get(b).toInt() and 0xFF) != tag) continue
            if ((buf.get(b + 1).toInt() and 0xFF) != cloudKind) continue
            val land = (buf.get(b + 3).toInt() and 0xFF) != 0
            if (land != landscape) continue
            val w = buf.getFloat(b + 12)
            if (abs(w) > 0.01f) continue
            val d = buf.getFloat(b + 8)
            val score = abs(d - elevDeg)
            if (score < bestScore0) { bestScore0 = score; best0 = i }
        }
        if (best0 < 0 && landscape) return resolve(tag, elevDeg, windKmh, false, cloudKind)
        if (best0 < 0) throw IllegalStateException("No config record for tag=$tag ck=$cloudKind land=$landscape")

        val b0 = recBase(best0)
        val deg0 = buf.getFloat(b0 + 8)
        val isPM0 = buf.get(b0 + 2).toInt() and 0xFF
        // Find matching wind=8 record at same elevation & isPM & landscape.
        var best8 = -1
        var bestScore8 = Float.MAX_VALUE
        for (i in 0 until recordCount) {
            val b = recBase(i)
            if ((buf.get(b).toInt() and 0xFF) != tag) continue
            if ((buf.get(b + 1).toInt() and 0xFF) != cloudKind) continue
            if ((buf.get(b + 3).toInt() and 0xFF) != (if (landscape) 1 else 0)) continue
            if ((buf.get(b + 2).toInt() and 0xFF) != isPM0) continue
            if (abs(buf.getFloat(b + 8) - deg0) > 0.01f) continue
            val w = buf.getFloat(b + 12)
            val score = abs(w - 8f)
            if (score < bestScore8) { bestScore8 = score; best8 = i }
        }
        val t = if (best8 >= 0 && abs(bestScore8) < 4f) (windKmh / 8f).coerceIn(0f, 1f) else 0f
        val b1 = if (t > 0f) recBase(best8) else b0

        val layers = ByteArray(24)
        for (j in 0 until 24) {
            // Layer booleans come from wind=0 config (layers rarely depend on wind bucket).
            layers[j] = buf.get(b0 + 16 + j)
        }
        val clouds = ArrayList<CloudSlot>(5)
        for (s in 0 until 5) clouds.add(cloudSlot(b0, s))
        val moonIdx = buf.getShort(b0 + WConfigLayout.MOON_STR_OFFSET).toInt() and 0xFFFF
        val vals = FloatArray(valuesStride)
        val v0 = b0 + 60
        val v1 = b1 + 60
        for (j in 0 until valuesStride) {
            vals[j] = if (t == 0f) buf.getFloat(v0 + j * 4) else {
                val a = buf.getFloat(v0 + j * 4)
                a + (buf.getFloat(v1 + j * 4) - a) * t
            }
        }
        return Resolved(tag, deg0, windKmh, landscape, isPM0, layers, clouds, strAt(moonIdx), vals, strings)
    }

    companion object {
        private const val ASSET_PATH = "weather_bg/configs/config_pack.bin"
        @Volatile private var instance: WConfigPack? = null

        fun get(context: Context): WConfigPack {
            instance?.let { return it }
            synchronized(this) {
                instance?.let { return it }
                val bytes = context.assets.open(ASSET_PATH).use { it.readBytes() }
                val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                val magic = bb.int
                require(magic == WConfigLayout.MAGIC) { "Bad WCFG magic 0x${Integer.toHexString(magic)}" }
                val count = bb.getInt(8)
                val recOff = bb.getInt(12)
                val stride = bb.getInt(16)
                val recSize = bb.getInt(20)
                require(count == WConfigLayout.RECORD_COUNT && stride == WConfigLayout.VALUES_STRIDE && recSize == WConfigLayout.RECORD_SIZE) {
                    "Unexpected config_pack layout: count=$count stride=$stride recSize=$recSize"
                }
                var p = 24
                val strCount = bb.getShort(p).toInt() and 0xFFFF
                p += 2
                val arr = Array(strCount) { "" }
                for (s in 0 until strCount) {
                    val len = bb.getShort(p).toInt() and 0xFFFF
                    p += 2
                    val sb = ByteArray(len)
                    System.arraycopy(bytes, p, sb, 0, len)
                    arr[s] = String(sb, Charsets.UTF_8)
                    p += len
                }
                require(p <= recOff) { "String pool overruns recordsOffset" }
                val pack = WConfigPack(bb, recOff, count, stride, arr)
                instance = pack
                return pack
            }
        }
    }
}

internal fun weatherConditionToAppleTag(condition: io.github.spockets906.iweather.core.model.WeatherCondition, isDay: Boolean): Int {
    return when (condition) {
        io.github.spockets906.iweather.core.model.WeatherCondition.CLEAR -> 4 // clear
        io.github.spockets906.iweather.core.model.WeatherCondition.MOSTLY_CLEAR -> 19 // mostlyClear
        io.github.spockets906.iweather.core.model.WeatherCondition.PARTLY_CLOUDY -> 21 // partlyCloudy
        io.github.spockets906.iweather.core.model.WeatherCondition.MOSTLY_CLOUDY -> 20 // mostlyCloudy
        io.github.spockets906.iweather.core.model.WeatherCondition.OVERCAST -> 5 // cloudy
        io.github.spockets906.iweather.core.model.WeatherCondition.FOG -> 8 // foggy
        io.github.spockets906.iweather.core.model.WeatherCondition.DRIZZLE -> 22 // light rain uses shared rain config
        io.github.spockets906.iweather.core.model.WeatherCondition.FREEZING_DRIZZLE -> 9 // freezingDrizzle
        io.github.spockets906.iweather.core.model.WeatherCondition.RAIN -> 22 // rain
        io.github.spockets906.iweather.core.model.WeatherCondition.FREEZING_RAIN -> 10 // freezingRain
        io.github.spockets906.iweather.core.model.WeatherCondition.HEAVY_RAIN -> 22 // heavy rain uses shared rain config
        io.github.spockets906.iweather.core.model.WeatherCondition.RAIN_SHOWERS -> if (isDay) 29 else 29 // sunShowers / showers handled by cloudKind
        io.github.spockets906.iweather.core.model.WeatherCondition.SNOW -> 26 // snow
        io.github.spockets906.iweather.core.model.WeatherCondition.HEAVY_SNOW -> 26 // shared snow config
        io.github.spockets906.iweather.core.model.WeatherCondition.SNOW_SHOWERS -> 26 // shared snow config
        io.github.spockets906.iweather.core.model.WeatherCondition.THUNDERSTORM -> 30 // thunderstorms
        io.github.spockets906.iweather.core.model.WeatherCondition.THUNDERSTORM_HAIL -> 12 // hail / strongStorms
        io.github.spockets906.iweather.core.model.WeatherCondition.UNKNOWN -> 5
    }
}
