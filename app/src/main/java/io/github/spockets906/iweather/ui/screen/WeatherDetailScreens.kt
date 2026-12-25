package io.github.spockets906.iweather.ui.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.drawText
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import io.github.spockets906.iweather.BuildConfig
import io.github.spockets906.iweather.core.model.DailyForecast
import io.github.spockets906.iweather.core.model.HourlyForecast
import io.github.spockets906.iweather.core.model.TemperatureUnit
import io.github.spockets906.iweather.core.model.WeatherReport
import io.github.spockets906.iweather.core.weather.ChinaAqiCalculator
import io.github.spockets906.iweather.core.weather.WeatherMath
import io.github.spockets906.iweather.ui.component.WeatherConditionIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

enum class MetricDetailType(val title: String) {
    CONDITIONS("天气状况"),
    UV("紫外线指数"),
    WIND("风"),
    PRECIP("降水"),
    HUMIDITY("湿度"),
    VISIBILITY("能见度"),
    PRESSURE("气压");

    val icon
        @Composable get() = when (this) {
            CONDITIONS -> Icons.Filled.Thermostat
            UV -> Icons.Filled.WbSunny
            WIND -> Icons.Filled.Air
            PRECIP -> Icons.Filled.WaterDrop
            HUMIDITY -> Icons.Filled.WaterDrop
            VISIBILITY -> Icons.Filled.Visibility
            PRESSURE -> Icons.Filled.Speed
        }
}

sealed interface DetailRoute {
    data class Metric(val type: MetricDetailType, val dayIndex: Int = 0, val feels: Boolean = false) : DetailRoute
    data object Moon : DetailRoute
    data object Sun : DetailRoute
    data object Aqi : DetailRoute
    data object Average : DetailRoute
}

@Composable
fun WeatherDetailHost(
    route: DetailRoute,
    report: WeatherReport,
    unit: TemperatureUnit,
    onBack: () -> Unit,
    onToggleUnit: () -> Unit,
    onNavigate: (DetailRoute) -> Unit,
) {
    when (route) {
        is DetailRoute.Metric -> MetricDetailScreen(route, report, unit, onBack, onToggleUnit)
        DetailRoute.Aqi -> AqiDetailScreen(report, onBack, onNavigate)
        DetailRoute.Average -> AverageDetailScreen(report, unit, onBack)
        DetailRoute.Moon -> MoonDetailScreen(report, onBack)
        DetailRoute.Sun -> SunDetailScreen(report, onBack)
    }
}

private fun dayHours(report: WeatherReport, dateStr: String): List<HourlyForecast> {
    val list = report.allHourly.filter { it.time.startsWith(dateStr) }
    return if (list.isNotEmpty()) list else report.hourly
}

private fun weekDayLong(date: LocalDate): String = when (date.dayOfWeek.value) {
    1 -> "星期一"; 2 -> "星期二"; 3 -> "星期三"; 4 -> "星期四"; 5 -> "星期五"; 6 -> "星期六"; else -> "星期日"
}

private fun weekDayShort(date: LocalDate): String = when (date.dayOfWeek.value) {
    1 -> "一"; 2 -> "二"; 3 -> "三"; 4 -> "四"; 5 -> "五"; 6 -> "六"; else -> "日"
}

private fun windDirChar(deg: Double): String = when (((deg % 360 + 360) % 360 / 45).roundToInt() % 8) {
    0 -> "北风"; 1 -> "东北风"; 2 -> "东风"; 3 -> "东南风"; 4 -> "南风"; 5 -> "西南风"; 6 -> "西风"; else -> "西北风"
}

// ---------------- Metric Detail ----------------

