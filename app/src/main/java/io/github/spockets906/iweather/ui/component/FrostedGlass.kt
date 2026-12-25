package io.github.spockets906.iweather.ui.component

import android.graphics.Bitmap
import android.graphics.Canvas
import android.opengl.GLSurfaceView
import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.roundToInt

@Stable
class FrostedBackdrop internal constructor() {
    var blurredImage: ImageBitmap? by mutableStateOf(null)
        internal set
    var scale by mutableFloatStateOf(1f)
        internal set
    var originXInWindow by mutableFloatStateOf(0f)
        internal set
    var originYInWindow by mutableFloatStateOf(0f)
        internal set
}

val LocalFrostedBackdrop = staticCompositionLocalOf { FrostedBackdrop() }

private class FrostedBoundsHolder {
    var coords: LayoutCoordinates? by mutableStateOf(null)
}

/**
 * Three-pass sliding box blur per axis (Gaussian approximation, sigma ~= sqrt(3)*r/2).
 * Clamps at image borders so edges do not fade to black. Pure JVM / unit-testable.
 */
fun gaussianBlurApproxArgb(pixels: IntArray, width: Int, height: Int, boxRadius: Int): IntArray {
    val n = width * height
    val a = pixels.copyOf()
    if (boxRadius < 1 || width < 1 || height < 1) return a
    val b = IntArray(n)
    val count = 2 * boxRadius + 1
    val half = count / 2

    repeat(3) {
        // Horizontal pass: a -> b
        for (y in 0 until height) {
            val row = y * width
            var sumA = 0
            var sumR = 0
            var sumG = 0
            var sumB = 0
            for (k in -boxRadius..boxRadius) {
                val p = a[row + k.coerceIn(0, width - 1)]
                sumA += (p ushr 24) and 0xFF
                sumR += (p ushr 16) and 0xFF
                sumG += (p ushr 8) and 0xFF
                sumB += p and 0xFF
            }
            for (x in 0 until width) {
                b[row + x] = (((sumA + half) / count) shl 24) or
                    (((sumR + half) / count) shl 16) or
                    (((sumG + half) / count) shl 8) or
                    ((sumB + half) / count)
                val pOut = a[row + (x - boxRadius).coerceIn(0, width - 1)]
                val pIn = a[row + (x + boxRadius + 1).coerceIn(0, width - 1)]
                sumA += ((pIn ushr 24) and 0xFF) - ((pOut ushr 24) and 0xFF)
                sumR += ((pIn ushr 16) and 0xFF) - ((pOut ushr 16) and 0xFF)
                sumG += ((pIn ushr 8) and 0xFF) - ((pOut ushr 8) and 0xFF)
                sumB += (pIn and 0xFF) - (pOut and 0xFF)
            }
        }
        // Vertical pass: b -> a
        for (x in 0 until width) {
            var sumA = 0
            var sumR = 0
            var sumG = 0
            var sumB = 0
            for (k in -boxRadius..boxRadius) {
                val p = b[k.coerceIn(0, height - 1) * width + x]
                sumA += (p ushr 24) and 0xFF
                sumR += (p ushr 16) and 0xFF
                sumG += (p ushr 8) and 0xFF
                sumB += p and 0xFF
            }
            for (y in 0 until height) {
                val idx = y * width + x
                a[idx] = (((sumA + half) / count) shl 24) or
                    (((sumR + half) / count) shl 16) or
                    (((sumG + half) / count) shl 8) or
                    ((sumB + half) / count)
                val pOut = b[(y - boxRadius).coerceIn(0, height - 1) * width + x]
                val pIn = b[(y + boxRadius + 1).coerceIn(0, height - 1) * width + x]
                sumA += ((pIn ushr 24) and 0xFF) - ((pOut ushr 24) and 0xFF)
                sumR += ((pIn ushr 16) and 0xFF) - ((pOut ushr 16) and 0xFF)
                sumG += ((pIn ushr 8) and 0xFF) - ((pOut ushr 8) and 0xFF)
                sumB += (pIn and 0xFF) - (pOut and 0xFF)
            }
        }
    }
    return a
}

private fun View.findGlSurfaceView(): GLSurfaceView? = when {
    this is GLSurfaceView -> this
    this is ViewGroup -> {
        var found: GLSurfaceView? = null
        for (i in 0 until childCount) {
            found = getChildAt(i)?.findGlSurfaceView()
            if (found != null) break
        }
        found
    }
    else -> null
}

