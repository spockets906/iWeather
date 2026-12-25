package io.github.spockets906.iweather.ui.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.spockets906.iweather.core.weather.WeatherMath
import io.github.spockets906.iweather.ui.component.LocalFrostedBackdrop
import io.github.spockets906.iweather.ui.component.frostedGlass
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal val RefSecondary = Color(0x9EFFFFFF)
internal val RefTertiary = Color(0x66FFFFFF)
internal val AccentBlue = Color(0xFF5AC8FA)
internal val DeepBlue = Color(0xFF0A84FF)
internal val HairlineColor = Color(0x1AFFFFFF)

internal class CardScrollLink(
    val scrollState: ScrollState,
    val anchorOffsetPx: Float,
    val rootWindowY: () -> Float,
)

private class CardDrawInfo {
    var coords: LayoutCoordinates? = null
    var headerH = 0
}

@Composable
internal fun AtmosCard(
    modifier: Modifier = Modifier,
    cornerDp: Float = 20f,
    tintColor: Color = Color(0x260B1524),
    borderColor: Color = Color(0x2AFFFFFF),
    scrollLink: CardScrollLink? = null,
    header: (@Composable () -> Unit)? = null,
    bodyWeight: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val backdrop = LocalFrostedBackdrop.current
    val shape = RoundedCornerShape(cornerDp.dp)
    if (scrollLink == null) {
        Box(
            modifier = modifier.frostedGlass(
                backdrop = backdrop,
                shape = shape,
                tintColor = tintColor,
                borderColor = borderColor,
                cornerRadiusDp = cornerDp,
            ),
        ) {
            Column(content = content)
        }
        return
    }

    val info = remember { CardDrawInfo() }
    val cornerPx = with(LocalDensity.current) { cornerDp.dp.toPx() }
    fun distancePx(): Float {
        scrollLink.scrollState.value
        val c = info.coords
        if (c == null || !c.isAttached) return 0f
        return scrollLink.anchorOffsetPx - (c.positionInWindow().y - scrollLink.rootWindowY())
    }

    Column(
        modifier = modifier
            .onGloballyPositioned { c ->
                info.coords = c
            }
            .drawWithContent {
                val f2 = maxOf(0f, distancePx())
                if (f2 < size.height - 0.5f) {
                    val path = Path()
                    path.addRoundRect(RoundRect(0f, f2, size.width, size.height, CornerRadius(cornerPx, cornerPx)))
                    clipPath(path) {
                        this@drawWithContent.drawContent()
                    }
                }
            }
            .frostedGlass(
                backdrop = backdrop,
                shape = shape,
                tintColor = tintColor,
                borderColor = borderColor,
                cornerRadiusDp = cornerDp,
            ),
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.Start,
    ) {
        if (header != null) {
            Box(
                modifier = Modifier
                    .zIndex(1f)
                    .fillMaxWidth()
                    .onSizeChanged { info.headerH = it.height }
                    .offset {
                        val fA = distancePx()
                        val outerH = info.coords?.size?.height ?: 0
                        val fMax = maxOf(0f, (outerH - info.headerH).toFloat())
                        IntOffset(0, fA.coerceIn(0f, fMax).roundToInt())
                    }
                    .graphicsLayer {
                        val fA = distancePx()
                        val outerH = info.coords?.size?.height ?: 0
                        val fMax = maxOf(0f, (outerH - info.headerH).toFloat())
                        alpha = if (fA > fMax && info.headerH > 0) {
                            (1f - (fA - fMax) / info.headerH).coerceIn(0f, 1f)
                        } else {
                            1f
                        }
                    },
                contentAlignment = Alignment.TopStart,
            ) {
                header()
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (bodyWeight) Modifier.weight(1f) else Modifier)
                .drawWithContent {
                    val fA = distancePx()
                    val outerH = info.coords?.size?.height ?: 0
                    val fMax = maxOf(0f, (outerH - info.headerH).toFloat())
                    val f7 = if (header != null) fA.coerceIn(0f, fMax).roundToInt().toFloat() else maxOf(0f, fA)
                    if (f7 <= 0f) {
                        drawContent()
                    } else {
                        clipRect(0f, f7, size.width, size.height) {
                            this@drawWithContent.drawContent()
                        }
                    }
                },
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.Start,
            content = content,
        )
    }
}