@Composable
private fun MetricDetailScreen(
    route: DetailRoute.Metric,
    report: WeatherReport,
    unit: TemperatureUnit,
    onBack: () -> Unit,
    onToggleUnit: () -> Unit,
) {
    var metricType by remember(route) { mutableStateOf(route.type) }
    var dayIndex by remember(route, report) { mutableIntStateOf(route.dayIndex.coerceIn(0, (report.daily.size - 1).coerceAtLeast(0))) }
    var feelsTab by remember(route) { mutableIntStateOf(if (route.feels) 1 else 0) }
    val scrollState = rememberScrollState()

    val day = report.daily.getOrNull(dayIndex)
    val dateStr = day?.date ?: LocalDate.now().toString()
    val localDate = runCatching { LocalDate.parse(dateStr) }.getOrDefault(LocalDate.now())
    val hours = remember(report, dateStr, metricType) { dayHours(report, dateStr) }
    val defaultIdx = 14.coerceAtMost((hours.size - 1).coerceAtLeast(0))
    var selectedHour by remember(route, dayIndex, metricType) { mutableIntStateOf(defaultIdx) }
    val hIdx = selectedHour.coerceIn(0, (hours.size - 1).coerceAtLeast(0))
    val isToday = dayIndex == 0
    val dayName = if (isToday) "今天" else if (dayIndex == 1) "明天" else "周${weekDayShort(localDate)}"

    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val type = metricType

    DetailScaffold(
        title = type.title,
        onBack = onBack,
        scrollState = scrollState,
        titleIcon = {
            if (type == MetricDetailType.CONDITIONS) {
                WeatherConditionIcon(
                    condition = report.current.condition,
                    isDay = report.current.isDay,
                    modifier = Modifier.size(24.dp),
                )
            } else {
                Icon(type.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        },
        stickyHeader = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                report.daily.take(10).forEachIndexed { idx, d ->
                    val ld = runCatching { LocalDate.parse(d.date) }.getOrNull() ?: localDate
                    val sel = idx == dayIndex
                    val circleBg = when {
                        !sel -> Color.Transparent
                        idx == 0 -> Color(0xFF5AC8FA)
                        else -> Color.White
                    }
                    Column(
                        modifier = Modifier
                            .width(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { dayIndex = idx }
                            .padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = weekDayShort(ld),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (idx == 0) Color(0xFF5AC8FA) else Color.White,
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier.size(34.dp).background(circleBg, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${ld.dayOfMonth}",
                                fontSize = 16.sp,
                                fontWeight = if (sel || idx == 0) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    sel -> Color(0xFF0B1524)
                                    idx == 0 -> Color(0xFF5AC8FA)
                                    else -> Color.White
                                },
                            )
                        }
                    }
                }
            }
            Text(
                text = "${localDate.year}年${localDate.monthValue}月${localDate.dayOfMonth}日 ${weekDayLong(localDate)}",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp),
            )
            DetailDivider()
        },
    ) {
        Spacer(Modifier.height(14.dp))

        val metricZone = ZoneId.of(report.timezone)
        val nowZdt = java.time.ZonedDateTime.now(metricZone)
        val todayInZone = nowZdt.toLocalDate()
        val pastBoundary = when {
            localDate.isBefore(todayInZone) -> (hours.size - 1).coerceAtLeast(0).toFloat()
            localDate.isAfter(todayInZone) -> 0f
            else -> (nowZdt.hour + nowZdt.minute / 60f).coerceIn(0f, (hours.size - 1).coerceAtLeast(0).toFloat())
        }

        val idleHourIdx = if (localDate == todayInZone && hours.isNotEmpty()) {
            hours.indices.minByOrNull { i ->
                val hr = hours[i].time.substringAfter('T', hours[i].time).take(2).toIntOrNull() ?: i
                abs(hr - nowZdt.hour)
            } ?: 0
        } else {
            defaultIdx.coerceIn(0, (hours.size - 1).coerceAtLeast(0))
        }

        // Main chart card
        if (type == MetricDetailType.WIND) {
            DetailCard {
                WindForceCanvas(
                    hours = hours,
                    selectedIndex = hIdx.takeIf { hours.isNotEmpty() },
                    onSelect = { selectedHour = it },
                    pastIndexFloat = pastBoundary,
                    currentDotIndex = pastBoundary.takeIf { localDate == todayInZone },
                    windDirDeg = report.current.windDirectionDeg?.toDouble(),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "按住图表左右滑动可查看逐小时数值",
                    fontSize = 12.sp,
                    color = Color(0x73FFFFFF),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else if (type == MetricDetailType.PRECIP) {
            DetailCard {
                PrecipIntensityCanvas(
                    hours = hours,
                    selectedIndex = hIdx.takeIf { hours.isNotEmpty() },
                    onSelect = { selectedHour = it },
                    pastBoundary = if (localDate == todayInZone) pastBoundary else -1f,
                    isToday = isToday,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "按住图表左右滑动可查看逐小时数值",
                    fontSize = 12.sp,
                    color = Color(0x73FFFFFF),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else if (type == MetricDetailType.UV) {
            UvDetailPanel(
                hours = hours,
                selectedIndex = hIdx,
                idleHourIndex = idleHourIdx,
                onSelect = { selectedHour = it },
                pastIndexFloat = pastBoundary,
                currentDotIndex = pastBoundary.takeIf { localDate == todayInZone },
                monthDayText = "${localDate.monthValue}月${localDate.dayOfMonth}日",
                idleHeader = {
                    HeroLeft(MetricDetailType.UV, report, unit, hours, idleHourIdx, day, feelsTab, isToday)
                },
            )
        } else {
        DetailCard {
            val spec = buildChartSpec(type, report, hours, feelsTab)
            CurveCanvas(
                values = spec.values,
                secondaryValues = spec.secondary,
                accent = spec.accent,
                fillEnabled = spec.fillEnabled,
                yTicks = spec.ticks,
                yMin = spec.minV,
                yMax = spec.maxV,
                selectedIndex = hIdx.takeIf { hours.isNotEmpty() },
                onSelect = { selectedHour = it },
                lineWidth = 5.2.dp,
                pastIndexFloat = pastBoundary,
                currentDotIndex = pastBoundary.takeIf { localDate == todayInZone },
                modifier = Modifier.fillMaxWidth().height(186.dp),
                auxHeader = { MetricAuxHeader(type, hours, feelsTab) },
                idleHeaderHeight = 92.dp,
                idleHeaderAlignment = Alignment.BottomStart,
                idleHeader = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HeroLeft(type, report, unit, hours, idleHourIdx, day, feelsTab, isToday)
                    }
                },
            ) { hIndex ->
                val hp = hours[hIndex]
                val hhmm = hp.time.substringAfter('T', "").take(5).ifBlank { hp.label }
                val labelTemp = if (feelsTab == 1) hp.apparentTemperature else hp.temperature
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(hhmm, fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    Spacer(Modifier.height(4.dp))
                    if (type == MetricDetailType.VISIBILITY) {
                        val km = hp.visibilityKm
                        val visTxt = if (km == null) "--" else if (abs(km - km.roundToInt()) < 0.05) "${km.roundToInt()}" else String.format(Locale.US, "%.1f", km)
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(visTxt, fontSize = 38.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            if (km != null) {
                                Spacer(Modifier.width(6.dp))
                                Text("公里", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(bottom = 5.dp))
                            }
                        }
                    } else if (type == MetricDetailType.HUMIDITY) {
                        Text(hp.humidity?.let { "$it%" } ?: "--", fontSize = 38.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    } else if (type == MetricDetailType.PRESSURE) {
                        val pVal = hp.pressureHpa?.takeIf { it > 100 }
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(pVal?.let { String.format(Locale.US, "%,d", it.roundToInt()) } ?: "--", fontSize = 38.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            if (pVal != null) {
                                Spacer(Modifier.width(6.dp))
                                Text("百帕", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(bottom = 5.dp))
                            }
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            WeatherConditionIcon(condition = hp.condition, isDay = hp.isDay, modifier = Modifier.size(40.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(unit.format(labelTemp), fontSize = 38.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "按住图表左右滑动可查看逐小时数值",
                fontSize = 12.sp,
                color = Color(0x73FFFFFF),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        }

        when (type) {
            MetricDetailType.CONDITIONS -> {
                Spacer(Modifier.height(16.dp))
                SegmentSwitch("实际气温", "体感温度", feelsTab, { feelsTab = it })
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (feelsTab == 1) "体感温度结合风速与湿度计算，体现人体实际冷暖感受。" else "实际气温。",
                    fontSize = 12.sp,
                    color = RefSecondary,
                )
                val maxP = hours.mapNotNull { it.precipitationProbability }.maxOrNull()
                Spacer(Modifier.height(16.dp))
                DetailCard {
                    PrecipProbCanvas(
                        hours,
                        hIdx.takeIf { hours.isNotEmpty() },
                        onSelect = { selectedHour = it },
                        pastIndexFloat = pastBoundary,
                        currentDotIndex = pastBoundary.takeIf { localDate == todayInZone },
                        subtitle = "${if (isToday) "今日" else "周${weekDayShort(localDate)}"}概率：${maxP?.let { "$it%" } ?: "--"}",
                    )
                }
                DetailSection(title = "降水总量") {
                    val mmVals = hours.mapNotNull { it.precipitationMm }
                    val sumMm: Double? = if (mmVals.isEmpty()) null else mmVals.sum()
                    DetailRow("降水", sumMm?.let { "${WeatherMath.precipText(it)} 毫米" } ?: "--")
                }
            }
            MetricDetailType.PRECIP -> {
                val maxP = hours.mapNotNull { it.precipitationProbability }.maxOrNull()
                Spacer(Modifier.height(16.dp))
                DetailCard {
                    PrecipProbCanvas(
                        hours,
                        hIdx.takeIf { hours.isNotEmpty() },
                        onSelect = { selectedHour = it },
                        pastIndexFloat = pastBoundary,
                        currentDotIndex = pastBoundary.takeIf { localDate == todayInZone },
                        subtitle = "今日最高概率：${maxP?.let { "$it%" } ?: "--"}",
                    )
                }
            }
            MetricDetailType.UV -> {
                Spacer(Modifier.height(24.dp))
            }
            else -> Unit
        }

        // 每日摘要
        DetailSection(title = "每日摘要") {
            Text(
                text = buildDaySummary(type, hours, if (isToday) "今天" else "周${weekDayShort(localDate)}", unit, day, report),
                fontSize = 15.sp,
                color = Color(0xEBFFFFFF),
                lineHeight = 23.sp,
            )
        }

        // 每日比较 (only today, and only for select metrics)
        val showCompare = isToday && type in listOf(
            MetricDetailType.CONDITIONS, MetricDetailType.UV, MetricDetailType.WIND,
            MetricDetailType.HUMIDITY, MetricDetailType.VISIBILITY,
        )
        if (showCompare) {
            val prevDateStr = localDate.minusDays(1).toString()
            val prevHours = remember(report, prevDateStr, type) { dayHours(report, prevDateStr) }
            val cmp = if (hours.isNotEmpty() && prevHours.isNotEmpty()) buildComparison(type, hours, prevHours, unit) else null
            if (cmp != null) {
                DetailSection(title = "每日比较") {
                    Text(text = cmp.title, fontSize = 15.sp, color = Color(0xEBFFFFFF), lineHeight = 22.sp)
                    Spacer(Modifier.height(16.dp))
                    CompareBar(label = "今天", valueText = cmp.todayLabel, fraction = cmp.todayFrac, tagColor = Color.White, tagTextColor = Color(0xFF111113), valueColor = Color.White)
                    Spacer(Modifier.height(10.dp))
                    CompareBar(label = "昨天", valueText = cmp.prevLabel, fraction = cmp.prevFrac, tagColor = Color(0xFF48484A), tagTextColor = Color.White, valueColor = Color.White)
                }
            }
        }

        // About
        val about = when (type) {
            MetricDetailType.CONDITIONS -> "关于气温与体感温度" to "气温由百叶箱标准高度测量得到；体感温度综合了风力与空气湿度，更能反映外出时的真实着装需求。"
            MetricDetailType.UV -> "关于紫外线指数" to "世界卫生组织（WHO）的紫外线指数（UVI）用于衡量地表太阳紫外线辐射强度。UVI 越高，晒伤风险越大；达到 3 级（中等）或更高时，建议涂抹防晒霜并佩戴太阳镜或遮阳帽。"
            MetricDetailType.WIND -> "关于风速与阵风" to "风速为持续平均风力，阵风为短时间内突然增强的峰值风速。风向角度表示风的来向（例如 0° 为北风、90° 为东风）。"
            MetricDetailType.PRECIP -> "关于降水量与概率" to "降水量以毫米计，表示单位时间内降雨或融雪在水平面上累积的深度；降水概率代表该时段内出现可测量降水的可能性。"
            MetricDetailType.HUMIDITY -> "关于相对湿度与露点" to "相对湿度表示空气中水汽含量占饱和水汽的百分比。露点温度是水汽开始凝结成露的温度，露点越高空气越感闷热潮湿。"
            MetricDetailType.VISIBILITY -> "关于能见度" to "能见度表示肉眼在大气中可以清晰分辨远处目标物的最大距离，受雾、霾、降水与悬浮颗粒影响。10 公里以上通常视为视野良好。"
            MetricDetailType.PRESSURE -> "关于气压" to "气压的显著急剧变化常用于预测天气系统更替。例如，气压持续降低往往预示阴雨或锋面临近，气压回升则通常代表天气趋于晴好。"
        }
        DetailSection(title = about.first) {
            Text(text = about.second, fontSize = 15.sp, color = Color(0xB8FFFFFF), lineHeight = 23.sp)
        }

        // Options
        val showOptions = type in listOf(
            MetricDetailType.CONDITIONS, MetricDetailType.WIND, MetricDetailType.VISIBILITY, MetricDetailType.PRESSURE,
        )
        if (showOptions) {
            DetailSection(title = "选项") {
                when (type) {
                    MetricDetailType.CONDITIONS -> {
                        DetailRow("气温单位", if (unit == TemperatureUnit.FAHRENHEIT) "华氏度 (°F)" else "摄氏度 (°C)", Color(0xB3FFFFFF), onClick = onToggleUnit)
                        DetailDivider()
                        DetailRow("降水单位", "毫米 (mm)")
                    }
                    MetricDetailType.WIND -> DetailRow("单位", "米/秒 · 蒲福风级")
                    MetricDetailType.VISIBILITY -> DetailRow("单位", "公里 (km)")
                    MetricDetailType.PRESSURE -> DetailRow("单位", "百帕 (hPa)")
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun HeroLeft(
    type: MetricDetailType,
    report: WeatherReport,
    unit: TemperatureUnit,
    hours: List<HourlyForecast>,
    hIdx: Int,
    day: DailyForecast?,
    feelsTab: Int,
    isToday: Boolean,
) {
    val cur = report.current
    val h = hours.getOrNull(hIdx)
    val subColor = Color(0xB3FFFFFF)
    when (type) {
        MetricDetailType.CONDITIONS -> {
            if (!isToday && day != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(unit.format(day.maxTemp), fontSize = 46.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text(unit.format(day.minTemp), fontSize = 46.sp, fontWeight = FontWeight.Bold, color = Color(0xB3FFFFFF))
                    Spacer(Modifier.width(10.dp))
                    WeatherConditionIcon(condition = day.condition, isDay = true, modifier = Modifier.size(36.dp))
                }
                Text(
                    text = if (unit == TemperatureUnit.FAHRENHEIT) "华氏度 (°F)" else "摄氏度 (°C)",
                    fontSize = 14.sp,
                    color = subColor,
                    modifier = Modifier.padding(top = 4.dp),
                )
            } else {
                val tC = if (feelsTab == 1) h?.apparentTemperature else h?.temperature
                val actualT = h?.temperature
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(unit.format(tC), fontSize = 48.sp, lineHeight = 50.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(Modifier.width(10.dp))
                    WeatherConditionIcon(
                        condition = h?.condition ?: cur.condition,
                        isDay = h?.isDay ?: cur.isDay,
                        modifier = Modifier.size(38.dp),
                    )
                }
                Spacer(Modifier.height(4.dp))
                if (feelsTab == 1) {
                    Text(text = "实际气温：${unit.format(actualT)}", fontSize = 14.sp, color = subColor)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("最高 ", fontSize = 14.sp, color = subColor)
                        Text(unit.format(day?.maxTemp), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = subColor)
                        Text(" · 最低 ", fontSize = 14.sp, color = subColor)
                        Text(unit.format(day?.minTemp), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = subColor)
                    }
                }
            }
        }
        MetricDetailType.UV -> {
            val uv = h?.uvIndex
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.offset(y = (-17).dp)) {
                Text(uv?.roundToInt()?.toString() ?: "--", fontSize = 46.sp, lineHeight = 50.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.width(14.dp))
                Text(WeatherMath.uvLevelLabel(uv), fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, color = Color(0xE6FFFFFF), modifier = Modifier.padding(bottom = 5.dp))
            }
            Text("世界卫生组织 UVI", fontSize = 14.sp, color = subColor, modifier = Modifier.padding(top = 6.dp))
        }
        MetricDetailType.WIND -> {
            val kmh = h?.windSpeedKmh
            val gust = h?.windGustKmh
            val deg = h?.windDirectionDeg?.toDouble() ?: if (h == null) cur.windDirectionDeg?.toDouble() else null
            val lvl = WeatherMath.beaufort(kmh)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(lvl?.let { "${it}级" } ?: "--", fontSize = 46.sp, lineHeight = 50.sp, fontWeight = FontWeight.Light, color = Color.White)
                Spacer(Modifier.width(12.dp))
                Text(kmh?.let { "${(it / 3.6).roundToInt()}米/秒" } ?: "--", fontSize = 20.sp, color = subColor, modifier = Modifier.padding(bottom = 5.dp))
            }
            Text(
                "阵风 ${gust?.let { "${(it / 3.6).roundToInt()}米/秒" } ?: "--"} · ${if (deg != null) "${windDirChar(deg)} ${deg.roundToInt()}°" else "--"}",
                fontSize = 14.sp, color = subColor, modifier = Modifier.padding(top = 4.dp),
            )
        }
        MetricDetailType.PRECIP -> {
            val mm = h?.precipitationMm
            Row(verticalAlignment = Alignment.Bottom) {
                Text(WeatherMath.precipText(mm), fontSize = 46.sp, lineHeight = 50.sp, fontWeight = FontWeight.Light, color = Color.White)
                if (mm != null) {
                    Spacer(Modifier.width(10.dp))
                    Text("毫米", fontSize = 20.sp, color = subColor, modifier = Modifier.padding(bottom = 5.dp))
                }
            }
            Text("全天降水总量", fontSize = 14.sp, color = subColor, modifier = Modifier.padding(top = 4.dp))
        }
        MetricDetailType.HUMIDITY -> {
            val hum = h?.humidity
            val dew = h?.dewPointC
            Text(hum?.let { "$it%" } ?: "--", fontSize = 46.sp, lineHeight = 50.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text("露点温度：${unit.format(dew)}", fontSize = 14.sp, color = subColor, modifier = Modifier.padding(top = 4.dp))
        }
        MetricDetailType.VISIBILITY -> {
            val km = h?.visibilityKm
            val txt = if (km == null) "--" else if (abs(km - km.roundToInt()) < 0.05) "${km.roundToInt()}" else String.format(Locale.US, "%.1f", km)
            val desc = if (km == null) "--" else if (km >= 10) "视野极佳" else if (km >= 5) "视野一般" else "能见度较低"
            Row(verticalAlignment = Alignment.Bottom) {
                Text(txt, fontSize = 46.sp, lineHeight = 50.sp, fontWeight = FontWeight.Bold, color = Color.White)
                if (km != null) {
                    Spacer(Modifier.width(10.dp))
                    Text("公里", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = subColor, modifier = Modifier.padding(bottom = 5.dp))
                }
            }
            Text(desc, fontSize = 14.sp, color = subColor, modifier = Modifier.padding(top = 4.dp))
        }
        MetricDetailType.PRESSURE -> {
            val pRaw = h?.pressureHpa?.takeIf { it > 100 }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(pRaw?.let { String.format(Locale.US, "%,d", it.roundToInt()) } ?: "--", fontSize = 46.sp, lineHeight = 50.sp, fontWeight = FontWeight.Bold, color = Color.White)
                if (pRaw != null) {
                    Spacer(Modifier.width(10.dp))
                    Text("百帕", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = subColor, modifier = Modifier.padding(bottom = 5.dp))
                }
            }
            Text("海平面气压", fontSize = 14.sp, color = subColor, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun MetricAuxHeader(type: MetricDetailType, hours: List<HourlyForecast>, feelsTab: Int) {
    if (hours.isEmpty()) {
        Spacer(Modifier.height(8.dp))
        return
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(end = 36.dp).height(26.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (type) {
            MetricDetailType.CONDITIONS -> {
                (0 until 12).forEach { k ->
                    val idx = (k * (hours.size - 1) / 11f).roundToInt().coerceIn(0, hours.lastIndex)
                    WeatherConditionIcon(
                        condition = hours[idx].condition,
                        isDay = hours[idx].isDay,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
            MetricDetailType.UV, MetricDetailType.VISIBILITY -> {
                (0 until 12).forEach { k ->
                    val idx = (k * (hours.size - 1) / 11f).roundToInt().coerceIn(0, hours.lastIndex)
                    val v = if (type == MetricDetailType.UV) hours[idx].uvIndex?.roundToInt()?.toString() else hours[idx].visibilityKm?.roundToInt()?.toString()
                    Text(v ?: "--", fontSize = 13.sp, color = Color(0xCCFFFFFF))
                }
            }
            MetricDetailType.HUMIDITY -> {
                listOf(0f, 0.33f, 0.67f, 1f).forEach { f ->
                    val idx = (f * hours.lastIndex).roundToInt()
                    Text(hours[idx].humidity?.let { "$it%" } ?: "--", fontSize = 13.sp, color = Color(0xCCFFFFFF))
                }
            }
            MetricDetailType.PRESSURE -> {
                (0 until 12).forEach { k ->
                    val idx = (k * (hours.size - 1) / 11f).roundToInt().coerceIn(0, hours.lastIndex)
                    val prev = (idx - 1).coerceAtLeast(0)
                    val p0 = hours[prev].pressureHpa?.takeIf { it > 100 }
                    val p1 = hours[idx].pressureHpa?.takeIf { it > 100 }
                    Text(
                        if (p0 != null && p1 != null) {
                            val d = p1 - p0
                            if (d > 0.4) "↑" else if (d < -0.4) "↓" else "→"
                        } else "--",
                        fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xCCFFFFFF),
                    )
                }
            }
            MetricDetailType.WIND -> {
                (0 until 12).forEach { k ->
                    val idx = (k * (hours.size - 1) / 11f).roundToInt().coerceIn(0, hours.lastIndex)
                    val deg = hours[idx].windDirectionDeg?.toDouble()
                    if (deg != null) {
                        WindArrowIcon(deg = deg, modifier = Modifier.size(16.dp))
                    } else {
                        Text("--", fontSize = 11.sp, color = Color(0x80FFFFFF))
                    }
                }
            }
            MetricDetailType.PRECIP -> {
                (0 until 12).forEach { k ->
                    val idx = (k * (hours.size - 1) / 11f).roundToInt().coerceIn(0, hours.lastIndex)
                    val mm = hours[idx].precipitationMm
                    val hDp = if (mm == null || mm <= 0.05) 3.dp else (6f + min(mm * 3.0, 14.0)).toFloat().dp
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(hDp)
                            .background(
                                when {
                                    mm == null -> Color(0x33FFFFFF)
                                    mm > 0.05 -> AccentBlue
                                    else -> Color(0x99FFFFFF)
                                },
                                CircleShape,
                            ),
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun WindArrowIcon(deg: Double, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val len = size.minDimension * 0.44f
        val rad = Math.toRadians(deg)
        val dx = sin(rad).toFloat()
        val dy = (-cos(rad)).toFloat()
        val sx = cx - dx * len
        val sy = cy - dy * len
        val ex = cx + dx * len
        val ey = cy + dy * len
        val w = 1.6.dp.toPx()
        drawLine(Color(0xD9FFFFFF), Offset(sx, sy), Offset(ex, ey), strokeWidth = w, cap = StrokeCap.Round)
        val head = Path().apply {
            moveTo(ex, ey)
            lineTo(ex - dx * len * 0.7f - dy * len * 0.5f, ey - dy * len * 0.7f + dx * len * 0.5f)
            lineTo(ex - dx * len * 0.7f + dy * len * 0.5f, ey - dy * len * 0.7f - dx * len * 0.5f)
            close()
        }
        drawPath(head, Color(0xD9FFFFFF))
    }
}

private class ChartSpec(
    val values: List<Double?>,
    val secondary: List<Double?>?,
    val accent: Color,
    val fillEnabled: Boolean,
    val minV: Double,
    val maxV: Double,
    val ticks: List<Pair<Double, String>>,
)

private fun buildChartSpec(type: MetricDetailType, report: WeatherReport, hours: List<HourlyForecast>, feelsTab: Int): ChartSpec {
    if (hours.isEmpty()) return ChartSpec(emptyList(), null, AccentBlue, true, 0.0, 1.0, listOf(1.0 to "1", 0.0 to "0"))
    return when (type) {
        MetricDetailType.CONDITIONS -> {
            val main = hours.map { if (feelsTab == 1) it.apparentTemperature else it.temperature }
            val sec: List<Double?>? = if (feelsTab == 1) null else hours.map { it.apparentTemperature }
            val all = (if (sec != null) main + sec else main).filterNotNull()
            val rawMin = all.minOrNull() ?: 0.0
            val rawMax = all.maxOrNull() ?: 1.0
            val pad = ((rawMax - rawMin) * 0.15).coerceAtLeast(1.5)
            val minV = rawMin - pad
            val maxV = rawMax + pad
            val ticks = (0..4).map { k -> val v = maxV - (maxV - minV) * k / 4.0; v to "${v.roundToInt()}°" }
            ChartSpec(main, sec, Color(0xFF65D2D6), true, minV, maxV, ticks)
        }
        MetricDetailType.UV -> {
            val v = hours.map { it.uvIndex }
            ChartSpec(v, null, Color(0xFFD6C84A), true, 0.0, 11.0, listOf(11.0 to "极高", 8.25 to "很高", 5.5 to "高", 2.75 to "中等", 0.0 to "0"))
        }
        MetricDetailType.WIND -> {
            val v = hours.map { it.windSpeedKmh?.div(3.6) }
            val s = hours.map { it.windGustKmh?.div(3.6) }
            val sMax = s.filterNotNull().maxOrNull() ?: v.filterNotNull().maxOrNull() ?: 6.0
            val maxV = sMax.coerceAtLeast(6.0) * 1.25
            ChartSpec(v, if (s.any { it != null }) s else null, Color(0xFF3CB4F5), false, 0.0, maxV, (0..4).map { k -> val valK = maxV * (4 - k) / 4.0; valK to "${valK.roundToInt()}" })
        }
        MetricDetailType.PRECIP -> {
            val v = hours.map { it.precipitationMm }
            val maxV = ((v.filterNotNull().maxOrNull() ?: 1.0).coerceAtLeast(2.0) * 1.2)
            ChartSpec(v, null, Color(0xFF42A5F5), true, 0.0, maxV, (0..4).map { k -> val valK = maxV * (4 - k) / 4.0; valK to "${valK.roundToInt()}" })
        }
        MetricDetailType.HUMIDITY -> {
            val v = hours.map { it.humidity?.toDouble() }
            ChartSpec(v, null, Color(0xFF5CC8FF), true, 0.0, 100.0, listOf(100.0 to "100%", 75.0 to "75%", 50.0 to "50%", 25.0 to "25%", 0.0 to "0%"))
        }
        MetricDetailType.VISIBILITY -> {
            val v = hours.map { it.visibilityKm }
            val maxV = ((v.filterNotNull().maxOrNull() ?: 10.0).coerceAtLeast(10.0) * 1.15)
            ChartSpec(v, null, Color(0xFFE8E8EC), true, 0.0, maxV, (0..4).map { k -> val valK = maxV * (4 - k) / 4.0; valK to "${valK.roundToInt()}公里" })
        }
        MetricDetailType.PRESSURE -> {
            val v = hours.map { it.pressureHpa?.takeIf { p -> p > 100 } }
            val minP = v.filterNotNull().minOrNull() ?: 1010.0
            val maxP = v.filterNotNull().maxOrNull() ?: 1020.0
            val pad = ((maxP - minP) * 0.25).coerceAtLeast(2.0)
            val lo = minP - pad
            val hi = maxP + pad
            ChartSpec(v, null, Color(0xFFC86BF5), true, lo, hi, (0..4).map { k -> val valK = hi - (hi - lo) * k / 4.0; valK to "${valK.roundToInt()}" })
        }
    }
}

private fun smoothLine(points: List<Offset>): Path {
    val p = Path()
    if (points.isEmpty()) return p
    p.moveTo(points[0].x, points[0].y)
    for (i in 0 until points.size - 1) {
        val x0 = points[i].x
        val y0 = points[i].y
        val x1 = points[i + 1].x
        val y1 = points[i + 1].y
        val mx = (x0 + x1) / 2f
        p.cubicTo(mx, y0, mx, y1, x1, y1)
    }
    return p
}

@Composable
private fun CurveCanvas(
    values: List<Double?>,
    secondaryValues: List<Double?>?,
    accent: Color,
    fillEnabled: Boolean,
    yTicks: List<Pair<Double, String>>,
    yMin: Double,
    yMax: Double,
    selectedIndex: Int?,
    onSelect: ((Int) -> Unit)?,
    maxMinLabels: Boolean = false,
    drawCursorLine: Boolean = true,
    lineWidth: androidx.compose.ui.unit.Dp = 2.6.dp,
    pastIndexFloat: Float = 0f,
    currentDotIndex: Float? = null,
    hidePastLine: Boolean = false,
    modifier: Modifier = Modifier,
    auxHeader: (@Composable () -> Unit)? = null,
    idleHeader: (@Composable () -> Unit)? = null,
    idleHeaderHeight: androidx.compose.ui.unit.Dp = 58.dp,
    idleHeaderAlignment: Alignment = Alignment.BottomCenter,
    cursorLabel: (@Composable (Int) -> Unit)? = null,
) {
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = LocalTextStyle.current.copy(color = Color(0x99FFFFFF), fontSize = 10.sp)
    val annStyle = LocalTextStyle.current.copy(color = Color(0x8CFFFFFF), fontSize = 12.sp, fontWeight = FontWeight.Medium)
    val maxLabelWidth = remember(yTicks, textMeasurer) {
        yTicks.maxOfOrNull { textMeasurer.measure(it.second, labelStyle).size.width } ?: 28
    }
    val density = LocalDensity.current
    val endPadPx = with(density) { maxLabelWidth + 6.dp.toPx() }
    val startPadPx = with(density) { 4.dp.toPx() }

    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentSize by rememberUpdatedState(values.size)
    val minSelectableIndex = if (hidePastLine) {
        kotlin.math.ceil(pastIndexFloat.coerceIn(0f, (values.size - 1).coerceAtLeast(0).toFloat())).toInt()
            .coerceIn(0, (values.size - 1).coerceAtLeast(0))
    } else 0
    val effectiveSelectedIndex = selectedIndex?.let { if (hidePastLine) it.coerceAtLeast(minSelectableIndex) else it }
    var isPressed by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    val isTouching = isPressed || isDragging

    fun indexAtX(x: Float, width: Float): Int {
        if (currentSize < 2) return minSelectableIndex.coerceAtMost(0)
        val left = startPadPx
        val right = width - endPadPx
        return (((x - left) / (right - left).coerceAtLeast(1f)) * (currentSize - 1))
            .roundToInt()
            .coerceIn(minSelectableIndex.coerceAtMost(currentSize - 1), currentSize - 1)
    }

    val gestureModifier = if (onSelect != null) {
        Modifier
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        try {
                            tryAwaitRelease()
                        } finally {
                            isPressed = false
                        }
                    },
                    onTap = { pos -> currentOnSelect?.invoke(indexAtX(pos.x, size.width.toFloat())) },
                )
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { isDragging = true },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                ) { change, _ ->
                    change.consume()
                    currentOnSelect?.invoke(indexAtX(change.position.x, size.width.toFloat()))
                }
            }
    } else Modifier

    Column(modifier = Modifier.fillMaxWidth()) {
        if (cursorLabel != null || idleHeader != null) {
            val areaHeight = idleHeaderHeight
            BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(areaHeight)) {
                val sel = effectiveSelectedIndex?.takeIf { it in values.indices }
                if (sel != null && values.size >= 2 && isTouching && cursorLabel != null) {
                    val endPadDp = with(density) { endPadPx.toDp() }
                    val startPadDp = with(density) { startPadPx.toDp() }
                    val innerW = (maxWidth - startPadDp - endPadDp).coerceAtLeast(10.dp)
                    val cursorXDp = startPadDp + innerW * (sel / (values.size - 1).toFloat())
                    val labelBoxWidth = 120.dp
                    val offsetXDp = (cursorXDp - labelBoxWidth / 2f).coerceIn(0.dp, (maxWidth - labelBoxWidth).coerceAtLeast(0.dp))
                    Box(
                        modifier = Modifier
                            .offset(x = offsetXDp, y = 0.dp)
                            .width(labelBoxWidth)
                            .height(areaHeight)
                            .padding(bottom = 6.dp),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        cursorLabel(sel)
                    }
                } else if (idleHeader != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(areaHeight)
                            .padding(start = if (idleHeaderAlignment == Alignment.BottomStart) 4.dp else 0.dp, bottom = if (idleHeaderHeight > 50.dp) 10.dp else 6.dp),
                        contentAlignment = idleHeaderAlignment,
                    ) {
                        idleHeader()
                    }
                }
            }
        }
        auxHeader?.invoke()

        Canvas(modifier = modifier.then(gestureModifier)) {
            val w = size.width
            val h = size.height
            val plotLeft = startPadPx
            val plotRight = (w - endPadPx).coerceAtLeast(plotLeft + 10f)
            val plotTop = 10.dp.toPx()
            val plotBottom = h - 22.dp.toPx()
            val span = (yMax - yMin).takeIf { it > 0.0001 } ?: 1.0
            val n = values.size
            val xAt: (Int) -> Float = { i -> plotLeft + (plotRight - plotLeft) * i / (n - 1).coerceAtLeast(1) }
            val yAt: (Double) -> Float = { v -> (plotBottom - (plotBottom - plotTop) * ((v - yMin) / span)).toFloat() }

            yTicks.forEach { (v, lbl) ->
                val y = yAt(v)
                drawLine(Color(0x16FFFFFF), Offset(plotLeft, y), Offset(plotRight, y), strokeWidth = 0.6.dp.toPx())
                val lr = textMeasurer.measure(lbl, labelStyle)
                drawText(
                    textLayoutResult = lr,
                    topLeft = Offset(plotRight + 5.dp.toPx(), (y - lr.size.height / 2f).coerceIn(0f, h - lr.size.height)),
                )
            }
            if (n >= 2) {
                val xLabelSpecs = if (n >= 19) listOf(0 to "0时", 6 to "6时", 12 to "12时", 18 to "18时") else listOf(0 to "0时", (n / 3) to "6时", (2 * n / 3) to "12时", (n - 1) to "18时")
                xLabelSpecs.forEach { (idx, label) ->
                    val x = xAt(idx.coerceIn(0, n - 1))
                    drawLine(
                        Color(0x22FFFFFF),
                        Offset(x, plotTop),
                        Offset(x, plotBottom),
                        strokeWidth = 0.7.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
                    )
                    val lr = textMeasurer.measure(label, labelStyle)
                    drawText(textLayoutResult = lr, topLeft = Offset((x - lr.size.width / 2f).coerceIn(0f, plotRight - lr.size.width), plotBottom + 6.dp.toPx()))
                }
            }

            val boundary = pastIndexFloat.coerceIn(0f, (n - 1).coerceAtLeast(0).toFloat())
            val splitX = plotLeft + (plotRight - plotLeft) * (boundary / (n - 1).coerceAtLeast(1))

            fun runsOf(vals: List<Double?>): List<List<Offset>> {
                val out = ArrayList<List<Offset>>()
                var cur = ArrayList<Offset>()
                for (i in vals.indices) {
                    val v = vals[i]
                    if (v != null && !v.isNaN()) {
                        cur.add(Offset(xAt(i), yAt(v)))
                    } else if (cur.isNotEmpty()) {
                        out.add(cur)
                        cur = ArrayList()
                    }
                }
                if (cur.isNotEmpty()) out.add(cur)
                return out
            }

            fun pointAtFraction(f: Float): Offset? {
                if (n == 0) return null
                val fc = f.coerceIn(0f, (n - 1).toFloat())
                val lo = fc.toInt().coerceIn(0, n - 1)
                val hi = (lo + 1).coerceAtMost(n - 1)
                val v0 = values[lo]
                val v1 = values[hi]
                return when {
                    v0 != null && v1 != null -> {
                        val y0 = yAt(v0)
                        val y1 = yAt(v1)
                        Offset(xAt(lo), y0 + (y1 - y0) * (fc - lo))
                    }
                    v0 != null -> Offset(xAt(lo), yAt(v0))
                    v1 != null -> Offset(xAt(hi), yAt(v1))
                    else -> null
                }
            }

            val mainRuns = runsOf(values)
            if (fillEnabled && mainRuns.any { it.size >= 2 }) {
                val futureBrush = Brush.verticalGradient(
                    listOf(accent.copy(alpha = 0.44f), Color(0xFF1B7CE6).copy(alpha = 0.50f)),
                    startY = plotTop,
                    endY = plotBottom,
                )
                val pastBrush = Brush.verticalGradient(
                    listOf(accent.copy(alpha = 0.17f), Color(0xFF3A78B8).copy(alpha = 0.24f)),
                    startY = plotTop,
                    endY = plotBottom,
                )
                if (hidePastLine && boundary > 0.001f) {
                    clipRect(left = 0f, top = plotTop, right = splitX, bottom = plotBottom) {
                        drawRect(
                            color = Color(0x2E000000),
                            topLeft = Offset(0f, plotTop),
                            size = Size(splitX, plotBottom - plotTop),
                        )
                        val plotH = plotBottom - plotTop
                        val step = 9.dp.toPx()
                        var x0 = -plotH
                        while (x0 < splitX) {
                            drawLine(
                                color = Color(0x29FFFFFF),
                                start = Offset(x0, plotBottom),
                                end = Offset(x0 + plotH, plotTop),
                                strokeWidth = 2.dp.toPx(),
                            )
                            x0 += step
                        }
                    }
                }
                mainRuns.filter { it.size >= 2 }.forEach { run ->
                    val line = smoothLine(run)
                    val fill = Path().apply {
                        addPath(line)
                        lineTo(run.last().x, plotBottom)
                        lineTo(run.first().x, plotBottom)
                        close()
                    }
                    if (!hidePastLine && boundary > 0.001f) {
                        clipRect(left = 0f, top = plotTop, right = splitX, bottom = plotBottom) { drawPath(fill, pastBrush) }
                    }
                    if (boundary < (n - 1).toFloat() - 0.001f) {
                        clipRect(left = splitX, top = 0f, right = w, bottom = h) { drawPath(fill, futureBrush) }
                    }
                }
                if (hidePastLine && boundary > 0.001f && boundary < (n - 1).toFloat() - 0.001f) {
                    drawLine(
                        color = Color(0x33FFFFFF),
                        start = Offset(splitX, plotTop),
                        end = Offset(splitX, plotBottom),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
            }

            if (secondaryValues != null && secondaryValues.size == values.size) {
                runsOf(secondaryValues).filter { it.size >= 2 }.forEach { run ->
                    drawPath(
                        smoothLine(run),
                        Color(0x73FFFFFF),
                        style = Stroke(
                            width = 1.4.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx())),
                        ),
                    )
                }
            }

            val strokeW = lineWidth.toPx()
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 10.5.dp.toPx()))
            mainRuns.filter { it.size >= 2 }.forEach { run ->
                val path = smoothLine(run)
                if (boundary > 0.001f && !hidePastLine) {
                    clipRect(left = 0f, top = 0f, right = splitX, bottom = h) {
                        drawPath(path, accent.copy(alpha = 0.35f), style = Stroke(width = strokeW, cap = StrokeCap.Round, pathEffect = dashEffect))
                    }
                }
                if (boundary < (n - 1).toFloat() - 0.001f || !hidePastLine) {
                    clipRect(left = if (boundary > 0.001f) splitX else 0f, top = 0f, right = w, bottom = h) {
                        drawPath(path, accent, style = Stroke(width = strokeW, cap = StrokeCap.Round))
                    }
                }
            }

            val ringBackdrop = Color(0xD9576B7E)
            val nonNullVals = values.mapIndexedNotNull { i, v -> if (v != null) i to v else null }
            if (maxMinLabels && nonNullVals.isNotEmpty()) {
                val maxIdx = nonNullVals.maxBy { it.second }.first
                val minIdx = nonNullVals.minBy { it.second }.first
                val hi = textMeasurer.measure("最高", annStyle)
                val lo = textMeasurer.measure("最低", annStyle)
                listOf(maxIdx to hi, minIdx to lo).forEach { (idx, layout) ->
                    val v = values[idx] ?: return@forEach
                    val px = xAt(idx)
                    val py = yAt(v)
                    val tx = (px - layout.size.width / 2f).coerceIn(0f, plotRight - layout.size.width)
                    val ty = (py - 7.dp.toPx() - layout.size.height - 3.dp.toPx()).coerceAtLeast(0f)
                    drawText(layout, topLeft = Offset(tx, ty))
                    drawCircle(ringBackdrop, radius = 7.dp.toPx(), center = Offset(px, py))
                    drawCircle(accent, radius = 2.4.dp.toPx(), center = Offset(px, py))
                }
            }

            if (drawCursorLine && currentDotIndex != null) {
                val cp = pointAtFraction(currentDotIndex)
                if (cp != null) {
                    drawCircle(ringBackdrop, radius = 4.6.dp.toPx(), center = cp)
                    drawCircle(Color.White, radius = 2.3.dp.toPx(), center = cp)
                }
            }

            if (effectiveSelectedIndex != null && effectiveSelectedIndex in values.indices) {
                val sx = xAt(effectiveSelectedIndex)
                val sv = values[effectiveSelectedIndex]
                if (drawCursorLine) {
                    if (isTouching) {
                        drawLine(Color(0xF2FFFFFF), Offset(sx, 0f), Offset(sx, plotBottom), strokeWidth = 1.dp.toPx())
                        if (sv != null) {
                            drawCircle(ringBackdrop, radius = 10.dp.toPx(), center = Offset(sx, yAt(sv)))
                            drawCircle(Color.White, radius = 8.dp.toPx(), center = Offset(sx, yAt(sv)))
                        }
                    }
                } else if (sv != null) {
                    val sy = yAt(sv)
                    drawCircle(Color(0xFF1C1C1E), radius = 5.6.dp.toPx(), center = Offset(sx, sy))
                    drawCircle(Color.White, radius = 4.dp.toPx(), center = Offset(sx, sy))
                }
            }
        }
    }
}

private val UvDetailCurveStops = arrayOf(
    0f to Color(0xFFDA34F1),
    (1f - 8.1f / 11f) to Color(0xFFFF3B5E),
    (1f - 5.2f / 11f) to Color(0xFFFF992C),
    (1f - 2.8f / 11f) to Color(0xFFFFD303),
    (1f - 1.0f / 11f) to Color(0xFF90D44B),
    1f to Color(0xFF46D257),
)

private val UvDetailFillStops = arrayOf(
    0f to Color(0x73DA34F1),
    (1f - 8.1f / 11f) to Color(0x73FF3B5E),
    (1f - 5.2f / 11f) to Color(0x73FF992C),
    (1f - 2.8f / 11f) to Color(0x73FFD303),
    (1f - 1.0f / 11f) to Color(0x7390D44B),
    1f to Color(0x7346D257),
)

private val UvDetailPastFillStops = arrayOf(
    0f to Color(0x30DA34F1),
    (1f - 8.1f / 11f) to Color(0x30FF3B5E),
    (1f - 5.2f / 11f) to Color(0x30FF992C),
    (1f - 2.8f / 11f) to Color(0x30FFD303),
    (1f - 1.0f / 11f) to Color(0x3090D44B),
    1f to Color(0x3046D257),
)

@Composable
private fun UvDetailPanel(
    hours: List<HourlyForecast>,
    selectedIndex: Int,
    idleHourIndex: Int,
    onSelect: (Int) -> Unit,
    pastIndexFloat: Float,
    currentDotIndex: Float?,
    monthDayText: String,
    idleHeader: @Composable () -> Unit,
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val wDp = maxWidth.value
        val unitDp = wDp / 636f
        val plotLeftDp = (18f * unitDp).dp
        val plotWDp = (550f * unitDp).dp
        val plotRightPadDp = (68f * unitDp).dp
        val n = hours.size
        if (n == 0) return@BoxWithConstraints

        val hSel = selectedIndex.coerceIn(0, n - 1)
        fun uvAtHour(h: Int): Double? = hours.getOrNull(h)?.uvIndex
        val uvSel = uvAtHour(hSel)
        val hhmm = hours.getOrNull(hSel)?.time?.let { t -> t.substringAfter('T', t).take(5) }?.takeIf { it.length == 5 && it[2] == ':' }
            ?: String.format(Locale.US, "%02d:00", hSel.coerceIn(0, 23))

        val baseChartStyle = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false))
        val numStyle = baseChartStyle.copy(
            color = Color(0xF5FFFFFF),
            fontSize = (21f * unitDp).sp,
            fontWeight = FontWeight.Medium,
        )
        val axisStyle = baseChartStyle.copy(
            color = Color(0xB8FFFFFF),
            fontSize = (21f * unitDp).sp,
            fontWeight = FontWeight.Medium,
        )
        val leftStyle = baseChartStyle.copy(
            color = Color(0xC4FFFFFF),
            fontSize = (20f * unitDp).sp,
            fontWeight = FontWeight.Medium,
        )
        val hourLblStyle = baseChartStyle.copy(
            color = Color(0xC8FFFFFF),
            fontSize = (21f * unitDp).sp,
            fontWeight = FontWeight.Medium,
        )
        val textStyleBase = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false))

        val currentOnSelect by rememberUpdatedState(onSelect)
        val currentSize by rememberUpdatedState(n)
        val startPadPx = with(density) { plotLeftDp.toPx() }
        val plotWPxCached = with(density) { plotWDp.toPx() }
        var isPressed by remember { mutableStateOf(false) }
        var isDragging by remember { mutableStateOf(false) }
        val isTouching = isPressed || isDragging

        fun indexAtX(x: Float): Int {
            val raw = ((x - startPadPx) / plotWPxCached.coerceAtLeast(1f) * 24f).roundToInt()
            return raw.coerceIn(0, currentSize - 1)
        }

        val gestureModifier = Modifier
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        try {
                            tryAwaitRelease()
                        } finally {
                            isPressed = false
                        }
                    },
                    onTap = { pos -> currentOnSelect(indexAtX(pos.x)) },
                )
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { pos ->
                        isDragging = true
                        currentOnSelect(indexAtX(pos.x))
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                ) { change, _ ->
                    change.consume()
                    currentOnSelect(indexAtX(change.position.x))
                }
            }

        Column(modifier = Modifier.fillMaxWidth()) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(96.dp)) {
                if (isTouching) {
                    val cursorXDp = plotLeftDp + plotWDp * (hSel / 24f)
                    val labelBoxWidth = 132.dp
                    val offsetXDp = (cursorXDp - labelBoxWidth / 2f).coerceIn(0.dp, (maxWidth - labelBoxWidth).coerceAtLeast(0.dp))
                    Box(
                        modifier = Modifier.offset(x = offsetXDp, y = 0.dp).width(labelBoxWidth).height(96.dp),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = hhmm,
                                fontSize = 16.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                style = textStyleBase,
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = uvSel?.roundToInt()?.toString() ?: "--",
                                    fontSize = 30.sp,
                                    lineHeight = 34.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    style = textStyleBase,
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = uvDetailLevelLabel(uvSel),
                                    fontSize = 20.sp,
                                    lineHeight = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    modifier = Modifier.padding(bottom = 3.dp),
                                    style = textStyleBase,
                                )
                            }
                        }
                    }
                } else {
                    Box(modifier = Modifier.fillMaxWidth().height(96.dp).padding(start = 4.dp, bottom = 6.dp), contentAlignment = Alignment.BottomStart) {
                        idleHeader()
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(start = plotLeftDp, end = plotRightPadDp).height(26.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (k in 0 until 12) {
                    val h = 2 * k + 1
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(uvAtHour(h)?.roundToInt()?.toString() ?: "--", fontSize = 13.sp, color = Color(0xCCFFFFFF))
                    }
                }
            }

            Canvas(modifier = Modifier.fillMaxWidth().height((430f * unitDp).dp).then(gestureModifier)) {
                val s = size.width / 636f
                val yTop = 44f * s
                val baselineY = size.height - 38f * s
                val unitPx = (baselineY - yTop) / 11f
                fun xH(h: Float): Float = (18f + h * (550f / 24f)) * s
                fun yUv(v: Double): Float = (baselineY - v * unitPx).toFloat()

                val uvRuns = ArrayList<List<Offset>>()
                var curRun = ArrayList<Offset>()
                for (i in 0 until n) {
                    val v = uvAtHour(i)
                    if (v != null) curRun.add(Offset(xH(i.toFloat()), yUv(v)))
                    else if (curRun.isNotEmpty()) { uvRuns.add(curRun); curRun = ArrayList() }
                }
                if (curRun.isNotEmpty()) uvRuns.add(curRun)
                val boundary = pastIndexFloat.coerceIn(0f, 24f)
                val splitX = xH(boundary)
                uvRuns.filter { it.size >= 2 }.forEach { pts ->
                    val fillPath = Path().apply {
                        addPath(smoothLine(pts))
                        lineTo(pts.last().x, baselineY)
                        lineTo(pts.first().x, baselineY)
                        close()
                    }
                    if (boundary <= 0.001f) {
                        drawPath(path = fillPath, brush = Brush.verticalGradient(colorStops = UvDetailFillStops, startY = yUv(11.0), endY = baselineY))
                    } else {
                        clipRect(left = 0f, top = 0f, right = splitX, bottom = size.height) {
                            drawPath(path = fillPath, brush = Brush.verticalGradient(colorStops = UvDetailPastFillStops, startY = yUv(11.0), endY = baselineY))
                        }
                        if (boundary < 23.999f) {
                            clipRect(left = splitX, top = 0f, right = size.width, bottom = size.height) {
                                drawPath(path = fillPath, brush = Brush.verticalGradient(colorStops = UvDetailFillStops, startY = yUv(11.0), endY = baselineY))
                            }
                        }
                    }
                }

                for (v in 0..11) {
                    val y = yUv(v.toDouble())
                    val lr = textMeasurer.measure("$v", axisStyle)
                    drawText(lr, topLeft = Offset(583f * s, y - lr.size.height / 2f))
                }
                val leftLabels = listOf(10.5 to "极高", 7.5 to "非常高", 5.5 to "高", 2.5 to "中等", 0.5 to "低")
                leftLabels.forEach { (v, lbl) ->
                    val lr = textMeasurer.measure(lbl, leftStyle)
                    drawText(lr, topLeft = Offset(32f * s, yUv(v) - lr.size.height / 2f))
                }
                listOf(0 to "0时", 6 to "6时", 12 to "12时", 18 to "18时").forEach { (h, lbl) ->
                    val lr = textMeasurer.measure(lbl, hourLblStyle)
                    drawText(lr, topLeft = Offset(xH(h.toFloat()) + 9f * s, baselineY + 14f * s))
                }

                val curveBrush = Brush.verticalGradient(colorStops = UvDetailCurveStops, startY = yUv(11.0), endY = baselineY)
                val curvePastBrush = Brush.verticalGradient(
                    colorStops = UvDetailCurveStops.map { (p, c) -> p to c.copy(alpha = 0.45f) }.toTypedArray(),
                    startY = yUv(11.0),
                    endY = baselineY,
                )
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 8.dp.toPx()))
                uvRuns.filter { it.size >= 2 }.forEach { pts ->
                    val linePath = smoothLine(pts)
                    clipRect(left = 0f, top = 0f, right = splitX, bottom = size.height) {
                        drawPath(
                            path = linePath,
                            brush = curvePastBrush,
                            style = Stroke(width = 10f * s, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dashEffect),
                        )
                    }
                    if (boundary < 23.999f) {
                        clipRect(left = splitX, top = 0f, right = size.width, bottom = size.height) {
                            drawPath(
                                path = linePath,
                                brush = curveBrush,
                                style = Stroke(width = 10f * s, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                        }
                    }
                }

                if (currentDotIndex != null) {
                    val cf = currentDotIndex.coerceIn(0f, 24f)
                    val lo = cf.toInt().coerceIn(0, 23)
                    val hi = (lo + 1).coerceAtMost(24)
                    val u0 = uvAtHour(lo)
                    val u1 = uvAtHour(hi)
                    if (u0 != null && u1 != null) {
                        val uvNow = u0 + (u1 - u0) * (cf - lo)
                        val nowPt = Offset(xH(cf), yUv(uvNow))
                        drawCircle(color = Color(0xFF1C2B1E), radius = 8.5f * s, center = nowPt)
                        drawCircle(color = Color.White, radius = 5.5f * s, center = nowPt)
                    }
                }

                if (isTouching) {
                    val cx = xH(hSel.toFloat())
                    val cy = uvSel?.let { yUv(it) }
                    drawLine(
                        color = Color(0xF2FFFFFF),
                        start = Offset(cx, 0f),
                        end = Offset(cx, cy ?: baselineY),
                        strokeWidth = 2f * s,
                    )
                    if (cy != null) {
                        drawCircle(color = Color(0x3DFFFFFF), radius = 18f * s, center = Offset(cx, cy))
                        drawCircle(color = Color.White, radius = 14.5f * s, center = Offset(cx, cy))
                    }
                }
            }

            val uvVals = hours.mapNotNull { it.uvIndex }
            val maxUv = uvVals.maxOrNull()
            val highUvIndices = hours.indices.filter { (hours[it].uvIndex ?: -1.0) >= 3.0 }
            val summary = when {
                maxUv == null -> "--"
                maxUv < 3.0 -> "全天较低。"
                highUvIndices.isNotEmpty() -> {
                    val sH = highUvIndices.first().coerceIn(0, 23)
                    val eH = (highUvIndices.last() + 1).coerceIn(1, 24)
                    "${sH}:00 至 ${eH}:00 注意防晒。"
                }
                else -> "紫外线较强，注意防晒。"
            }
            Column(modifier = Modifier.fillMaxWidth().padding(start = plotLeftDp, top = (16f * unitDp).dp)) {
                val captionHour = if (isTouching) hSel else idleHourIndex.coerceIn(0, n - 1)
                val captionHhmm = if (isTouching) hhmm else {
                    hours.getOrNull(captionHour)?.time?.let { t -> t.substringAfter('T', t).take(5) }?.takeIf { it.length == 5 && it[2] == ':' }
                        ?: String.format(Locale.US, "%02d:00", captionHour.coerceIn(0, 23))
                }
                Text(
                    text = "$monthDayText, $captionHhmm",
                    fontSize = (26f * unitDp).sp,
                    lineHeight = (30f * unitDp).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xF2FFFFFF),
                    style = textStyleBase,
                )
                Spacer(Modifier.height((10f * unitDp).dp))
                Text(
                    text = summary,
                    fontSize = (28f * unitDp).sp,
                    lineHeight = (33f * unitDp).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    style = textStyleBase,
                )
            }
        }
    }
}

private fun uvDetailLevelLabel(uv: Double?): String = if (uv == null) "--" else when {
    uv < 3 -> "低"
    uv < 6 -> "中等"
    uv < 8 -> "高"
    uv < 11 -> "非常高"
    else -> "极高"
}

private fun precipBarHeightDp(mm: Double): Float = when {
    mm <= 0.02 -> 0f
    mm < 2.5 -> (27.0 + (mm / 2.5).coerceIn(0.0, 1.0) * 14.0).toFloat()
    mm < 8.0 -> (76.0 + ((mm - 2.5) / 5.5).coerceIn(0.0, 1.0) * 19.0).toFloat()
    else -> (130.0 + ((mm - 8.0) / 10.0).coerceIn(0.0, 1.0) * 16.0).toFloat()
}

@Composable
private fun PrecipIntensityCanvas(
    hours: List<HourlyForecast>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    pastBoundary: Float,
    isToday: Boolean,
) {
    if (hours.isEmpty()) return
    val textMeasurer = rememberTextMeasurer()
    val axisStyle = LocalTextStyle.current.copy(color = Color(0xB3FFFFFF), fontSize = 12.sp, fontWeight = FontWeight.Medium)
    val xStyle = LocalTextStyle.current.copy(color = Color(0x99FFFFFF), fontSize = 12.sp, fontWeight = FontWeight.Medium)

    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentHours by rememberUpdatedState(hours)
    val density = LocalDensity.current
    var isPressed by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    val isTouching = isPressed || isDragging

    fun hourOf(i: Int): Int = currentHours.getOrNull(i)?.time?.substringAfter('T', "")?.take(2)?.toIntOrNull()?.coerceIn(0, 23) ?: i

    fun indexAtX(x: Float, width: Float): Int {
        if (currentHours.isEmpty()) return 0
        val lx = with(density) { 20.dp.toPx() }
        val rx = width - with(density) { 14.dp.toPx() }
        val targetH = ((x - lx) / (rx - lx).coerceAtLeast(1f)) * 23f
        return currentHours.indices.minByOrNull { abs(hourOf(it) - targetH) } ?: 0
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        val headerHeight = 96.dp
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(headerHeight)) {
            val sel = selectedIndex?.takeIf { it in hours.indices }
            if (sel != null && isTouching) {
                val hp = hours[sel]
                val mm = hp.precipitationMm
                val hr = hourOf(sel)
                val startTxt = String.format(Locale.US, "%02d:00", hr)
                val endTxt = String.format(Locale.US, "%02d:00", (hr + 1) % 24)
                val level = when {
                    mm == null -> "--"
                    mm <= 0.02 -> "无"
                    mm < 2.5 -> "弱"
                    mm < 8.0 -> "中等"
                    else -> "强"
                }
                val labelBoxWidth = 160.dp
                val cursorXDp = 20.dp + (maxWidth - 34.dp) * (hr / 23f)
                val offsetXDp = (cursorXDp - labelBoxWidth / 2f).coerceIn(0.dp, (maxWidth - labelBoxWidth).coerceAtLeast(0.dp))
                Box(
                    modifier = Modifier
                        .offset(x = offsetXDp, y = 0.dp)
                        .width(labelBoxWidth)
                        .height(headerHeight)
                        .padding(bottom = 4.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$startTxt - $endTxt", fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        Spacer(Modifier.height(2.dp))
                        Text(level, fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text(if (mm == null) "--" else if (mm <= 0.02) "无降雨" else "降雨", fontSize = 12.sp, lineHeight = 16.sp, color = Color(0xCCFFFFFF))
                    }
                }
            } else {
                val curHr = pastBoundary.toInt().coerceIn(0, 23)
                val idleVals = (if (isToday) {
                    hours.filterIndexed { i, _ -> hourOf(i) in (curHr - 5)..curHr }
                } else hours).mapNotNull { it.precipitationMm }
                val idleMm: Double? = if (idleVals.isEmpty()) null else idleVals.sum()
                Box(
                    modifier = Modifier.fillMaxWidth().height(headerHeight).padding(start = 2.dp, bottom = 6.dp),
                    contentAlignment = Alignment.BottomStart,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(WeatherMath.precipText(idleMm), fontSize = 44.sp, lineHeight = 46.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            if (idleMm != null) {
                                Spacer(Modifier.width(6.dp))
                                Text("毫米", fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(bottom = 3.dp))
                            }
                        }
                        Text(
                            text = if (isToday) "过去 6 小时降水总量" else "全天降水总量",
                            fontSize = 14.sp,
                            color = Color(0xCCFFFFFF),
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }

        val gestureModifier = Modifier
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        try {
                            tryAwaitRelease()
                        } finally {
                            isPressed = false
                        }
                    },
                    onTap = { pos -> currentOnSelect(indexAtX(pos.x, size.width.toFloat())) },
                )
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { isDragging = true },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                ) { change, _ ->
                    change.consume()
                    currentOnSelect(indexAtX(change.position.x, size.width.toFloat()))
                }
            }

        Canvas(modifier = Modifier.fillMaxWidth().height(184.dp).then(gestureModifier)) {
            val leftX = 20.dp.toPx()
            val rightX = size.width - 14.dp.toPx()
            fun xOfHour(h: Int) = leftX + (rightX - leftX) * (h / 23f)
            val baselineY = size.height - 24.dp.toPx()
            val barW = 6.dp.toPx()
            val cr = CornerRadius(2.dp.toPx())

            val axisLabels = listOf("强" to 131.75.dp.toPx(), "中等" to 85.5.dp.toPx(), "弱" to 38.25.dp.toPx())
            axisLabels.forEach { (txt, hpx) ->
                val lr = textMeasurer.measure(txt, axisStyle)
                drawText(textLayoutResult = lr, topLeft = Offset(4.dp.toPx(), baselineY - hpx - lr.size.height / 2f))
            }
            listOf(0, 6, 12, 18).forEach { h ->
                val lr = textMeasurer.measure("$h 时", xStyle)
                drawText(
                    textLayoutResult = lr,
                    topLeft = Offset((xOfHour(h) - lr.size.width / 2f).coerceIn(0f, size.width - lr.size.width), baselineY + 8.dp.toPx()),
                )
            }

            val sel = selectedIndex?.takeIf { isTouching && it in hours.indices }
            hours.forEachIndexed { i, hp ->
                val mm = hp.precipitationMm ?: return@forEachIndexed
                val hDp = precipBarHeightDp(mm)
                if (hDp <= 0f) return@forEachIndexed
                val sx = xOfHour(hourOf(i))
                val isPast = pastBoundary >= 0f && hourOf(i) < pastBoundary
                val col = when {
                    i == sel -> Color(0xFF3CD3FE)
                    isPast -> Color(0xFF3CD3FE).copy(alpha = 0.46f)
                    else -> Color(0xFF3CD3FE)
                }
                drawRoundRect(
                    color = col,
                    topLeft = Offset(sx - barW / 2f, baselineY - hDp.dp.toPx()),
                    size = Size(barW, hDp.dp.toPx()),
                    cornerRadius = cr,
                )
            }

            if (sel != null) {
                val sx = xOfHour(hourOf(sel))
                val selMm = hours[sel].precipitationMm
                val lineBottom = if (selMm != null) baselineY - precipBarHeightDp(selMm).dp.toPx() else baselineY
                drawLine(Color.White, Offset(sx, 0f), Offset(sx, lineBottom), strokeWidth = 1.dp.toPx())
            }
        }
    }
}

private fun windSmoothPath2(pts: List<Offset>): Path {
    val p = Path()
    if (pts.isEmpty()) return p
    p.moveTo(pts.first().x, pts.first().y)
    for (i in 0 until pts.size - 1) {
        val a = pts[i]
        val b = pts[i + 1]
        p.quadraticTo(a.x, a.y, (a.x + b.x) / 2f, (a.y + b.y) / 2f)
    }
    if (pts.size > 1) p.lineTo(pts.last().x, pts.last().y)
    return p
}

private fun beaufortFloatFromKmh(kmh: Double): Float {
    val ms = (kmh / 3.6).coerceAtLeast(0.0)
    if (ms < 0.3) return 0f
    return java.lang.Math.pow(ms / 0.836, 2.0 / 3.0).toFloat().coerceIn(0f, 12f)
}

private fun windDirLabel16(deg: Double?): String {
    if (deg == null) return "--"
    val labels = listOf(
        "北", "北东北", "东北", "东东北", "东", "东东南", "东南", "南东南",
        "南", "南西南", "西南", "西西南", "西", "西西北", "西北", "北西北",
    )
    val norm = ((deg % 360.0) + 360.0) % 360.0
    return labels[(norm / 22.5).roundToInt() % 16]
}

@Composable
private fun WindForceCanvas(
    hours: List<HourlyForecast>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    pastIndexFloat: Float,
    currentDotIndex: Float?,
    windDirDeg: Double?,
) {
    if (hours.isEmpty()) return
    val textMeasurer = rememberTextMeasurer()
    val axisStyle = LocalTextStyle.current.copy(color = Color(0xFFB6BFC9), fontSize = 11.sp, fontWeight = FontWeight.Medium)
    val tickPastStyle = LocalTextStyle.current.copy(color = Color(0xFF7B8CA0), fontSize = 12.sp, fontWeight = FontWeight.Medium)
    val tickFutStyle = LocalTextStyle.current.copy(color = Color(0xFFB7C1CB), fontSize = 12.sp, fontWeight = FontWeight.Medium)

    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentHours by rememberUpdatedState(hours)
    val density = LocalDensity.current
    var isPressed by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    val isTouching = isPressed || isDragging

    val dirTxt = windDirLabel16(windDirDeg)

    fun hourOf(i: Int): Int = currentHours.getOrNull(i)?.time?.substringAfter('T', "")?.take(2)?.toIntOrNull()?.coerceIn(0, 23) ?: i

    fun indexAtX(x: Float, width: Float): Int {
        val lx = with(density) { 8.dp.toPx() }
        val rx = width - with(density) { 26.dp.toPx() }
        val targetH = ((x - lx) / (rx - lx).coerceAtLeast(1f)) * 23f
        return currentHours.indices.minByOrNull { abs(hourOf(it) - targetH) } ?: 0
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(74.dp)) {
            val sel = selectedIndex?.takeIf { it in hours.indices }
            if (sel != null && isTouching) {
                val hp = hours[sel]
                val lvl = WeatherMath.beaufort(hp.windSpeedKmh)
                val gustMs = hp.windGustKmh?.div(3.6)?.roundToInt()
                val selDirTxt = windDirLabel16(hp.windDirectionDeg?.toDouble() ?: windDirDeg)
                val hhmm = hp.time.substringAfter('T', "").take(5).ifBlank { String.format(Locale.US, "%02d:00", hourOf(sel)) }
                val leftXDp = 8.dp
                val rightXDp = (maxWidth - 26.dp).coerceAtLeast(leftXDp + 1.dp)
                val cursorXDp = leftXDp + (rightXDp - leftXDp) * (hourOf(sel) / 23f)
                val labelBoxWidth = 150.dp
                val offsetXDp = (cursorXDp - labelBoxWidth / 2f).coerceIn(0.dp, (maxWidth - labelBoxWidth).coerceAtLeast(0.dp))
                Box(
                    modifier = Modifier.offset(x = offsetXDp, y = 0.dp).width(labelBoxWidth).height(74.dp).padding(bottom = 2.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Text(hhmm, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFBBC3CC))
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(lvl?.toString() ?: "--", fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE7EAED))
                            Spacer(Modifier.width(8.dp))
                            Text(selDirTxt, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE7EAED), modifier = Modifier.padding(bottom = 2.dp))
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(gustMs?.let { "阵风：$it 米/秒" } ?: "阵风：-- 米/秒", fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, color = Color(0xFFBCC3CC))
                    }
                }
            } else {
                val idleIdx = if (currentDotIndex != null) {
                    currentHours.indices.minByOrNull { abs(hourOf(it) - currentDotIndex) } ?: 0
                } else {
                    hIdxSafe(selectedIndex, currentHours.lastIndex)
                }
                val idleHp = currentHours.getOrElse(idleIdx.coerceIn(0, currentHours.lastIndex)) { currentHours.first() }
                val idleLvl = WeatherMath.beaufort(idleHp.windSpeedKmh)
                val idleGustMs = idleHp.windGustKmh?.div(3.6)?.roundToInt()
                val idleDirTxt = windDirLabel16(idleHp.windDirectionDeg?.toDouble() ?: windDirDeg)
                Column(
                    modifier = Modifier.fillMaxSize().padding(start = 2.dp, bottom = 2.dp),
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(idleLvl?.toString() ?: "--", fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE7EAED))
                        if (idleLvl != null) {
                            Spacer(Modifier.width(5.dp))
                            Text("级", fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE7EAED))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(idleDirTxt, fontSize = 25.sp, lineHeight = 30.sp, fontWeight = FontWeight.Medium, color = Color(0xFFB4BEC9))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(idleGustMs?.let { "阵风：$it 米/秒" } ?: "阵风：-- 米/秒", fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, color = Color(0xFFBCC3CC))
                }
            }
        }

        val gestureModifier = Modifier
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        try {
                            tryAwaitRelease()
                        } finally {
                            isPressed = false
                        }
                    },
                    onTap = { pos -> currentOnSelect(indexAtX(pos.x, size.width.toFloat())) },
                )
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { isDragging = true },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                ) { change, _ ->
                    change.consume()
                    currentOnSelect(indexAtX(change.position.x, size.width.toFloat()))
                }
            }

        Canvas(modifier = Modifier.fillMaxWidth().height(248.dp).then(gestureModifier)) {
            val leftX = 8.dp.toPx()
            val axisLeft = size.width - 21.dp.toPx()
            val rightX = size.width - 26.dp.toPx()
            val baselineY = size.height - 28.dp.toPx()
            val levelStep = 15.67.dp.toPx()
            fun xOfHourF(hf: Float) = leftX + (rightX - leftX) * (hf / 23f)
            fun yOfLevel(lv: Float) = baselineY - lv * levelStep

            for (lv in 0..12) {
                val lr = textMeasurer.measure("$lv", axisStyle)
                drawText(lr, topLeft = Offset(axisLeft, yOfLevel(lv.toFloat()) - lr.size.height / 2f))
            }
            listOf(0, 6, 12, 18).forEach { h ->
                val isPastTick = pastIndexFloat > 0f && (h + 0.5f) < pastIndexFloat
                val lr = textMeasurer.measure("${h}时", if (isPastTick) tickPastStyle else tickFutStyle)
                drawText(
                    textLayoutResult = lr,
                    topLeft = Offset((xOfHourF(h.toFloat()) - lr.size.width / 2f).coerceIn(0f, axisLeft - lr.size.width), baselineY + 7.dp.toPx()),
                )
            }

            val windItems = hours.mapIndexedNotNull { i, hp -> val b = WeatherMath.beaufort(hp.windSpeedKmh) ?: return@mapIndexedNotNull null; hourOf(i) to b.toFloat() }.sortedBy { it.first }
            val gustItems = hours.mapIndexedNotNull { i, hp -> val g = hp.windGustKmh ?: return@mapIndexedNotNull null; hourOf(i) to beaufortFloatFromKmh(g) }.sortedBy { it.first }
            if (windItems.isEmpty()) return@Canvas

            val windPts = buildList {
                add(Offset(leftX, yOfLevel(windItems.first().second)))
                windItems.forEach { (hr, lv) -> add(Offset(xOfHourF(hr.toFloat()), yOfLevel(lv))) }
                add(Offset(rightX, yOfLevel(windItems.last().second)))
            }
            val gustCurve = if (gustItems.size >= 2) {
                val gustPts = buildList {
                    add(Offset(leftX, yOfLevel(gustItems.first().second)))
                    gustItems.forEach { (hr, lv) -> add(Offset(xOfHourF(hr.toFloat()), yOfLevel(lv))) }
                    add(Offset(rightX, yOfLevel(gustItems.last().second)))
                }
                windSmoothPath2(gustPts)
            } else null

            val windCurve = windSmoothPath2(windPts)
            val fillPath = Path().apply {
                addPath(windCurve)
                lineTo(rightX, baselineY)
                lineTo(leftX, baselineY)
                close()
            }

            val boundaryF = pastIndexFloat.coerceIn(0f, 23f)
            val splitX = xOfHourF(boundaryF)

            val futureBrush = Brush.verticalGradient(
                colors = listOf(Color(0xC000B464), Color(0xAA2E9BB0)),
                startY = yOfLevel(4f),
                endY = baselineY,
            )
            val pastBrush = Brush.verticalGradient(
                colors = listOf(Color(0x3340B8C8), Color(0x243B96A8)),
                startY = yOfLevel(2.5f),
                endY = baselineY,
            )
            clipRect(left = 0f, top = 0f, right = splitX, bottom = size.height) {
                drawPath(fillPath, brush = pastBrush)
            }
            clipRect(left = splitX, top = 0f, right = size.width, bottom = size.height) {
                drawPath(fillPath, brush = futureBrush)
            }

            val gustStroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            clipRect(left = 0f, top = 0f, right = splitX, bottom = size.height) {
                if (gustCurve != null) {
                    drawPath(
                        path = gustCurve,
                        color = Color(0xFF6FA88A).copy(alpha = 0.24f),
                        style = Stroke(
                            width = gustStroke.width,
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx()), 0f),
                        ),
                    )
                }
                drawPath(
                    path = windCurve,
                    color = Color(0xFF3CC6D4).copy(alpha = 0.42f),
                    style = Stroke(
                        width = 5.2.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 5.dp.toPx()), 0f),
                    ),
                )
            }
            clipRect(left = splitX, top = 0f, right = size.width, bottom = size.height) {
                if (gustCurve != null) drawPath(path = gustCurve, color = Color(0xFF8CD63C).copy(alpha = 0.85f), style = gustStroke)
                drawPath(
                    path = windCurve,
                    color = Color(0xFF00B869),
                    style = Stroke(width = 5.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            if (isTouching) {
                val sel = selectedIndex?.takeIf { it in hours.indices }
                if (sel != null) {
                    val sx = xOfHourF(hourOf(sel).toFloat())
                    drawLine(Color.White, Offset(sx, 0f), Offset(sx, baselineY), strokeWidth = 1.2.dp.toPx())
                    val lvl = WeatherMath.beaufort(hours[sel].windSpeedKmh)?.toFloat()
                    if (lvl != null) drawCircle(Color.White, radius = 8.dp.toPx(), center = Offset(sx, yOfLevel(lvl)))
                }
            } else if (currentDotIndex != null) {
                val cx = xOfHourF(currentDotIndex.coerceIn(0f, 23f))
                var cy = yOfLevel(windItems.first().second)
                for (i in 0 until windPts.size - 1) {
                    val a = windPts[i]
                    val b = windPts[i + 1]
                    if (cx in a.x..b.x) {
                        val t = if (b.x == a.x) 0f else (cx - a.x) / (b.x - a.x)
                        cy = a.y + (b.y - a.y) * t
                        break
                    }
                }
                drawCircle(Color.White, radius = 2.4.dp.toPx(), center = Offset(cx, cy))
            }
        }
    }
}

