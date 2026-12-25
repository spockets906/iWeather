package io.github.spockets906.iweather.ui.screen

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.spockets906.iweather.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private object MoonSphereRenderer {
    private const val PHASE_STEPS = 360

    private val bitmapCache = object : LruCache<String, ImageBitmap>(28 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return value.width * value.height * 4
        }
    }

    private var albedo: FloatArray? = null
    private var texW = 0
    private var texH = 0

    private fun ensureTexture(context: Context): Boolean {
        albedo?.let { return true }
        synchronized(this) {
            albedo?.let { return true }
            val bmp = runCatching {
                BitmapFactory.decodeResource(context.applicationContext.resources, R.drawable.moon_surface)
            }.getOrNull() ?: return false
            val w = bmp.width
            val h = bmp.height
            val pixels = IntArray(w * h)
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)
            val map = FloatArray(w * h)
            for (i in pixels.indices) {
                val p = pixels[i]
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
                map[i] = min(1f, lum.pow(1.15f) * 1.55f)
            }
            bmp.recycle()
            texW = w
            texH = h
            albedo = map
            return true
        }
    }

    fun phaseStepOf(phaseFraction: Double): Int {
        val f = ((phaseFraction % 1.0) + 1.0) % 1.0
        return (f * PHASE_STEPS).roundToInt() % PHASE_STEPS
    }

    fun peek(sizePx: Int, step: Int): ImageBitmap? {
        if (sizePx <= 0) return null
        return bitmapCache.get("$sizePx:$step")
    }

    suspend fun render(context: Context, sizePx: Int, step: Int): ImageBitmap {
        peek(sizePx, step)?.let { return it }
        return withContext(Dispatchers.Default) {
            bitmapCache.get("$sizePx:$step")?.let { return@withContext it }
            val tex = albedo
            val map = if (tex != null) tex else {
                ensureTexture(context)
                albedo
            }
            if (map == null) {
                return@withContext fallbackBitmap(sizePx)
            }
            val w = texW
            val h = texH
            val d = sizePx.coerceIn(16, 1024)
            val pixels = IntArray(d * d)
            val r = d * 0.5f - 0.8f
            val c = d * 0.5f - 0.5f
            val phi = (step.toDouble() / PHASE_STEPS) * 2.0 * PI
            val sx0 = sin(phi).toFloat()
            val sy0 = 0.08f
            val sz0 = -cos(phi).toFloat()
            val sl = sqrt(sx0 * sx0 + sy0 * sy0 + sz0 * sz0)
            val sx = sx0 / sl
            val sy = sy0 / sl
            val sz = sz0 / sl
            val wm1 = w - 1
            val hm1 = h - 1

            for (py in 0 until d) {
                val ny = (c - py) / r
                for (px in 0 until d) {
                    val nx = (px - c) / r
                    val r2 = nx * nx + ny * ny
                    val idx = py * d + px
                    if (r2 > 1.015f) {
                        pixels[idx] = 0
                        continue
                    }
                    val edgeA = min(1f, max(0f, (1f - sqrt(r2)) * r * 0.85f + 0.5f))
                    val nz = sqrt(max(0f, 1f - min(1f, r2)))
                    val u = 0.5f + (atan2(nx, nz) / (2f * PI.toFloat()))
                    val v = (0.5f - asin(max(-1f, min(1f, ny))) / PI.toFloat())
                    val ux = if (u < 0f) u + 1f else u
                    val tx = (ux * wm1).coerceIn(0f, wm1.toFloat())
                    val ty = (v * hm1).coerceIn(0f, hm1.toFloat())
                    val x0 = min(wm1 - 1, tx.toInt())
                    val y0 = min(hm1 - 1, ty.toInt())
                    val dx = tx - x0
                    val dy = ty - y0
                    val row0 = y0 * w + x0
                    val row1 = row0 + w
                    val t00 = map[row0]
                    val t10 = map[row0 + 1]
                    val t01 = map[row1]
                    val t11 = map[row1 + 1]
                    val albedoS = (t00 * (1f - dx) + t10 * dx) * (1f - dy) + (t01 * (1f - dx) + t11 * dx) * dy

                    val mu = max(0f, nx * sx + ny * sy + nz * sz)
                    val mu0 = max(0f, nz)
                    val ls = mu / (mu + mu0 + 0.15f) * 2.15f
                    val shade = 0.85f * ls + 0.15f * mu
                    val lit = (albedoS * shade + 0.05f * albedoS).coerceIn(0f, 1f)
                    val rr = min(1f, lit * 0.95f)
                    val gg = min(1f, lit * 0.98f)
                    val bb = min(1f, lit * 1.03f)
                    val a = (edgeA * 255f).roundToInt().coerceIn(0, 255)
                    pixels[idx] = (a shl 24) or
                        ((rr * 255f).roundToInt() shl 16) or
                        ((gg * 255f).roundToInt() shl 8) or
                        (bb * 255f).roundToInt()
                }
            }
            val bmp = Bitmap.createBitmap(pixels, d, d, Bitmap.Config.ARGB_8888)
            val image = bmp.asImageBitmap()
            bitmapCache.put("$sizePx:$step", image)
            image
        }
    }

    private fun fallbackBitmap(d: Int): ImageBitmap {
        val size = d.coerceIn(16, 512)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        return bmp.asImageBitmap()
    }
}

@Composable
internal fun MoonDisc(
    phaseFraction: Double,
    modifier: Modifier = Modifier,
    detailTexture: Boolean = true,
) {
    val context = LocalContext.current
    val step = remember(phaseFraction) { MoonSphereRenderer.phaseStepOf(phaseFraction) }
    var sizePx by remember { mutableStateOf(0) }
    var bitmap by remember(sizePx) { mutableStateOf(MoonSphereRenderer.peek(sizePx, step)) }

    LaunchedEffect(sizePx, step) {
        if (sizePx <= 0) return@LaunchedEffect
        val cached = MoonSphereRenderer.peek(sizePx, step)
        if (cached != null) {
            bitmap = cached
            return@LaunchedEffect
        }
        val rendered = MoonSphereRenderer.render(context, sizePx, step)
        bitmap = rendered
    }

    Canvas(
        modifier = modifier.onSizeChanged { sizePx = min(it.width, it.height) },
    ) {
        val img = bitmap
        val d = size.minDimension.roundToInt()
        val topLeft = IntOffset(((size.width - d) / 2f).roundToInt(), ((size.height - d) / 2f).roundToInt())
        if (img != null) {
            drawImage(
                image = img,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(img.width, img.height),
                dstOffset = topLeft,
                dstSize = IntSize(d, d),
            )
        } else {
            drawCircle(color = Color(0x282A3038), radius = size.minDimension / 2f, center = Offset(size.width / 2f, size.height / 2f))
        }
    }
}