@Composable
internal fun AtmosCardHeader(title: String, icon: ImageVector, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = RefSecondary, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = title,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = RefSecondary,
        )
        if (trailing != null) {
            Spacer(Modifier.weight(1f))
            trailing()
        }
    }
}

@Composable
internal fun ThickCloseIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(14.dp)) {
        val w = size.width
        val h = size.height
        val sw = 5.2.dp.toPx()
        drawLine(color = color, start = Offset(0f, 0f), end = Offset(w, h), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(color = color, start = Offset(w, 0f), end = Offset(0f, h), strokeWidth = sw, cap = StrokeCap.Round)
    }
}

@Composable
internal fun DetailScaffold(
    title: String,
    icon: ImageVector? = null,
    onBack: () -> Unit,
    showTitle: Boolean = true,
    titleIcon: (@Composable () -> Unit)? = null,
    headerRight: (@Composable () -> Unit)? = null,
    scrollState: ScrollState = rememberScrollState(),
    stickyHeader: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 52.dp)
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                .background(Color(0xFF0E0E10)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(start = 10.dp, end = 14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(y = 10.dp)
                        .size(44.dp)
                        .background(Color(0xFF262628), CircleShape)
                        .border(0.7.dp, Color(0x33FFFFFF), CircleShape)
                        .clip(CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    ThickCloseIcon(color = Color.White)
                }
                if (showTitle) {
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (titleIcon != null) {
                            titleIcon()
                        } else if (icon != null) {
                            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
                        }
                        Spacer(Modifier.width(7.dp))
                        Text(text = title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
                headerRight?.let {
                    Box(modifier = Modifier.align(Alignment.CenterEnd)) { it() }
                }
            }
            if (stickyHeader != null) {
                Column(content = stickyHeader)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(start = 16.dp, end = 16.dp, bottom = 44.dp),
                content = content,
            )
        }
    }
}

@Composable
internal fun DetailCard(
    modifier: Modifier = Modifier,
    padding: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF1C1C1E))
            .border(0.7.dp, Color(0x14FFFFFF), RoundedCornerShape(20.dp)),
    ) {
        Column(
            modifier = Modifier.padding(
                start = 16.dp,
                end = 16.dp,
                top = if (padding) 14.dp else 10.dp,
                bottom = if (padding) 14.dp else 6.dp,
            ),
            content = content,
        )
    }
}

@Composable
internal fun DetailSection(
    title: String?,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (title != null) {
        Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(top = 22.dp, bottom = if (subtitle != null) 4.dp else 10.dp),
        )
    }
    if (subtitle != null) {
        Text(
            text = subtitle,
            fontSize = 13.sp,
            color = RefSecondary,
            modifier = Modifier.padding(bottom = 10.dp),
        )
    }
    DetailCard(content = content)
}

@Composable
internal fun DetailRow(
    label: String,
    value: String,
    valueColor: Color = Color.White,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = FontWeight.Normal,
            color = Color(0xCCFFFFFF),
            modifier = Modifier.weight(1f),
        )
        Text(text = value, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = valueColor)
    }
}

@Composable
internal fun DetailDivider() {
    Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(HairlineColor))
}

@Composable
internal fun SegmentSwitch(left: String, right: String, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(Color(0xFF2C2C2E), RoundedCornerShape(22.dp))
            .padding(3.dp),
    ) {
        listOf(left, right).forEachIndexed { idx, label ->
            val active = selected == idx
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .clip(RoundedCornerShape(19.dp))
                    .then(if (active) Modifier.background(Color(0xFF636366)) else Modifier)
                    .clickable { onSelect(idx) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (active) Color.White else RefSecondary,
                )
            }
        }
    }
}

@Composable
internal fun GradientScaleBar(colors: List<Color>, fraction: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxWidth().height(10.dp)) {
        val r = size.height / 2f
        drawRoundRect(
            brush = Brush.horizontalGradient(colors),
            topLeft = Offset(r, 0f),
            size = Size(size.width - 2 * r, size.height),
            cornerRadius = CornerRadius(r),
        )
        val cx = (size.width * fraction.coerceIn(0f, 1f)).coerceIn(r, size.width - r)
        drawCircle(Color(0x59000000), radius = r * 1.05f, center = Offset(cx, size.height / 2f + 1f))
        drawCircle(Color.White, radius = r * 0.82f, center = Offset(cx, size.height / 2f))
    }
}