private fun hIdxSafe(idx: Int?, lastIdx: Int): Int = (idx ?: (lastIdx / 2)).coerceIn(0, lastIdx.coerceAtLeast(0))

@Composable
private fun PrecipProbCanvas(
    hours: List<HourlyForecast>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    pastIndexFloat: Float = 0f,
    currentDotIndex: Float? = null,
    subtitle: String = "",
) {
    if (hours.isEmpty()) {
        Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
            Text("暂无降水概率数据", color = RefSecondary, fontSize = 13.sp)
        }
        return
    }
    val probs = hours.map { it.precipitationProbability?.toDouble() }
    val ticks = listOf(100.0 to "100%", 80.0 to "80%", 60.0 to "60%", 40.0 to "40%", 20.0 to "20%", 0.0 to "0%")
    CurveCanvas(
        values = probs,
        secondaryValues = null,
        accent = Color(0xFF42C6F5),
        fillEnabled = true,
        yTicks = ticks,
        yMin = 0.0,
        yMax = 100.0,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        drawCursorLine = true,
        lineWidth = 4.dp,
        pastIndexFloat = pastIndexFloat,
        currentDotIndex = currentDotIndex,
        hidePastLine = currentDotIndex != null,
        modifier = Modifier.fillMaxWidth().height(166.dp),
        idleHeaderHeight = 54.dp,
        idleHeaderAlignment = Alignment.BottomStart,
        idleHeader = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text("降水概率", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color(0xE6FFFFFF))
                if (subtitle.isNotBlank()) {
                    Text(subtitle, fontSize = 12.sp, color = RefSecondary, modifier = Modifier.padding(top = 2.dp))
                }
            }
        },
    ) { hIndex ->
        val hp = hours[hIndex]
        val hhmm = hp.time.substringAfter('T', "").take(5).ifBlank { hp.label }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(hhmm, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, color = Color(0xC7FFFFFF))
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.WaterDrop, contentDescription = null, tint = Color(0xFF42C6F5), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(4.dp))
                Text(hp.precipitationProbability?.let { "$it%" } ?: "--", fontSize = 21.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
        }
    }
}