@Composable
fun rememberFrostedBackdrop(enabled: Boolean = true): FrostedBackdrop {
    val rootView = LocalView.current
    val density = LocalDensity.current.density
    val backdrop = remember { FrostedBackdrop() }

    LaunchedEffect(enabled, rootView) {
        if (!enabled) {
            backdrop.blurredImage = null
            return@LaunchedEffect
        }
        var foundGlView: GLSurfaceView? = null
        repeat(60) {
            if (!isActive || foundGlView != null) return@repeat
            foundGlView = (rootView.rootView as? View)?.findGlSurfaceView() ?: rootView.findGlSurfaceView()
            if (foundGlView == null) delay(50)
        }
        val surfaceView = foundGlView ?: return@LaunchedEffect
        val handler = Handler(Looper.getMainLooper())
        var fullBitmap: Bitmap? = null
        var scaledBitmap: Bitmap? = null
        var outBitmap: Bitmap? = null
        var pixels: IntArray? = null

        while (isActive) {
            val frameStart = SystemClock.elapsedRealtime()
            val surface = surfaceView.holder?.surface
            val w = surfaceView.width
            val h = surfaceView.height
            if (surface == null || !surface.isValid || w <= 0 || h <= 0) {
                delay(80)
                continue
            }
            var full = fullBitmap
            if (full == null || full.width != w || full.height != h) {
                full = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                fullBitmap = full
            }
            val copyResult = runCatching {
                suspendCancellableCoroutine { cont ->
                    try {
                        PixelCopy.request(
                            surfaceView,
                            full,
                            { result -> if (cont.isActive) cont.resume(result) },
                            handler,
                        )
                    } catch (_: IllegalArgumentException) {
                        if (cont.isActive) cont.resume(PixelCopy.ERROR_SOURCE_NO_DATA)
                    }
                }
            }.getOrDefault(PixelCopy.ERROR_UNKNOWN)

            if (copyResult == PixelCopy.SUCCESS) {
                val loc = IntArray(2)
                surfaceView.getLocationInWindow(loc)
                backdrop.originXInWindow = loc[0].toFloat()
                backdrop.originYInWindow = loc[1].toFloat()
                val scale = 0.25f
                val radiusPx = (22f * density * scale).roundToInt().coerceAtLeast(1)
                val sw = (w * scale).roundToInt().coerceAtLeast(1)
                val sh = (h * scale).roundToInt().coerceAtLeast(1)
                val scaled = scaledBitmap?.takeIf { it.width == sw && it.height == sh }
                    ?: Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888).also { scaledBitmap = it }
                Canvas(scaled).drawBitmap(full, android.graphics.Rect(0, 0, w, h), android.graphics.Rect(0, 0, sw, sh), null)
                val px = pixels?.takeIf { it.size == sw * sh } ?: IntArray(sw * sh).also { pixels = it }
                scaled.getPixels(px, 0, sw, 0, 0, sw, sh)
                val blurred = withContext(Dispatchers.Default) {
                    gaussianBlurApproxArgb(px, sw, sh, radiusPx)
                }
                val out = outBitmap?.takeIf { it.width == sw && it.height == sh }
                    ?: Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888).also { outBitmap = it }
                out.setPixels(blurred, 0, sw, 0, 0, sw, sh)
                backdrop.scale = scaled.width.toFloat() / w.toFloat()
                backdrop.blurredImage = out.asImageBitmap()
            }
            val elapsed = SystemClock.elapsedRealtime() - frameStart
            delay((33L - elapsed).coerceAtLeast(8L))
        }
    }

    return backdrop
}

@Composable
fun Modifier.frostedGlass(
    backdrop: FrostedBackdrop,
    shape: Shape,
    tintColor: Color = Color(0x1F0B1524),
    borderColor: Color = Color(0x2EFFFFFF),
    borderWidth: Float = 0.5f,
    cornerRadiusDp: Float = 20f,
): Modifier {
    val holder = remember { FrostedBoundsHolder() }
    val densityPx = LocalDensity.current.density
    return this
        .onGloballyPositioned { c ->
            holder.coords = c
        }
        .clip(shape)
        .drawWithContent {
            val image = backdrop.blurredImage
            val bounds = holder.coords?.takeIf { it.isAttached }?.boundsInWindow()
            if (image != null && bounds != null) {
                val sx = ((bounds.left - backdrop.originXInWindow) * backdrop.scale).roundToInt()
                    .coerceIn(0, (image.width - 1).coerceAtLeast(0))
                val sy = ((bounds.top - backdrop.originYInWindow) * backdrop.scale).roundToInt()
                    .coerceIn(0, (image.height - 1).coerceAtLeast(0))
                val sw = (bounds.width * backdrop.scale).roundToInt()
                    .coerceIn(1, (image.width - sx).coerceAtLeast(1))
                val sh = (bounds.height * backdrop.scale).roundToInt()
                    .coerceIn(1, (image.height - sy).coerceAtLeast(1))
                drawImage(
                    image = image,
                    srcOffset = IntOffset(sx, sy),
                    srcSize = IntSize(sw, sh),
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    filterQuality = FilterQuality.Medium,
                )
            } else {
                drawRect(Color(0x421A2A44))
            }
            drawRect(tintColor)
            drawContent()
            drawRoundRect(
                color = borderColor,
                topLeft = Offset.Zero,
                size = size,
                cornerRadius = CornerRadius(cornerRadiusDp * densityPx),
                style = Stroke(width = borderWidth * densityPx, cap = StrokeCap.Round),
            )
        }
}