@Composable
internal fun AqiScaleBar(aqi: Float?, modifier: Modifier = Modifier) {
    val colors = ChinaAqiColors
    Canvas(modifier = modifier.fillMaxWidth().height(10.dp)) {
        val cy = size.height / 2f
        val barH = 5.dp.toPx()
        drawRoundRect(
            brush = Brush.horizontalGradient(colors),
            topLeft = Offset(0f, cy - barH / 2f),
            size = Size(size.width, barH),
            cornerRadius = CornerRadius(barH / 2f, barH / 2f),
        )
        if (aqi != null) {
            val cx = size.width * (aqi / 500f).coerceIn(0f, 1f)
            drawCircle(Color(0x59000000), radius = 5.dp.toPx(), center = Offset(cx, cy))
            drawCircle(Color.White, radius = 3.5.dp.toPx(), center = Offset(cx, cy))
        }
    }
}

internal val ChinaAqiColors = listOf(
    Color(0xFF34C759), Color(0xFFFFD60A), Color(0xFFFF9F0A),
    Color(0xFFFF3B30), Color(0xFFBF40BF), Color(0xFF8E1C30),
)

internal val UvScaleColors = listOf(
    Color(0xFF34C759), Color(0xFFFFD60A), Color(0xFFFF9F0A), Color(0xFFFF3B30), Color(0xFFAF52DE),
)

@Composable
internal fun CompassDial(directionDeg: Double?, level: Int?, modifier: Modifier = Modifier) {
    val textMeasurer = rememberTextMeasurer()
    val baseStyle = androidx.compose.material3.LocalTextStyle.current
    val cardinalStyle = baseStyle.copy(color = Color(0xFFE5E8EB), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    val levelStyle = baseStyle.copy(color = Color(0xFFE7EAED), fontSize = 15.sp, fontWeight = FontWeight.Bold)
    val unitStyle = baseStyle.copy(color = Color(0xFFE7EAED), fontSize = 12.sp, fontWeight = FontWeight.Bold)

    Canvas(modifier = modifier) {
        val c = center
        val sc = size.minDimension / 112.dp.toPx()

        val innerRingBrush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color.Transparent,
                26.0f / 33.0f to Color.Transparent,
                27.3f / 33.0f to Color(0x4D000000),
                28.5f / 33.0f to Color(0x4D000000),
                1.0f to Color.Transparent,
            ),
            center = c,
            radius = 33.dp.toPx() * sc,
        )
        drawCircle(brush = innerRingBrush, radius = 33.dp.toPx() * sc, center = c)

        val rTickInner = 40.dp.toPx() * sc
        val rTickOuter = 49.dp.toPx() * sc
        val tickStroke = 1.dp.toPx() * sc
        for (i in 0 until 108) {
            val deg = i * (360.0 / 108.0)
            val nearCardinal = listOf(0.0, 90.0, 180.0, 270.0, 360.0).any { ref ->
                kotlin.math.abs(deg - ref) < 11.0
            }
            if (nearCardinal) continue
            val rad = Math.toRadians(deg - 90.0)
            val dx = cos(rad).toFloat()
            val dy = sin(rad).toFloat()
            drawLine(
                color = Color(0x47FFFFFF),
                start = Offset(c.x + dx * rTickInner, c.y + dy * rTickInner),
                end = Offset(c.x + dx * rTickOuter, c.y + dy * rTickOuter),
                strokeWidth = tickStroke,
            )
        }

        val rCard = 44.5.dp.toPx() * sc
        listOf("北" to 0.0, "东" to 90.0, "南" to 180.0, "西" to 270.0).forEach { (txt, deg) ->
            val rad = Math.toRadians(deg - 90.0)
            val tx = c.x + (cos(rad) * rCard).toFloat()
            val ty = c.y + (sin(rad) * rCard).toFloat()
            val lr = textMeasurer.measure(txt, cardinalStyle)
            drawText(lr, topLeft = Offset(tx - lr.size.width / 2f, ty - lr.size.height / 2f))
        }

        val lrNum = textMeasurer.measure(level?.toString() ?: "--", levelStyle)
        drawText(
            lrNum,
            topLeft = Offset(c.x - lrNum.size.width / 2f, c.y - 7.dp.toPx() * sc - lrNum.size.height / 2f),
        )
        if (level != null) {
            val lrUnit = textMeasurer.measure("级", unitStyle)
            drawText(
                lrUnit,
                topLeft = Offset(c.x - lrUnit.size.width / 2f, c.y + 5.5.dp.toPx() * sc - lrUnit.size.height / 2f),
            )
        }

        if (directionDeg == null) return@Canvas
        val fromRad = Math.toRadians(directionDeg - 90.0)
        val ux = cos(fromRad).toFloat()
        val uy = sin(fromRad).toFloat()
        val needleColor = Color.White
        val sw = 2.dp.toPx() * sc

        val lineStart = Offset(c.x + ux * 26.dp.toPx() * sc, c.y + uy * 26.dp.toPx() * sc)
        val capCenter = Offset(c.x + ux * 44.5.dp.toPx() * sc, c.y + uy * 44.5.dp.toPx() * sc)
        drawLine(needleColor, lineStart, capCenter, strokeWidth = sw, cap = StrokeCap.Round)
        drawCircle(needleColor, radius = 5.2.dp.toPx() * sc, center = capCenter)

        val tip = Offset(c.x - ux * 48.5.dp.toPx() * sc, c.y - uy * 48.5.dp.toPx() * sc)
        val shaftStart = Offset(c.x - ux * 26.dp.toPx() * sc, c.y - uy * 26.dp.toPx() * sc)
        drawLine(needleColor, shaftStart, tip, strokeWidth = sw, cap = StrokeCap.Round)
        val halfSpread = 5.2.dp.toPx() * sc
        val bx = c.x - ux * 36.dp.toPx() * sc
        val by = c.y - uy * 36.dp.toPx() * sc
        val pxOff = -uy * halfSpread
        val pyOff = ux * halfSpread
        val arrowPath = Path().apply {
            moveTo(tip.x, tip.y)
            lineTo(bx + pxOff, by + pyOff)
            lineTo(bx - pxOff, by - pyOff)
            close()
        }
        drawPath(arrowPath, needleColor)
    }
}