private class CompareInfo(
    val title: String,
    val todayLabel: String,
    val prevLabel: String,
    val todayFrac: Float,
    val prevFrac: Float,
)

private fun buildDaySummary(
    type: MetricDetailType,
    hours: List<HourlyForecast>,
    dayName: String,
    unit: TemperatureUnit,
    day: DailyForecast?,
    report: WeatherReport,
): String {
    if (hours.isEmpty()) return "${dayName}暂无逐小时预报数据。"
    val label = if (dayName == "今天") "今日" else dayName
    val subject = if (dayName == "今天") "今天的" else "${dayName}的"
    return when (type) {
        MetricDetailType.CONDITIONS -> {
            val tList = hours.mapIndexedNotNull { i, h -> h.temperature?.let { Triple(i, it, h.time) } }
            if (tList.isEmpty()) return "${subject}气温：--。"
            val minE = tList.minBy { it.second }
            val maxE = tList.maxBy { it.second }
            fun hourOf(e: Triple<Int, Double, String>) = e.third.substringAfter('T').take(2).toIntOrNull() ?: e.first
            val app = hours.mapNotNull { it.apparentTemperature }
            val appPart = if (app.isEmpty()) "体感温度：--。" else "体感温度范围为 ${unit.format(app.minOrNull())} 至 ${unit.format(app.maxOrNull())}。"
            "${subject}最低气温将在 ${String.format(Locale.US, "%02d:00", hourOf(minE))} 左右降至 ${unit.format(minE.second)}，最高气温将在 ${String.format(Locale.US, "%02d:00", hourOf(maxE))} 左右升至 ${unit.format(maxE.second)}。$appPart"
        }
        MetricDetailType.UV -> {
            val uList = hours.mapIndexedNotNull { i, h -> h.uvIndex?.let { Triple(i, it, h.time) } }
            if (uList.isEmpty()) return "${label}紫外线指数：--。"
            val maxE = uList.maxBy { it.second }
            val hr = maxE.third.substringAfter('T').take(2).toIntOrNull() ?: maxE.first
            "${label}最高紫外线指数为 ${maxE.second.roundToInt()}（${WeatherMath.uvLevelLabel(maxE.second)}），预计出现在 ${String.format(Locale.US, "%02d:00", hr)} 前后。"
        }
        MetricDetailType.WIND -> {
            val wList = hours.mapNotNull { it.windSpeedKmh }
            if (wList.isEmpty()) return "${label}风力：--。"
            val maxKmh = wList.maxOrNull()!!
            val gList = hours.mapNotNull { it.windGustKmh }
            val dirs = hours.mapNotNull { it.windDirectionDeg }
            val dirPart = if (dirs.isNotEmpty()) "主导风向为${windDirChar(dirs.map { it.toDouble() }.average())}，" else ""
            val gustPart = gList.maxOrNull()?.let { "阵风可达 ${(it / 3.6).roundToInt()} 米/秒。" } ?: "阵风：--。"
            "${label}${dirPart}最大风力 ${WeatherMath.beaufort(maxKmh)} 级（${(maxKmh / 3.6).roundToInt()} 米/秒），$gustPart"
        }
        MetricDetailType.PRECIP -> {
            val mms = hours.mapNotNull { it.precipitationMm }
            val probs = hours.mapNotNull { it.precipitationProbability }
            val sumTxt = if (mms.isEmpty()) "--" else WeatherMath.precipText(mms.sum())
            val probTxt = probs.maxOrNull()?.let { "$it%" } ?: "--"
            "${label}预计总降水量为 $sumTxt 毫米，最高降水概率 $probTxt。"
        }
        MetricDetailType.HUMIDITY -> {
            val hs = hours.mapNotNull { it.humidity }
            if (hs.isEmpty()) return "${label}相对湿度：--。"
            val dews = hours.mapNotNull { it.dewPointC }
            val dewPart = if (dews.isEmpty()) "露点温度：--。" else "露点温度介于 ${unit.format(dews.minOrNull())} 至 ${unit.format(dews.maxOrNull())} 之间。"
            "${label}平均相对湿度约为 ${hs.average().roundToInt()}%，$dewPart"
        }
        MetricDetailType.VISIBILITY -> {
            val v = hours.mapNotNull { it.visibilityKm }
            if (v.isEmpty()) return "${label}能见度：--。"
            val avg = v.average()
            "${label}能见度整体${if (avg >= 15.0) "非常好" else if (avg >= 10.0) "良好" else "一般"}，范围在 ${v.minOrNull()!!.roundToInt()} 至 ${v.maxOrNull()!!.roundToInt()} 公里。"
        }
        MetricDetailType.PRESSURE -> {
            val ps = hours.mapNotNull { it.pressureHpa }.filter { it > 100 }
            if (ps.isEmpty()) return "${label}气压：--。"
            "${label}平均气压约为 ${String.format(Locale.US, "%,d", ps.average().roundToInt())} 百帕，波动范围在 ${String.format(Locale.US, "%,d", ps.minOrNull()!!.roundToInt())} 至 ${String.format(Locale.US, "%,d", ps.maxOrNull()!!.roundToInt())} 百帕。"
        }
    }
}

