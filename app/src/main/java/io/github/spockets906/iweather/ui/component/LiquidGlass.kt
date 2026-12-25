package io.github.spockets906.iweather.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlin.math.roundToInt

private class FrostedPixelCopyBackdrop(private val source: FrostedBackdrop) : Backdrop {
    override val isCoordinatesDependent: Boolean get() = true

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        val image = source.blurredImage ?: return
        val pos = coordinates?.takeIf { it.isAttached }?.positionInWindow() ?: return
        val left = source.originXInWindow - pos.x
        val top = source.originYInWindow - pos.y
        drawImage(
            image = image,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(image.width, image.height),
            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
            dstSize = IntSize(
                (image.width / source.scale).roundToInt(),
                (image.height / source.scale).roundToInt(),
            ),
            filterQuality = FilterQuality.Medium,
        )
    }
}

val LocalGlassContentBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

// Melodia miniplayer liquidGlassModifier at max transparency tier (level = 1.0, baseAlpha = 0.10, levelAlpha = 0.16, scrimAlpha = 0.12)
@Composable
fun Modifier.liquidGlass(
    backdrop: FrostedBackdrop,
    shape: Shape,
    level: Float = 1f,
): Modifier {
    val imageBackdrop = remember(backdrop) { FrostedPixelCopyBackdrop(backdrop) }
    val contentLayer = LocalGlassContentBackdrop.current
    val sampleBackdrop = if (contentLayer != null) {
        rememberCombinedBackdrop(imageBackdrop, contentLayer)
    } else {
        imageBackdrop
    }
    val clampedLevel = level.coerceIn(0f, 1f)
    val transparency = 1f - clampedLevel * clampedLevel
    val surfaceAlpha = (0.10f + 0.16f) * transparency

    val glassLayer = if (backdrop.blurredImage == null) {
        Modifier
            .background(Color(0xD926364B), shape)
            .border(0.5.dp, Color.White.copy(alpha = 0.22f), shape)
    } else {
        Modifier.drawBackdrop(
            backdrop = sampleBackdrop,
            shape = { shape },
            effects = {
                blur(radius = 0.dp.toPx())
                val refractionHeightPx = (8f + 20f * clampedLevel).dp.toPx()
                // lens() subtracts refractionHeight from current padding; compensate so final padding stays 56.dp
                // and offset uniform matches the recorded layer bounds (avoids edge color clamping during refraction).
                padding = 56.dp.toPx() + refractionHeightPx
                lens(
                    refractionHeight = refractionHeightPx,
                    refractionAmount = (10f + 26f * clampedLevel).dp.toPx(),
                    depthEffect = true,
                    chromaticAberration = true,
                )
            },
            highlight = {
                Highlight(
                    width = 1.dp,
                    blurRadius = 0.5.dp,
                    alpha = (0.42f + 0.24f * clampedLevel).coerceIn(0f, 1f),
                )
            },
            shadow = {
                Shadow(
                    radius = 22.dp,
                    color = Color.Black.copy(alpha = 0.26f),
                )
            },
            innerShadow = {
                InnerShadow(
                    radius = 14.dp,
                    alpha = 0.20f,
                )
            },
            onDrawSurface = {
                drawRect(Color.White.copy(alpha = surfaceAlpha.coerceIn(0f, 0.32f)))
                drawRect(Color.Black.copy(alpha = (0.12f * transparency).coerceIn(0f, 0.4f)))
            },
        )
    }

    return this
        .shadow(
            elevation = 10.dp,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.28f),
            spotColor = Color.Black.copy(alpha = 0.28f),
        )
        .clip(shape)
        .then(glassLayer)
}