@Composable
internal fun PressureDial(pressureHpa: Double?, modifier: Modifier = Modifier, compact: Boolean = true) {
    val fraction = pressureHpa?.let { ((it - 950.0) / (1050.0 - 950.0)).coerceIn(0.0, 1.0).toFloat() }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = if (compact) size.height * 0.56f else size.height * 0.62f
            val r = minOf(size.width, size.height) * (if (compact) 0.40f else 0.38f)
            val startAngle = 150.0
            val sweep = 240.0
            for (i in 0..60) {
                val f = i / 60.0
                val deg = startAngle + sweep * f
                val rad = Math.toRadians(deg)
                val major = i % 10 == 0
                val inner = r * (if (major) 0.80f else 0.88f)
                val active = fraction != null && f <= fraction
                drawLine(
                    color = if (active) AccentBlue else Color(0x3DFFFFFF),
                    start = Offset((cx + cos(rad) * inner).toFloat(), (cy + sin(rad) * inner).toFloat()),
                    end = Offset((cx + cos(rad) * r).toFloat(), (cy + sin(rad) * r).toFloat()),
                    strokeWidth = if (major) 1.8.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            if (fraction != null) {
                val rad = Math.toRadians(startAngle + sweep * fraction)
                val needleTip = Offset((cx + cos(rad) * r * 0.74f).toFloat(), (cy + sin(rad) * r * 0.74f).toFloat())
                drawLine(Color.White, start = Offset(cx, cy), end = needleTip, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            }
            drawCircle(AccentBlue, radius = 3.dp.toPx(), center = Offset(cx, cy))
        }
        Column(
            modifier = Modifier.align(Alignment.Center).padding(top = if (compact) 12.dp else 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = pressureHpa?.let { String.format(java.util.Locale.US, "%,d", it.roundToInt()) } ?: "--",
                fontSize = if (compact) 18.sp else 30.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
            Text("百帕", fontSize = if (compact) 10.sp else 12.sp, color = RefSecondary)
        }
        if (compact) {
            Text("低", fontSize = 10.sp, color = RefSecondary, modifier = Modifier.align(Alignment.BottomStart))
            Text("高", fontSize = 10.sp, color = RefSecondary, modifier = Modifier.align(Alignment.BottomEnd))
        } else {
            Text("低", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = RefSecondary, modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp))
            Text("高", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = RefSecondary, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 14.dp))
        }
    }
}