private fun buildComparison(type: MetricDetailType, today: List<HourlyForecast>, prev: List<HourlyForecast>, unit: TemperatureUnit): CompareInfo? {
    return when (type) {
        MetricDetailType.CONDITIONS -> {
            val tRaw = today.mapNotNull { it.temperature }.maxOrNull() ?: return null
            val pRaw = prev.mapNotNull { it.temperature }.maxOrNull() ?: return null
            val tMax = unit.convert(tRaw)
            val pMax = unit.convert(pRaw)
            val diff = (tMax - pMax).roundToInt()
            val title = if (diff > 0) "今天最高气温比昨天高 $diff°。" else if (diff < 0) "今天最高气温比昨天低 ${-diff}°。" else "今天最高气温与昨天持平。"
            val mx = max(abs(tMax), abs(pMax)).coerceAtLeast(1.0)
            CompareInfo(title, "${tMax.roundToInt()}°", "${pMax.roundToInt()}°", (abs(tMax) / mx).toFloat().coerceIn(0.45f, 1f), (abs(pMax) / mx).toFloat().coerceIn(0.45f, 1f))
        }
        MetricDetailType.UV -> {
            val tMax = today.mapNotNull { it.uvIndex }.maxOrNull()?.roundToInt() ?: return null
            val pMax = prev.mapNotNull { it.uvIndex }.maxOrNull()?.roundToInt() ?: return null
            val title = if (tMax > pMax) "今天最高紫外线指数高于昨天。" else if (tMax < pMax) "今天最高紫外线指数低于昨天。" else "今天最高紫外线指数与昨天类似。"
            val mx = max(tMax, pMax).coerceAtLeast(1)
            CompareInfo(title, "$tMax", "$pMax", (tMax.toFloat() / mx).coerceIn(0.2f, 1f), (pMax.toFloat() / mx).coerceIn(0.2f, 1f))
        }
        MetricDetailType.WIND -> {
            val tList = today.mapNotNull { it.windSpeedKmh?.div(3.6) }
            val pList = prev.mapNotNull { it.windSpeedKmh?.div(3.6) }
            if (tList.isEmpty() || pList.isEmpty()) return null
            val tW = tList.average()
            val pW = pList.average()
            val title = if (tW - pW > 1.0) "今天风力比昨天更强。" else if (pW - tW > 1.0) "今天风力比昨天更柔和。" else "今天风力与昨天相当。"
            val mx = max(tW, pW).coerceAtLeast(0.5)
            CompareInfo(title, "${tW.roundToInt()}米/秒", "${pW.roundToInt()}米/秒", (tW / mx).toFloat().coerceIn(0.25f, 1f), (pW / mx).toFloat().coerceIn(0.25f, 1f))
        }
        MetricDetailType.HUMIDITY -> {
            val tList = today.mapNotNull { it.humidity?.toDouble() }
            val pList = prev.mapNotNull { it.humidity?.toDouble() }
            if (tList.isEmpty() || pList.isEmpty()) return null
            val tH = tList.average().roundToInt()
            val pH = pList.average().roundToInt()
            val title = if (tH - pH >= 3) "今天平均湿度高于昨天。" else if (pH - tH >= 3) "今天平均湿度低于昨天。" else "今天平均湿度与昨天接近。"
            CompareInfo(title, "$tH%", "$pH%", (tH / 100f).coerceAtLeast(0.25f), (pH / 100f).coerceAtLeast(0.25f))
        }
        MetricDetailType.VISIBILITY -> {
            val tList = today.mapNotNull { it.visibilityKm }
            val pList = prev.mapNotNull { it.visibilityKm }
            if (tList.isEmpty() || pList.isEmpty()) return null
            val tV = tList.average().roundToInt()
            val pV = pList.average().roundToInt()
            val title = if (tV > pV) "今天能见度比昨天更好。" else if (tV < pV) "今天能见度比昨天略差。" else "今天能见度与昨天接近。"
            val mx = max(tV, pV).coerceAtLeast(1)
            CompareInfo(title, "$tV 公里", "$pV 公里", (tV.toFloat() / mx).coerceAtLeast(0.25f), (pV.toFloat() / mx).coerceAtLeast(0.25f))
        }
        else -> null
    }
}

@Composable
private fun CompareBar(label: String, valueText: String, fraction: Float, tagColor: Color, tagTextColor: Color, valueColor: Color) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(30.dp), contentAlignment = Alignment.CenterStart) {
        val maxPillW = (maxWidth - 82.dp).coerceAtLeast(48.dp)
        val pillW = maxPillW * fraction.coerceIn(0.22f, 1f)
        Box(
            modifier = Modifier.width(pillW).height(28.dp).clip(RoundedCornerShape(14.dp)).background(tagColor).padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = tagTextColor, maxLines = 1)
        }
        Text(valueText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = valueColor, modifier = Modifier.align(Alignment.CenterEnd))
    }
}

// ---------------- AQI Detail ----------------

@Composable
private fun AqiDetailScreen(report: WeatherReport, onBack: () -> Unit, onNavigate: (DetailRoute) -> Unit) {
    val aq = report.airQuality
    DetailScaffold(title = "空气质量", icon = Icons.Filled.Apps, onBack = onBack) {
        Spacer(Modifier.height(10.dp))
        val aqi = aq?.aqi
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = if (aqi != null) "$aqi" else "--", fontSize = 48.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(Modifier.width(12.dp))
            Text(
                text = aq?.levelLabel ?: "--",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = if (aqi != null) Color(ChinaAqiCalculator.levelColor(aqi)) else Color.White,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (aq?.primaryPollutant != null) "中国环境空气质量指数 (HJ 633-2012) · 首要污染物：${aq.primaryPollutant}" else "中国环境空气质量指数 (HJ 633-2012)",
            fontSize = 13.sp,
            color = RefSecondary,
        )
        Spacer(Modifier.height(16.dp))

        DetailCard {
            AqiScaleBar(aq?.aqi?.toFloat())
            if (aq != null) {
                Spacer(Modifier.height(14.dp))
                Text(ChinaAqiCalculator.levelAdvice(aq.aqi), fontSize = 14.sp, color = Color(0xF2FFFFFF), lineHeight = 22.sp)
            }
        }


        DetailSection(title = "污染物明细") {
            if (aq != null) {
                data class Poll(val name: String, val desc: String, val value: Double?, val valTxt: String, val unit: String, val scale: Double)
                val items = listOf(
                    Poll("PM2.5", "细颗粒物", aq.pm25, aq.pm25?.let { String.format(Locale.US, "%.1f", it) } ?: "--", "µg/m³", 150.0),
                    Poll("PM10", "可吸入颗粒物", aq.pm10, aq.pm10?.let { String.format(Locale.US, "%.1f", it) } ?: "--", "µg/m³", 200.0),
                    Poll("O₃", "臭氧", aq.ozone, aq.ozone?.let { String.format(Locale.US, "%.1f", it) } ?: "--", "µg/m³", 200.0),
                    Poll("NO₂", "二氧化氮", aq.no2, aq.no2?.let { String.format(Locale.US, "%.1f", it) } ?: "--", "µg/m³", 200.0),
                    Poll("SO₂", "二氧化硫", aq.so2, aq.so2?.let { String.format(Locale.US, "%.1f", it) } ?: "--", "µg/m³", 150.0),
                    Poll("CO", "一氧化碳", aq.coUgM3?.div(1000.0), aq.coUgM3?.let { String.format(Locale.US, "%.2f", it / 1000.0) } ?: "--", "mg/m³", 4.0),
                )
                items.forEachIndexed { i, p ->
                    if (i > 0) DetailDivider()
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(p.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Spacer(Modifier.width(8.dp))
                            Text(p.desc, fontSize = 13.sp, color = RefSecondary)
                            Spacer(Modifier.weight(1f))
                            Text(p.valTxt, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                            if (p.value != null) {
                                Spacer(Modifier.width(4.dp))
                                Text(p.unit, fontSize = 12.sp, color = RefSecondary)
                            }
                        }
                        Spacer(Modifier.height(9.dp))
                        val frac = p.value?.let { (it / p.scale).toFloat().coerceIn(0.03f, 1f) }
                        val barColor = when {
                            frac == null -> Color.Transparent
                            frac < 0.33f -> Color(0xFF34C759)
                            frac < 0.5f -> Color(0xFFFFD60A)
                            frac < 0.67f -> Color(0xFFFF9F0A)
                            frac < 0.85f -> Color(0xFFFF3B30)
                            else -> Color(0xFFBF40BF)
                        }
                        Canvas(modifier = Modifier.fillMaxWidth().height(5.dp)) {
                            drawRoundRect(Color(0x26FFFFFF), size = size, cornerRadius = CornerRadius(size.height / 2))
                            if (frac != null) {
                                drawRoundRect(barColor, size = Size(size.width * frac, size.height), cornerRadius = CornerRadius(size.height / 2))
                            }
                        }
                    }
                }
            } else {
                Text("暂无空气质量分项数据", color = RefSecondary, fontSize = 14.sp)
            }
        }

        DetailSection(title = "等级标准 (CN)") {
            val rows = listOf(
                Triple("优", "0 – 50", Color(0xFF34C759)),
                Triple("良", "51 – 100", Color(0xFFFFD60A)),
                Triple("轻度污染", "101 – 150", Color(0xFFFF9F0A)),
                Triple("中度污染", "151 – 200", Color(0xFFFF3B30)),
                Triple("重度污染", "201 – 300", Color(0xFFBF40BF)),
                Triple("严重污染", "> 300", Color(0xFFD93025)),
            )
            rows.forEachIndexed { i, r ->
                if (i > 0) DetailDivider()
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(9.dp).background(r.third, CircleShape))
                    Spacer(Modifier.width(10.dp))
                    Text(r.first, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color.White)
                    Spacer(Modifier.weight(1f))
                    Text(r.second, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color(0xCCFFFFFF))
                }
            }
        }
    }
}

// ---------------- Average Detail ----------------

@Composable
private fun AverageDetailScreen(report: WeatherReport, unit: TemperatureUnit, onBack: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    val days = report.daily.take(10)
    val today = days.firstOrNull()
    val climate = report.climate
    val histToday = climate?.avgMaxTempFor(today?.date ?: "")
    val todayMaxC = today?.maxTemp
    val deltaUnits = if (histToday != null && todayMaxC != null) unit.convert(todayMaxC) - unit.convert(histToday) else null
    val diffInt = deltaUnits?.roundToInt()

    DetailScaffold(title = "平均", icon = Icons.AutoMirrored.Filled.TrendingUp, onBack = onBack) {
        Spacer(Modifier.height(10.dp))
        SegmentSwitch("气温", "降水", tab, { tab = it })
        Spacer(Modifier.height(18.dp))

        if (tab == 0) {
            val headline = when {
                deltaUnits == null -> "--"
                deltaUnits > 0.4 -> "比平均值高 +${deltaUnits.roundToInt()}°"
                deltaUnits < -0.4 -> "比平均值低 ${(-deltaUnits).roundToInt()}°"
                else -> "与平均值持平"
            }
            Text(text = headline, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "历史日均最高温：${histToday?.let { unit.format(it) } ?: "--"} · 今日最高温：${unit.format(todayMaxC)}",
                fontSize = 13.sp,
                color = RefSecondary,
            )
            Spacer(Modifier.height(14.dp))
            DetailCard {
                AverageTempChart(days.map { it.maxTemp }, days.map { climate?.avgMaxTempFor(it.date) }, days.map { it.date })
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "虚线及灰带代表近 10 年同期历史平均最高温正常波动范围",
                    fontSize = 11.sp,
                    color = RefTertiary,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            DetailSection(title = "气温对比") {
                DetailRow("今天最高温", unit.format(todayMaxC))
                DetailDivider()
                DetailRow("历史日均最高温", histToday?.let { unit.format(it) } ?: "--")
                DetailDivider()
                val diffStr = when { diffInt == null -> "--"; diffInt > 0 -> "+$diffInt°"; diffInt < 0 -> "-${-diffInt}°"; else -> "0°" }
                DetailRow("温差", diffStr, Color(0xFFFF9F0A))
            }
        } else {
            val todayP = today?.precipitationSumMm
            val histP = climate?.avgPrecipFor(today?.date ?: "")
            val diffP = if (todayP != null && histP != null) todayP - histP else null
            Text(
                text = when {
                    diffP == null -> "--"
                    abs(diffP) < 0.2 -> "与平均降水接近"
                    diffP > 0 -> "比平均降水偏多 ${WeatherMath.precipText(diffP)} 毫米"
                    else -> "比平均降水偏少 ${WeatherMath.precipText(-diffP)} 毫米"
                },
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Spacer(Modifier.height(6.dp))
            Text("今日预计降水 ${WeatherMath.precipText(todayP)} 毫米 · 历史日均 ${WeatherMath.precipText(histP)} 毫米", fontSize = 13.sp, color = RefSecondary)
            Spacer(Modifier.height(14.dp))
            DetailCard {
                PrecipCompareChart(days.map { it.precipitationSumMm }, days.map { climate?.avgPrecipFor(it.date) })
            }
            DetailSection(title = "降水对比") {
                DetailRow("今日预计降水", todayP?.let { "${WeatherMath.precipText(it)} 毫米" } ?: "--")
                DetailDivider()
                DetailRow("历史日均降水", histP?.let { "${WeatherMath.precipText(it)} 毫米" } ?: "--")
            }
        }

        DetailSection(title = "关于历史平均值") {
            Text(
                text = "历史平均值基于当地过去 10 年同期（前后 7 天窗口）的真实气象归档数据计算得出，帮助你快速判断今日冷暖是否异常。",
                fontSize = 15.sp,
                color = Color(0xB8FFFFFF),
                lineHeight = 23.sp,
            )
        }
    }
}

@Composable
private fun AverageTempChart(todayVals: List<Double?>, histVals: List<Double?>, dates: List<String>) {
    if (todayVals.isEmpty()) return
    val textMeasurer = rememberTextMeasurer()
    val lblStyle = LocalTextStyle.current.copy(color = Color(0x99FFFFFF), fontSize = 10.sp)
    val endPadPx = with(LocalDensity.current) { 34.dp.toPx() }
    Canvas(modifier = Modifier.fillMaxWidth().height(180.dp)) {
        val all = todayVals.filterNotNull() + histVals.filterNotNull()
        val minV = (all.minOrNull() ?: 0.0) - 3.5
        val maxV = (all.maxOrNull() ?: 1.0) + 3.5
        val w = size.width - endPadPx
        val h = size.height - 20.dp.toPx()
        val xAt: (Int) -> Float = { i -> w * i / (todayVals.size - 1).coerceAtLeast(1) }
        val yAt: (Double) -> Float = { v -> (h * (1.0 - ((v - minV) / (maxV - minV)))).toFloat().coerceIn(4f, h) }

        val hIdxs = histVals.indices.filter { histVals[it] != null }
        if (hIdxs.size >= 2) {
            val bandTop = Path()
            hIdxs.forEachIndexed { k, i ->
                val hv = histVals[i] ?: return@forEachIndexed
                if (k == 0) bandTop.moveTo(xAt(i), yAt(hv + 2.5)) else bandTop.lineTo(xAt(i), yAt(hv + 2.5))
            }
            val band = Path().apply {
                addPath(bandTop)
                for (k in hIdxs.indices.reversed()) {
                    val i = hIdxs[k]
                    val hv = histVals[i] ?: continue
                    lineTo(xAt(i), yAt(hv - 2.5))
                }
                close()
            }
            drawPath(band, Color(0x26FFFFFF))
        }

        for (g in 0..4) {
            val y = h * g / 4f
            drawLine(Color(0x12FFFFFF), Offset(0f, y), Offset(w, y), strokeWidth = 0.6.dp.toPx())
            val v = maxV - (maxV - minV) * g / 4.0
            val lr = textMeasurer.measure("${v.roundToInt()}°", lblStyle)
            drawText(lr, topLeft = Offset(w + 6.dp.toPx(), y - lr.size.height / 2f))
        }

        val avgPath = Path()
        var started = false
        histVals.forEachIndexed { i, hv ->
            if (hv != null) {
                if (!started) { avgPath.moveTo(xAt(i), yAt(hv)); started = true } else avgPath.lineTo(xAt(i), yAt(hv))
            }
        }
        drawPath(avgPath, Color(0xAAFFFFFF), style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))

        val tPts = todayVals.mapIndexedNotNull { i, v -> if (v != null) Offset(xAt(i), yAt(v)) else null }
        if (tPts.size >= 2) {
            val line = smoothLine(tPts)
            val fill = Path().apply { addPath(line); lineTo(tPts.last().x, h); lineTo(tPts.first().x, h); close() }
            drawPath(fill, Brush.verticalGradient(listOf(Color(0x44D5D94A), Color(0x00D5D94A))))
            drawPath(line, Color(0xFFD5D94A), style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round))
            drawCircle(Color.White, radius = 4.dp.toPx(), center = tPts.first())
        } else if (tPts.size == 1) {
            drawCircle(Color(0xFFD5D94A), radius = 3.5.dp.toPx(), center = tPts.first())
        }

        val xIdx = listOf(0, 3, 6, 9).filter { it < todayVals.size }
        xIdx.forEach { idx ->
            val lbl = if (idx == 0) "今天" else dates.getOrNull(idx)?.substring(5)?.let { "${it.substringBefore('-').toInt()}/${it.substringAfter('-').toInt()}" } ?: ""
            val lr = textMeasurer.measure(lbl, lblStyle)
            drawText(lr, topLeft = Offset((xAt(idx) - lr.size.width / 2f).coerceIn(0f, w - lr.size.width), h + 5.dp.toPx()))
        }
    }
}

@Composable
private fun PrecipCompareChart(todayVals: List<Double?>, histVals: List<Double?>) {
    if (todayVals.isEmpty()) return
    Canvas(modifier = Modifier.fillMaxWidth().height(170.dp)) {
        val mx = (todayVals.filterNotNull() + histVals.filterNotNull()).maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        val w = size.width
        val h = size.height - 18.dp.toPx()
        val slot = w / todayVals.size
        todayVals.forEachIndexed { i, v ->
            if (v != null) {
                val bh = (h * (v / mx)).toFloat().coerceAtLeast(3.dp.toPx())
                drawRoundRect(AccentBlue, topLeft = Offset(i * slot + slot * 0.22f, h - bh), size = Size(slot * 0.56f, bh), cornerRadius = CornerRadius(4.dp.toPx()))
            }
            histVals.getOrNull(i)?.let { hv ->
                val hy = h - (h * (hv / mx)).toFloat()
                drawCircle(Color.White, radius = 3.dp.toPx(), center = Offset(i * slot + slot / 2f, hy.coerceIn(4f, h)))
            }
        }
    }
}

// ---------------- Moon Detail ----------------

@Composable
private fun MoonDetailScreen(report: WeatherReport, onBack: () -> Unit) {
    val tz = report.timezone
    val zone = ZoneId.of(tz)
    val lat = report.city.latitude
    val lon = report.city.longitude
    val nowMs = if (report.fetchedAtEpochMs > 0) report.fetchedAtEpochMs else System.currentTimeMillis()

    var selectedDate by remember { mutableStateOf(LocalDate.now(zone)) }
    var yearMonth by remember { mutableStateOf(YearMonth.from(LocalDate.now(zone))) }
    var offsetDays by remember { mutableFloatStateOf(0f) }
    val scrollState = rememberScrollState()

    val previewMillis = remember(selectedDate, offsetDays, nowMs) {
        if (selectedDate == LocalDate.now(zone)) {
            (nowMs + offsetDays * 86400000.0).toLong()
        } else {
            selectedDate.atTime(20, 0).atZone(zone).plusMinutes((offsetDays * 1440).toLong()).toInstant().toEpochMilli()
        }
    }

    val baseIllum = WeatherMath.moonIllumination(previewMillis)
    val phaseName = WeatherMath.moonPhaseName(previewMillis)
    val phaseFrac = WeatherMath.moonPhaseFraction(previewMillis)
    val distanceKm = WeatherMath.moonDistanceKm(previewMillis).roundToInt()
    val events = remember(selectedDate, tz, lat, lon) {
        val noonMs = selectedDate.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        WeatherMath.moonEvents(tz, lat, lon, noonMs)
    }
    val nextFullDays = WeatherMath.nextFullMoonDays(previewMillis, tz)
    val zdt = Instant.ofEpochMilli(previewMillis).atZone(zone)
    val todayLocal = LocalDate.now(zone)

    DetailScaffold(
        title = phaseName,
        icon = Icons.Filled.DarkMode,
        onBack = onBack,
        showTitle = scrollState.value > 520,
        scrollState = scrollState,
    ) {
        Spacer(Modifier.height(10.dp))
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            MoonDisc(phaseFrac, modifier = Modifier.size(172.dp))
            Spacer(Modifier.height(18.dp))
            Text(phaseName, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${zdt.monthValue}月${zdt.dayOfMonth}日 ${weekDayLong(zdt.toLocalDate())} ${String.format(Locale.US, "%02d:%02d", zdt.hour, zdt.minute)}",
                fontSize = 14.sp,
                color = RefSecondary,
            )
        }

        Spacer(Modifier.height(20.dp))
        val rulerLabels = listOf(-1L, 0L, 1L, 2L).map { d ->
            val day = selectedDate.plusDays(d)
            if (day == todayLocal) "今天" else "周" + weekDayLong(day).removePrefix("星期")
        }
        DetailCard(padding = false) {
            Box(modifier = Modifier.fillMaxWidth().height(66.dp)) {
                val rulerStyle = LocalTextStyle.current.copy(color = Color(0xB3FFFFFF), fontSize = 12.sp)
                val tm = rememberTextMeasurer()
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val pad = 24.dp.toPx()
                    val innerW = w - pad * 2
                    val labelFracs = listOf(0.20f, 0.41f, 0.62f, 0.83f)
                    rulerLabels.forEachIndexed { i, lbl ->
                        val cx = w * labelFracs[i]
                        val lr = tm.measure(lbl, if (lbl == "今天") rulerStyle.copy(color = AccentBlue, fontWeight = FontWeight.SemiBold) else rulerStyle)
                        drawText(lr, topLeft = Offset(cx - lr.size.width / 2f, 10.dp.toPx()))
                    }
                    val ticks = 48
                    for (i in 0..ticks) {
                        val x = pad + innerW * i / ticks
                        val tall = i % 6 == 0
                        val hTick = if (tall) 22.dp.toPx() else 12.dp.toPx()
                        drawLine(Color(0x66FFFFFF), Offset(x, 36.dp.toPx()), Offset(x, 36.dp.toPx() + hTick), strokeWidth = 1.dp.toPx())
                    }
                    val posFrac = ((offsetDays + 4f) / 8f).coerceIn(0f, 1f)
                    val cx = pad + innerW * posFrac
                    drawLine(AccentBlue, Offset(cx, 6.dp.toPx()), Offset(cx, 60.dp.toPx()), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
                }
                Slider(
                    value = offsetDays,
                    onValueChange = { offsetDays = it },
                    valueRange = -4f..4f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.Transparent,
                        activeTrackColor = Color.Transparent,
                        inactiveTrackColor = Color.Transparent,
                    ),
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Text(
            text = "左右拖动时间标尺可实时预览月相变化",
            fontSize = 12.sp,
            color = RefSecondary,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(18.dp))
        DetailCard {
            DetailRow("照射范围", "${(baseIllum * 100).roundToInt()}%")
            DetailDivider()
            DetailRow("月落", events.moonsetToday?.let { WeatherMath.clockMillisToLocal(it, tz) } ?: "--")
            DetailDivider()
            DetailRow("月出", events.moonriseToday?.let { WeatherMath.clockMillisToLocal(it, tz) } ?: "--")
            DetailDivider()
            DetailRow("下次满月", if (nextFullDays == 0) "今天" else "${nextFullDays}天")
            DetailDivider()
            DetailRow("距离", String.format(Locale.US, "%,d", distanceKm).plus(" 公里"))
        }

        DetailSection(title = "日历") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("‹", fontSize = 24.sp, color = AccentBlue, modifier = Modifier.clickable { yearMonth = yearMonth.minusMonths(1) }.padding(horizontal = 12.dp))
                Text("${yearMonth.year}年${yearMonth.monthValue}月", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text("›", fontSize = 24.sp, color = AccentBlue, modifier = Modifier.clickable { yearMonth = yearMonth.plusMonths(1) }.padding(horizontal = 12.dp))
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("日", "一", "二", "三", "四", "五", "六").forEach { w ->
                    Text(w, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = RefSecondary, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(6.dp))
            val first = yearMonth.atDay(1)
            val lead = first.dayOfWeek.value % 7
            val daysInMonth = yearMonth.lengthOfMonth()
            val rows = (lead + daysInMonth + 6) / 7
            for (r in 0 until rows) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (c in 0 until 7) {
                        val idx = r * 7 + c
                        val dayNum = idx - lead + 1
                        if (dayNum in 1..daysInMonth) {
                            val date = yearMonth.atDay(dayNum)
                            val noonMs = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
                            val isSel = date == selectedDate
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(0.85f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { selectedDate = date; offsetDays = 0f },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    "$dayNum",
                                    fontSize = 12.sp,
                                    fontWeight = if (isSel || date == todayLocal) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSel) AccentBlue else Color(0xE6FFFFFF),
                                )
                                Spacer(Modifier.height(3.dp))
                                MoonDisc(WeatherMath.moonPhaseFraction(noonMs), modifier = Modifier.size(18.dp), detailTexture = false)
                            }
                        } else {
                            Spacer(Modifier.weight(1f).aspectRatio(0.85f))
                        }
                    }
                }
            }
        }

        DetailCard(modifier = Modifier.padding(top = 14.dp)) {
            val baseMs = selectedDate.atStartOfDay(zone).toInstant().toEpochMilli()
            val fullMs = WeatherMath.nextFullMoonMillis(baseMs)
            val newMs = WeatherMath.nextNewMoonMillis(baseMs)
            DetailRow("新月", phaseShortDate(newMs, tz))
            DetailDivider()
            DetailRow("满月", phaseShortDate(fullMs, tz))
        }

        DetailSection(title = "关于照射范围") {
            Text("照射范围是月球朝向地球的表面上，被太阳照亮部分的百分比。满月即 100% 照亮，新月即 0% 照亮。此百分比并不考虑月亮是否升起或是否有云，因此即使看不到月亮，该数字仍可大于零。", fontSize = 15.sp, color = Color(0xB8FFFFFF), lineHeight = 23.sp)
        }
        DetailSection(title = "关于月球距离") {
            Text("月球沿椭圆轨道绕地球运行，近地点距离地球约 35.6 万公里，远地点约 40.6 万公里，平均距离约为 38.4 万公里。轨道偏心导致月球视大小与月相周期每天有细微差异。", fontSize = 15.sp, color = Color(0xB8FFFFFF), lineHeight = 23.sp)
        }
    }
}

private fun phaseShortDate(ms: Long, tz: String): String {
    val z = Instant.ofEpochMilli(ms).atZone(ZoneId.of(tz))
    return "${z.monthValue}月${z.dayOfMonth}日 周${weekDayShort(z.toLocalDate())}"
}

// ---------------- Sun Detail ----------------

private data class MonthSunAvg(val month: Int, val srMin: Int, val ssMin: Int)
private data class LongestDay(val month: Int, val day: Int, val millis: Long)

@Composable
private fun SunDetailScreen(report: WeatherReport, onBack: () -> Unit) {
    val tz = report.timezone
    val zone = ZoneId.of(tz)
    var simMinute by remember { mutableStateOf<Int?>(null) }
    val realNowMs = System.currentTimeMillis()
    val realToday = Instant.ofEpochMilli(realNowMs).atZone(zone).toLocalDate()
    val todayStartMs = remember(realToday, tz) { realToday.atStartOfDay(zone).toInstant().toEpochMilli() }
    val nowMs = simMinute?.let { todayStartMs + it * 60000L } ?: realNowMs
    val nowZ = Instant.ofEpochMilli(nowMs).atZone(zone)
    val todayLocal = realToday
    val lat = report.city.latitude
    val lon = report.city.longitude

    val sunDay = remember(todayLocal, lat, lon, tz) { WeatherMath.sunDay(todayLocal, tz, lat, lon) }
    val nextDaySun = remember(todayLocal, lat, lon, tz) { WeatherMath.sunDay(todayLocal.plusDays(1), tz, lat, lon) }
    val tomorrowSunrise = nextDaySun.sunrise

    val sr = sunDay.sunrise ?: report.daily.firstOrNull()?.let { WeatherMath.clockToEpoch(todayLocal, it.sunrise, tz) }
    val ss = sunDay.sunset ?: report.daily.firstOrNull()?.let { WeatherMath.clockToEpoch(todayLocal, it.sunset, tz) }
    val isAfterSunrise = sr != null && nowMs >= sr
    val beforeSunset = ss != null && nowMs < ss
    val showingSunset = isAfterSunrise && beforeSunset
    val heroMs = if (showingSunset) ss else (if (!isAfterSunrise) sr else tomorrowSunrise ?: sr)
    val heroLabel = when {
        showingSunset -> "今天日落"
        !isAfterSunrise -> "今天日出"
        tomorrowSunrise != null -> "明天日出"
        else -> "今天日出"
    }
    val srMinOfDay = sr?.let { Instant.ofEpochMilli(it).atZone(zone).let { z -> z.hour * 60 + z.minute } }
    val ssMinOfDay = ss?.let { Instant.ofEpochMilli(it).atZone(zone).let { z -> z.hour * 60 + z.minute } }
    val nowSecondsOfDay = (nowZ.hour * 3600 + nowZ.minute * 60 + nowZ.second).toFloat()

    val dayLengthText = sunDay.dayLengthMillis?.let {
        val totalMin = (it / 60000L).coerceAtLeast(0L)
        "${totalMin / 60}小时 ${totalMin % 60}分钟"
    } ?: "--"

    val (monthly, longest) = remember(lat, lon, tz, todayLocal.year) {
        fun avgMinOf(msList: List<Long?>): Int {
            val vals = msList.filterNotNull().map {
                val z = Instant.ofEpochMilli(it).atZone(zone)
                z.hour * 60.0 + z.minute + z.second / 60.0
            }
            return if (vals.isEmpty()) 0 else vals.average().roundToInt()
        }
        val months = (1..12).map { m ->
            val days = listOf(1, 8, 15, 22, 28).map { d -> WeatherMath.sunDay(LocalDate.of(todayLocal.year, m, d), tz, lat, lon) }
            MonthSunAvg(m, avgMinOf(days.map { it.sunrise }), avgMinOf(days.map { it.sunset }))
        }
        val solstice = LocalDate.of(todayLocal.year, if (lat >= 0) 6 else 12, 21)
        var bestDate = solstice
        var bestLen = 0L
        for (off in -15..15 step 2) {
            val d = solstice.plusDays(off.toLong())
            val len = WeatherMath.sunDay(d, tz, lat, lon).dayLengthMillis ?: 0L
            if (len > bestLen) { bestLen = len; bestDate = d }
        }
        for (off in -2L..2L) {
            val d = bestDate.plusDays(off)
            val len = WeatherMath.sunDay(d, tz, lat, lon).dayLengthMillis ?: 0L
            if (len > bestLen) { bestLen = len; bestDate = d }
        }
        Pair(months, LongestDay(bestDate.monthValue, bestDate.dayOfMonth, bestLen))
    }

    DetailScaffold(title = "日出日落", icon = null, onBack = onBack) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val wDp = maxWidth.value
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.height((0.03f * wDp).dp))
                Text(
                    text = heroMs?.let { WeatherMath.clockMillisToLocal(it, tz) } ?: "--:--",
                    fontSize = (0.088f * wDp).sp,
                    lineHeight = (0.094f * wDp).sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFF5F5F7),
                    maxLines = 1,
                    style = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                )
                Text(
                    text = heroLabel,
                    fontSize = (0.036f * wDp).sp,
                    lineHeight = (0.05f * wDp).sp,
                    fontWeight = FontWeight.Normal,
                    color = Color(0xB8FFFFFF),
                    maxLines = 1,
                    style = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                )
                Spacer(Modifier.height((0.034f * wDp).dp))

                SunPathChart(
                    srMin = srMinOfDay,
                    ssMin = ssMinOfDay,
                    nowSecondsOfDay = nowSecondsOfDay,
                )

                val isDebugBuild = BuildConfig.DEBUG
                if (isDebugBuild) {
                    Spacer(Modifier.height((0.03f * wDp).dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x14FFFFFF))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        val effMinute = simMinute ?: (nowSecondsOfDay / 60f).roundToInt().coerceIn(0, 1439)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "模拟时间预览",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xCCFFFFFF),
                                style = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = String.format(Locale.US, "%02d:%02d", effMinute / 60, effMinute % 60),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    style = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                                )
                                if (simMinute != null) {
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "恢复实时",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF3CD3FE),
                                        modifier = Modifier.clickable { simMinute = null },
                                        style = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                                    )
                                }
                            }
                        }
                        Slider(
                            value = effMinute.toFloat(),
                            onValueChange = { simMinute = it.roundToInt().coerceIn(0, 1439) },
                            valueRange = 0f..1439f,
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color(0xFF3CD3FE),
                                inactiveTrackColor = Color(0x26FFFFFF),
                            ),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val noonMin = ((srMinOfDay ?: 360) + (ssMinOfDay ?: 1080)) / 2
                            listOf(
                                "午夜" to 0,
                                "日出" to (srMinOfDay ?: 360),
                                "正午" to noonMin,
                                "日落" to (ssMinOfDay ?: 1080),
                            ).forEach { (lbl, target) ->
                                val selected = simMinute == target
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(28.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (selected) Color(0x3D3CD3FE) else Color(0x1AFFFFFF))
                                        .clickable { simMinute = target },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = lbl,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (selected) Color(0xFF3CD3FE) else Color(0xE6FFFFFF),
                                        style = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height((0.035f * wDp).dp))
                } else {
                    Spacer(Modifier.height((0.035f * wDp).dp))
                }

                val detailRows = listOf(
                    "第一束光" to (sunDay.dawn?.let { WeatherMath.clockMillisToLocal(it, tz) } ?: "--:--"),
                    "今天日出" to (sr?.let { WeatherMath.clockMillisToLocal(it, tz) } ?: "--:--"),
                    "今天日落" to (ss?.let { WeatherMath.clockMillisToLocal(it, tz) } ?: "--:--"),
                    "最后一束光" to (sunDay.dusk?.let { WeatherMath.clockMillisToLocal(it, tz) } ?: "--:--"),
                    "总日照时间" to dayLengthText,
                )
                detailRows.forEachIndexed { idx, (label, value) ->
                    Box(
                        modifier = Modifier.fillMaxWidth().height((0.124f * wDp).dp),
                    ) {
                        Text(
                            text = label,
                            fontSize = (0.043f * wDp).sp,
                            lineHeight = (0.05f * wDp).sp,
                            fontWeight = FontWeight.Normal,
                            color = Color(0xEBFFFFFF),
                            maxLines = 1,
                            modifier = Modifier.align(Alignment.CenterStart),
                            style = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                        )
                        Text(
                            text = value,
                            fontSize = (0.043f * wDp).sp,
                            lineHeight = (0.05f * wDp).sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xF2FFFFFF),
                            maxLines = 1,
                            modifier = Modifier.align(Alignment.CenterEnd),
                            style = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                        )
                        if (idx < detailRows.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(0.5.dp)
                                    .background(Color(0x24FFFFFF)),
                            )
                        }
                    }
                }

                Spacer(Modifier.height((0.055f * wDp).dp))
                Text(
                    text = "日出日落平均时间",
                    fontSize = (0.055f * wDp).sp,
                    lineHeight = (0.066f * wDp).sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    style = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                )
                Spacer(Modifier.height((0.01f * wDp).dp))
                val longestHours = (longest.millis / 3600000.0).roundToInt()
                Text(
                    text = "最长日照时间：${longestHours}小时（${longest.month}月${longest.day}日）",
                    fontSize = (0.036f * wDp).sp,
                    lineHeight = (0.05f * wDp).sp,
                    fontWeight = FontWeight.Normal,
                    color = Color(0xB3FFFFFF),
                    maxLines = 1,
                    style = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                )
                Spacer(Modifier.height((0.028f * wDp).dp))

                val barTrackLeft = 0.375f * wDp
                val barTrackW = 0.479f * wDp
                val barH = (0.0134f * wDp).dp
                monthly.forEachIndexed { idx, m ->
                    val sFrac = ((m.srMin / 60f) - 4.5f) / 15.5f
                    val eFrac = ((m.ssMin / 60f) - 4.5f) / 15.5f
                    Box(
                        modifier = Modifier.fillMaxWidth().height((0.124f * wDp).dp),
                    ) {
                        Text(
                            text = "${m.month}月",
                            fontSize = (0.042f * wDp).sp,
                            lineHeight = (0.05f * wDp).sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.align(Alignment.CenterStart),
                            style = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .width((0.34f * wDp).dp)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            Text(
                                text = String.format(Locale.US, "%02d:%02d", m.srMin / 60, m.srMin % 60),
                                fontSize = (0.04f * wDp).sp,
                                lineHeight = (0.05f * wDp).sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xF0FFFFFF),
                                maxLines = 1,
                                style = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                            )
                        }
                        Canvas(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .offset(x = barTrackLeft.dp)
                                .width(barTrackW.dp)
                                .height(barH),
                        ) {
                            val r = size.height / 2f
                            drawRoundRect(
                                color = Color(0xFF1D3552),
                                size = size,
                                cornerRadius = CornerRadius(r),
                            )
                            val sx = (size.width * sFrac).coerceIn(0f, size.width)
                            val ex = (size.width * eFrac).coerceIn(sx, size.width)
                            drawRoundRect(
                                color = Color(0xFF3CD3FE),
                                topLeft = Offset(sx, 0f),
                                size = Size((ex - sx).coerceAtLeast(size.height), size.height),
                                cornerRadius = CornerRadius(r),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            Text(
                                text = String.format(Locale.US, "%02d:%02d", m.ssMin / 60, m.ssMin % 60),
                                fontSize = (0.04f * wDp).sp,
                                lineHeight = (0.05f * wDp).sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xF0FFFFFF),
                                maxLines = 1,
                                style = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                            )
                        }
                        if (idx < monthly.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(0.5.dp)
                                    .background(Color(0x24FFFFFF)),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SunPathChart(srMin: Int?, ssMin: Int?, nowSecondsOfDay: Float) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val wDp = maxWidth.value
        val dayFracR0 = ((srMin ?: 360) / 1440f).coerceIn(0.005f, 0.49f)
        val dayFracR1 = ((ssMin ?: 1080) / 1440f).coerceIn(dayFracR0 + 0.02f, 0.995f)
        val dayLenMin = ((ssMin ?: 1080) - (srMin ?: 360)).coerceIn(60, 1400).toFloat()
        val curveNorm: (Float) -> Float = remember(dayFracR0, dayFracR1, dayLenMin) {
            val mid = (dayFracR0 + dayFracR1) / 2f
            val a = (Math.PI * (dayFracR1 - dayFracR0)).toFloat()
            val ca = cos(a)
            val c2a = cos(2f * a)
            val c3a = cos(3f * a)
            val p = -0.0942f
            val q = 0.03475f
            val shape: (Float) -> Float = { u ->
                (cos(u) - ca) + p * (cos(2f * u) - c2a) + q * (cos(3f * u) - c3a)
            }
            val g0 = shape(0f).coerceAtLeast(0.05f)
            var sScale = (dayLenMin / 4050f) / g0
            var nightMaxG = 0f
            for (i in 0..200) {
                val u = a + (2f * Math.PI.toFloat() - 2f * a) * (i / 200f)
                nightMaxG = max(nightMaxG, -shape(u))
            }
            val nightDepth = sScale * nightMaxG
            if (0.52f + nightDepth > 0.94f) {
                sScale *= (0.94f - 0.52f) / nightDepth
            }
            sScale = min(sScale, (0.52f - 0.07f) / g0)
            val twoPi = 2f * Math.PI.toFloat()
            val scaleFinal = sScale
            val fn: (Float) -> Float = { f -> -scaleFinal * shape(twoPi * (f - mid)) }
            fn
        }
        val textStyle = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false))

        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((0.71f * wDp).dp)
                    .clip(RoundedCornerShape((0.026f * wDp).dp))
                    .background(Color(0x14FFFFFF)),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val horizonY = h * 0.52f
                    val gridStep = h * 0.159f
                    val gridW = max(1.dp.toPx(), 0.0025f * w)

                    for (k in listOf(-2, -1, 1, 2, 3)) {
                        val y = horizonY + k * gridStep
                        if (y in 0f..h) {
                            drawLine(
                                color = Color(0x1FFFFFFF),
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = gridW,
                            )
                        }
                    }

                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(0.008f * w, 0.01f * w))
                    listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                        val x = frac * w
                        drawLine(
                            color = Color(0x26FFFFFF),
                            start = Offset(x, 0f),
                            end = Offset(x, h),
                            strokeWidth = gridW,
                            pathEffect = dashEffect,
                        )
                    }

                    val curve = Path()
                    val steps = 720
                    for (i in 0..steps) {
                        val f = i / steps.toFloat()
                        val x = f * w
                        val y = horizonY + curveNorm(f) * h
                        if (i == 0) curve.moveTo(x, y) else curve.lineTo(x, y)
                    }
                    val strokeW = 0.0134f * w
                    clipRect(0f, 0f, w, horizonY) {
                        drawPath(
                            curve,
                            color = Color(0xF2E4E8EE),
                            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }
                    clipRect(0f, horizonY, w, h) {
                        drawPath(
                            curve,
                            brush = Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0f to Color(0x1EFFFFFF),
                                    dayFracR0 to Color(0x66FFFFFF),
                                    dayFracR1 to Color(0x66FFFFFF),
                                    1f to Color(0x1EFFFFFF),
                                ),
                                startX = 0f,
                                endX = w,
                            ),
                            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }

                    drawLine(
                        color = Color(0x73FFFFFF),
                        start = Offset(0f, horizonY),
                        end = Offset(w, horizonY),
                        strokeWidth = 0.005f * w,
                    )

                    val nowFrac = (nowSecondsOfDay / 86400f).coerceIn(0f, 1f)
                    val cx = w * nowFrac
                    val cy = horizonY + curveNorm(nowFrac) * h
                    clipRect(0f, horizonY, w, h) {
                        val rFill = 0.0285f * w
                        val ringW = 0.0035f * w
                        drawCircle(color = Color(0xFF363636), radius = rFill, center = Offset(cx, cy))
                        drawCircle(
                            color = Color(0xF2FFFFFF),
                            radius = rFill + ringW / 2f,
                            center = Offset(cx, cy),
                            style = Stroke(width = ringW),
                        )
                    }
                    clipRect(0f, 0f, w, horizonY) {
                        val glowR = 0.065f * w
                        drawCircle(
                            brush = Brush.radialGradient(
                                colorStops = arrayOf(
                                    0f to Color(0xBFFFFFFF),
                                    0.4f to Color(0x4DFFFFFF),
                                    1f to Color(0x00FFFFFF),
                                ),
                                center = Offset(cx, cy),
                                radius = glowR,
                            ),
                            radius = glowR,
                            center = Offset(cx, cy),
                        )
                        drawCircle(color = Color.White, radius = 0.026f * w, center = Offset(cx, cy))
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth().height((0.062f * wDp).dp)) {
                listOf(0f to "0时", 0.25f to "6时", 0.5f to "12时", 0.75f to "18时").forEach { (frac, lbl) ->
                    Text(
                        text = lbl,
                        fontSize = (0.03f * wDp).sp,
                        lineHeight = (0.036f * wDp).sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xD9FFFFFF),
                        maxLines = 1,
                        modifier = Modifier.offset(x = (frac * wDp + 0.015f * wDp).dp, y = (0.018f * wDp).dp),
                        style = textStyle,
                    )
                }
            }
        }
    }
}
