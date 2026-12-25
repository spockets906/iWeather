package io.github.spockets906.iweather.ui.screen

import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.spockets906.iweather.core.model.City
import io.github.spockets906.iweather.core.model.WeatherCondition
import io.github.spockets906.iweather.core.model.DailyForecast
import io.github.spockets906.iweather.core.model.HourlyForecast
import io.github.spockets906.iweather.core.model.TemperatureUnit
import io.github.spockets906.iweather.core.model.WeatherReport
import io.github.spockets906.iweather.core.weather.WeatherMath
import io.github.spockets906.iweather.ui.background.ScenePreviewDebug
import io.github.spockets906.iweather.ui.background.WeatherBackground
import io.github.spockets906.iweather.ui.component.LocalFrostedBackdrop
import io.github.spockets906.iweather.ui.component.LocalGlassContentBackdrop
import io.github.spockets906.iweather.ui.component.WeatherConditionIcon
import io.github.spockets906.iweather.ui.component.liquidGlass
import io.github.spockets906.iweather.ui.component.rememberFrostedBackdrop
import io.github.spockets906.iweather.ui.state.WeatherUiState
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun WeatherScreen(
    state: WeatherUiState,
    onOpenCities: () -> Unit,
    onLocationClick: () -> Unit,
    onSwitchToLocation: () -> City? = { null },
    onRefresh: () -> Unit,
    onToggleUnit: () -> Unit,
    onSelectCity: (City) -> Unit = {},
    onSelectWeatherSource: (io.github.spockets906.iweather.data.repository.WeatherSource) -> Unit = {},
    onSetCaiyunApiKey: (String) -> Unit = {},
    onSelectTemperatureUnit: (io.github.spockets906.iweather.core.model.TemperatureUnit) -> Unit = {},
    onSelectFontMode: (io.github.spockets906.iweather.data.local.FontMode) -> Unit = {},
    onImportFont: (android.net.Uri) -> Unit = {},
    onDeleteCustomFont: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val report = state.report
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val latestState by rememberUpdatedState(state)
    val latestOnSelectCity by rememberUpdatedState(onSelectCity)
    val latestOnSwitchToLocation by rememberUpdatedState(onSwitchToLocation)

    var displayReport by remember { mutableStateOf(state.report) }
    var displayIsCurrentLocation by remember { mutableStateOf(state.isCurrentLocation) }
    var crossfadeToken by remember { mutableIntStateOf(0) }
    var transitioning by remember { mutableStateOf(false) }
    val contentAlpha = remember { Animatable(1f) }
    val bgBlurDp = remember { Animatable(0f) }
    val transitionJobRef = remember { arrayOfNulls<Job>(1) }
    val transitionSeq = remember { intArrayOf(0) }

    LaunchedEffect(report, transitioning) {
        if (!transitioning && report != null) {
            displayReport = report
            displayIsCurrentLocation = latestState.isCurrentLocation
        }
    }

    val requestPageSwitch: (City, Boolean) -> Unit = { targetCity, toLocation ->
        val latest = latestState
        val samePage = if (toLocation) {
            latest.isCurrentLocation
        } else {
            !latest.isCurrentLocation && targetCity.id == latest.selectedCity.id
        }
        if (!samePage || transitioning) {
            transitionJobRef[0]?.cancel()
            val mySeq = ++transitionSeq[0]
            transitionJobRef[0] = scope.launch {
                transitioning = true
                try {
                    if (toLocation) {
                        latestOnSwitchToLocation()
                    } else {
                        latestOnSelectCity(targetCity)
                    }
                    coroutineScope {
                        val fadeOut = launch {
                            contentAlpha.animateTo(0f, tween(durationMillis = 150, easing = FastOutSlowInEasing))
                        }
                        bgBlurDp.animateTo(24f, tween(durationMillis = 170, easing = SmoothBlurEasing))
                        fadeOut.join()
                    }

                    val preloaded = latestState.cityReports[targetCity.id]
                        ?: latestState.report?.takeIf { it.city.id == targetCity.id }
                    val targetReport = preloaded ?: run {
                        val ready = withTimeoutOrNull(1500L) {
                            snapshotFlow { latestState.report }
                                .firstOrNull { it != null && it.city.id == targetCity.id }
                        }
                        ready ?: latestState.cityReports[targetCity.id]
                    }

                    if (targetReport != null && transitionSeq[0] == mySeq) {
                        crossfadeToken += 1
                        displayReport = targetReport
                        displayIsCurrentLocation = toLocation
                        withFrameNanos { }
                        withFrameNanos { }
                    }

                    coroutineScope {
                        launch { bgBlurDp.animateTo(0f, tween(durationMillis = 320, easing = SmoothBlurEasing)) }
                        launch {
                            delay(60L)
                            contentAlpha.animateTo(1f, tween(durationMillis = 210, easing = FastOutSlowInEasing))
                        }
                    }
                } finally {
                    if (transitionSeq[0] == mySeq) {
                        bgBlurDp.snapTo(0f)
                        contentAlpha.snapTo(1f)
                        transitioning = false
                    }
                }
            }
        }
    }

    val shownReport = displayReport ?: report
    val preview by ScenePreviewDebug.preview.collectAsStateWithLifecycle()
    val previewHour by ScenePreviewDebug.previewHour.collectAsStateWithLifecycle()
    val cleanBg by ScenePreviewDebug.cleanBg.collectAsStateWithLifecycle()
    val moonPhase by ScenePreviewDebug.moonPhase.collectAsStateWithLifecycle()
    ScenePreviewDebug.cityTimeZone.value = shownReport?.timezone
    val today = shownReport?.daily?.firstOrNull()
    val frostedBackdrop = rememberFrostedBackdrop(enabled = !cleanBg)
    WeatherBackgroundHost(
        condition = preview?.first ?: shownReport?.current?.condition,
        isDay = preview?.second ?: (shownReport?.current?.isDay ?: true),
        modifier = modifier,
        cloudCoverPercent = shownReport?.current?.cloudCoverPercent,
        windSpeedKmh = shownReport?.current?.windSpeedKmh?.toFloat(),
        precipitationMm = shownReport?.current?.precipitationMm,
        hour = previewHour,
        sunriseHour = io.github.spockets906.iweather.ui.background.engine.WSolar.parseClockHour(today?.sunrise) ?: 6f,
        sunsetHour = io.github.spockets906.iweather.ui.background.engine.WSolar.parseClockHour(today?.sunset) ?: 18f,
        timeZone = shownReport?.timezone,
        moonPhase = moonPhase,
        latitude = (shownReport?.city ?: state.selectedCity).latitude,
        longitude = (shownReport?.city ?: state.selectedCity).longitude,
        blurDp = bgBlurDp,
        crossfadeToken = crossfadeToken,
        crossfadeDurationMs = 260,
    ) {
        if (!cleanBg) {
            val glassContentBackdrop = rememberLayerBackdrop(onDraw = { drawContent() })
            CompositionLocalProvider(LocalFrostedBackdrop provides frostedBackdrop, LocalGlassContentBackdrop provides glassContentBackdrop) {
                var activeDetail by remember { mutableStateOf<DetailRoute?>(null) }
                var showSettings by rememberSaveable { mutableStateOf(false) }
                var sharedMode by rememberSaveable { mutableIntStateOf(0) }
                val density = LocalDensity.current
                val swipeThresholdPx = with(density) { 56.dp.toPx() }
                val cityPages = state.cityList
                val selectedIndex = state.cities.indexOfFirst { it.id == state.selectedCity.id }.coerceAtLeast(0)
                val cityCount = state.cities.size
                val pageCount = cityPages.size.coerceAtLeast(1)
                val currentPageIndex = when {
                    state.isCurrentLocation && state.locationCity != null -> 0
                    state.locationCity != null -> (selectedIndex + 1).coerceAtMost(pageCount - 1)
                    else -> selectedIndex.coerceAtMost(pageCount - 1)
                }
                val switchToPage: (Int) -> Unit = { page ->
                    val latest = latestState
                    val target = latest.cityList.getOrNull(page)
                    if (target != null) {
                        val toLocation = page == 0 && latest.locationCity != null
                        requestPageSwitch(target, toLocation)
                    } else if (latest.locationCity == null && page == 0) {
                        onLocationClick()
                    }
                }
                val currentSwitchToPage by rememberUpdatedState(switchToPage)

                Box(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = contentAlpha.value }
                            .layerBackdrop(glassContentBackdrop)
                            .pointerInput(activeDetail == null, showSettings, currentPageIndex, pageCount) {
                                if (activeDetail != null || showSettings) return@pointerInput
                                var dragAccum = 0f
                                detectHorizontalDragGestures(
                                    onDragStart = { dragAccum = 0f },
                                    onDragCancel = { dragAccum = 0f },
                                    onDragEnd = {
                                        if (pageCount > 1) {
                                            if (dragAccum < -swipeThresholdPx) {
                                                currentSwitchToPage((currentPageIndex + 1) % pageCount)
                                            } else if (dragAccum > swipeThresholdPx) {
                                                currentSwitchToPage((currentPageIndex - 1 + pageCount) % pageCount)
                                            }
                                        }
                                        dragAccum = 0f
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        dragAccum += dragAmount
                                        if (kotlin.math.abs(dragAccum) > 20f) change.consume()
                                    },
                                )
                            },
                    ) {
                        val ptrState = rememberPullToRefreshState()
                        PullToRefreshBox(
                            isRefreshing = state.isRefreshing,
                            onRefresh = onRefresh,
                            state = ptrState,
                            modifier = Modifier.fillMaxSize(),
                            indicator = {
                                io.github.spockets906.iweather.ui.md3e.OfficialMd3ePullToRefreshIndicator(
                                    state = ptrState,
                                    isRefreshing = state.isRefreshing,
                                    modifier = Modifier.align(Alignment.TopCenter),
                                )
                            },
                        ) {
                            val visibleReport = displayReport ?: report
                            if (visibleReport != null) {
                                key(visibleReport.city.id) {
                                    WeatherContent(
                                        report = visibleReport,
                                        unit = state.temperatureUnit,
                                        weatherSource = state.weatherSource,
                                        isMyLocation = displayIsCurrentLocation,
                                        sharedMode = sharedMode,
                                        onModeChange = { sharedMode = it },
                                        onOpenDetail = { activeDetail = it },
                                        onToggleUnit = onToggleUnit,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            } else if (state.isLoading) {
                                Box(
                                    modifier = Modifier.fillMaxSize().statusBarsPadding().padding(top = 120.dp),
                                    contentAlignment = Alignment.TopCenter,
                                ) {
                                    CircularProgressIndicator(color = Color.White)
                                }
                            } else {
                                Box(
                                    modifier = Modifier.fillMaxSize().statusBarsPadding().padding(top = 120.dp),
                                    contentAlignment = Alignment.TopCenter,
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(text = state.errorMessage ?: "暂无天气数据", color = Color.White)
                                        Spacer(Modifier.height(12.dp))
                                        Button(onClick = onRefresh) { Text("重试") }
                                    }
                                }
                            }
                        }
                        ScenePreviewDebug.PreviewBar(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(start = 16.dp, end = 16.dp, bottom = 72.dp)
                                .fillMaxWidth(),
                        )

                    var lastDetailRoute by remember { mutableStateOf<DetailRoute?>(null) }
                    if (activeDetail != null) lastDetailRoute = activeDetail
                    val isDetailVisible = activeDetail != null

                    BackHandler(enabled = isDetailVisible) { activeDetail = null }

                    AnimatedVisibility(
                        visible = isDetailVisible,
                        enter = fadeIn(animationSpec = tween(durationMillis = 320)),
                        exit = fadeOut(animationSpec = tween(durationMillis = 280)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.6f))
                                .clickable(onClick = { activeDetail = null }),
                        )
                    }

                    AnimatedVisibility(
                        visible = isDetailVisible,
                        enter = slideInVertically(
                            initialOffsetY = { fullHeight -> fullHeight },
                            animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                        ),
                        exit = slideOutVertically(
                            targetOffsetY = { fullHeight -> fullHeight },
                            animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
                        ),
                    ) {
                        val route = lastDetailRoute ?: return@AnimatedVisibility
                        val rep = displayReport ?: report ?: return@AnimatedVisibility
                        WeatherDetailHost(
                            route = route,
                            report = rep,
                            unit = state.temperatureUnit,
                            onBack = { activeDetail = null },
                            onToggleUnit = onToggleUnit,
                            onNavigate = { next ->
                                lastDetailRoute = next
                                activeDetail = next
                            },
                        )
                    }

                    BackHandler(enabled = showSettings) { showSettings = false }

                    AnimatedVisibility(
                        visible = showSettings,
                        enter = fadeIn(animationSpec = tween(durationMillis = 320)),
                        exit = fadeOut(animationSpec = tween(durationMillis = 280)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.6f))
                                .clickable(onClick = { showSettings = false }),
                        )
                    }

                    AnimatedVisibility(
                        visible = showSettings,
                        enter = slideInVertically(
                            initialOffsetY = { fullHeight -> fullHeight },
                            animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                        ),
                        exit = slideOutVertically(
                            targetOffsetY = { fullHeight -> fullHeight },
                            animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
                        ),
                    ) {
                        SettingsScreen(
                            onBack = { showSettings = false },
                            weatherSource = state.weatherSource,
                            onSelectWeatherSource = onSelectWeatherSource,
                            caiyunApiKey = state.caiyunApiKey,
                            onCaiyunApiKeyChange = onSetCaiyunApiKey,
                            fontSettings = state.fontSettings,
                            onSelectFontMode = onSelectFontMode,
                            onImportFont = onImportFont,
                            onDeleteCustomFont = onDeleteCustomFont,
                            temperatureUnit = state.temperatureUnit,
                            onSelectUnit = onSelectTemperatureUnit,
                            onRefreshWeather = onRefresh,
                        )
                    }
                    }

                    if (activeDetail == null && !showSettings) {
                        BottomFloatingBar(
                            cityCount = cityCount,
                            selectedIndex = selectedIndex,
                            isCurrentLocation = state.isCurrentLocation,
                            isLocating = state.isLocating,
                            onSelectIndex = { index ->
                                switchToPage(index + if (state.locationCity != null) 1 else 0)
                            },
                            onLocationClick = onLocationClick,
                            onOpenCities = onOpenCities,
                            onOpenSettings = { showSettings = true },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherContent(
    report: WeatherReport,
    unit: TemperatureUnit,
    weatherSource: io.github.spockets906.iweather.data.repository.WeatherSource,
    isMyLocation: Boolean,
    sharedMode: Int,
    onModeChange: (Int) -> Unit,
    onOpenDetail: (DetailRoute) -> Unit,
    onToggleUnit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val f = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
    val f2 = with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
    val f3 = if (isMyLocation) 18.dp else 0.dp
    val anchorOffsetPx = with(density) { (f + 98.dp + f3).toPx() }
    val rangePx = with(density) { 242.dp.toPx() }
    val rootWindowY = remember { floatArrayOf(0f) }
    val cardLink = remember(scrollState, anchorOffsetPx) {
        CardScrollLink(scrollState, anchorOffsetPx) { rootWindowY[0] }
    }

    Box(
        modifier = modifier.onGloballyPositioned { coords ->
            rootWindowY[0] = coords.positionInWindow().y
        },
    ) {
        HeroHeader(report, unit, isMyLocation, scrollState, rangePx, onToggleUnit)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Spacer(Modifier.height(f + f3 + 328.dp))

            AqiSummaryCard(report, cardLink, onClick = { onOpenDetail(DetailRoute.Aqi) })

            HourlyForecastCard(
                report = report,
                unit = unit,
                mode = sharedMode,
                onModeChange = onModeChange,
                scrollLink = cardLink,
                onClick = {
                    val type = modeToDetailType(sharedMode)
                    onOpenDetail(DetailRoute.Metric(type, 0))
                },
            )

            if (report.daily.isNotEmpty()) {
                TenDayForecastCard(
                    report = report,
                    unit = unit,
                    mode = sharedMode,
                    scrollLink = cardLink,
                    onRowClick = { idx -> onOpenDetail(DetailRoute.Metric(modeToDetailType(sharedMode), idx)) },
                )
            }

            WindWideCard(report, cardLink, onClick = { onOpenDetail(DetailRoute.Metric(MetricDetailType.WIND, 0)) })

            MoonWideCard(report, cardLink, onClick = { onOpenDetail(DetailRoute.Moon) })

            MetricGridCards(report, unit, cardLink, onOpenDetail)

            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(text = "${report.city.name}的天气", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = RefSecondary)
                Spacer(Modifier.height(4.dp))
                Text(text = "天气数据：${weatherSource.displayName}", fontSize = 11.sp, fontWeight = FontWeight.Normal, color = RefTertiary)
            }

            Spacer(Modifier.height(f2 + 84.dp))
        }
    }
}

private fun modeToDetailType(mode: Int): MetricDetailType = when (mode) {
    1 -> MetricDetailType.PRECIP
    2 -> MetricDetailType.WIND
    else -> MetricDetailType.CONDITIONS
}

// ---------------- Hero ----------------

@Composable
private fun HeroHeader(
    report: WeatherReport,
    unit: TemperatureUnit,
    isMyLocation: Boolean,
    scrollState: ScrollState,
    rangePx: Float,
    onToggleUnit: () -> Unit,
) {
    val tempC = report.current.temperature
    val feelsC = report.current.apparentTemperature
    val tempStr = unit.format(tempC)
    val showFeels = feelsC != null && abs(unit.convert(feelsC).roundToInt() - unit.convert(tempC).roundToInt()) >= 3
    val conditionDesc = if (showFeels) "体感温度：${unit.format(feelsC)}" else report.current.condition.label
    val maxTempStr = unit.format(report.daily.firstOrNull()?.maxTemp)
    val minTempStr = unit.format(report.daily.firstOrNull()?.minTemp)
    val shiftPx = with(LocalDensity.current) { 36.dp.toPx() }

    fun progress(): Float = (scrollState.value.toFloat() / maxOf(1f, rangePx)).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 52.dp + with(LocalDensity.current) { WindowInsets.statusBars.getTop(density = this).toDp() })
            .graphicsLayer {
                translationY = -progress() * shiftPx
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (isMyLocation) {
            Box(modifier = Modifier.height(18.dp), contentAlignment = Alignment.Center) {
                Text("我的位置", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
        }
        Box(modifier = Modifier.height(44.dp), contentAlignment = Alignment.Center) {
            Text(
                report.city.name,
                fontSize = 34.sp,
                fontWeight = FontWeight.Normal,
                color = Color.White,
                style = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                modifier = Modifier.offset(y = (-5.5).dp),
            )
        }

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier.graphicsLayer {
                    alpha = (1f - progress() / 0.42f).coerceIn(0f, 1f)
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier.height(112.dp).clickable(onClick = onToggleUnit),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tempStr,
                        fontSize = 102.sp,
                        lineHeight = 110.sp,
                        fontWeight = FontWeight(140),
                        color = Color.White,
                        modifier = Modifier.offset(x = 4.dp),
                    )
                }
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .graphicsLayer { alpha = (1f - progress() / 0.22f).coerceIn(0f, 1f) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HeroHighLow(label = "最高", value = maxTempStr)
                    Spacer(Modifier.width(16.dp))
                    HeroHighLow(label = "最低", value = minTempStr)
                }
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .graphicsLayer { alpha = (1f - progress() / 0.12f).coerceIn(0f, 1f) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = conditionDesc,
                        fontSize = 20.sp,
                        fontWeight = FontWeight(600),
                        color = Color.White,
                    )
                }
            }

            Text(
                text = "$tempStr | $conditionDesc",
                fontSize = 19.sp,
                fontWeight = FontWeight(500),
                color = Color.White,
                maxLines = 1,
                style = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                modifier = Modifier.graphicsLayer {
                    alpha = ((progress() - 0.72f) / 0.28f).coerceIn(0f, 1f)
                },
            )
        }
    }
}

@Composable
private fun HeroHighLow(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label.take(1), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White, lineHeight = (13f * 1.05f).sp)
            Text(label.drop(1).take(1), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White, lineHeight = (13f * 1.05f).sp)
        }
        Spacer(Modifier.width(3.dp))
        Text(value, fontSize = 36.sp, fontWeight = FontWeight.Light, color = Color.White)
    }
}

// ---------------- AQI Card ----------------

@Composable
private fun AqiSummaryCard(report: WeatherReport, scrollLink: CardScrollLink, onClick: () -> Unit) {
    val aq = report.airQuality
    AtmosCard(
        modifier = Modifier.fillMaxWidth().then(if (aq != null) Modifier.clickable(onClick = onClick) else Modifier),
        tintColor = Color(0x1C000000),
        borderColor = Color.Transparent,
        scrollLink = scrollLink,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = if (aq != null) "${aq.aqi} - ${aq.levelLabel}" else "空气质量获取中…",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Spacer(Modifier.height(12.dp))
            AqiScaleBar(aq?.aqi?.toFloat() ?: 0f, modifier = Modifier.fillMaxWidth().height(10.dp))
            Spacer(Modifier.height(10.dp))
            val summary = if (aq != null) {
                buildString {
                    append("当前 AQI (CN) 为 ${aq.aqi}。")
                    if (aq.primaryPollutant != null) append("首要污染物为 ${aq.primaryPollutant}。")
                }
            } else {
                "正在获取空气质量数据，稍后自动显示。"
            }
            Text(
                text = summary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
                color = Color.White,
            )
        }
    }
}

// ---------------- Hourly Card ----------------

private class HourlySlot(
    val label: String,
    val hour: HourlyForecast?,
    val specialLabel: String?,
    val specialKind: Int, // 0 none, 1 sunrise, 2 sunset
    val isDay: Boolean,
    val condition: io.github.spockets906.iweather.core.model.WeatherCondition,
    val epochMs: Long,
)

@Composable
private fun HourlyForecastCard(
    report: WeatherReport,
    unit: TemperatureUnit,
    mode: Int,
    onModeChange: (Int) -> Unit,
    scrollLink: CardScrollLink,
    onClick: () -> Unit,
) {
    val tz = report.timezone
    val slots = remember(report.hourly, report.daily, tz) {
        val out = ArrayList<HourlySlot>()
        report.hourly.forEach { h ->
            val epoch = runCatching { LocalDateTime.parse(h.time).atZone(ZoneId.of(tz)).toInstant().toEpochMilli() }.getOrDefault(Long.MAX_VALUE)
            val lbl = if (h.label.endsWith("时") && h.label.dropLast(1).all { it.isDigit() }) "${h.label.dropLast(1)}:00" else h.label
            out.add(HourlySlot(lbl, h, null, 0, h.isDay, h.condition, epoch))
        }
        val firstEpoch = report.hourly.firstOrNull()?.let { runCatching { LocalDateTime.parse(it.time).atZone(ZoneId.of(tz)).toInstant().toEpochMilli() }.getOrNull() }
        val lastEpoch = report.hourly.lastOrNull()?.let { runCatching { LocalDateTime.parse(it.time).atZone(ZoneId.of(tz)).toInstant().toEpochMilli() }.getOrNull() }
        if (firstEpoch != null && lastEpoch != null) {
            report.daily.forEach { d ->
                val date = runCatching { LocalDate.parse(d.date) }.getOrNull() ?: return@forEach
                val srMs = WeatherMath.clockToEpoch(date, d.sunrise, tz)
                val ssMs = WeatherMath.clockToEpoch(date, d.sunset, tz)
                if (srMs != null && srMs in firstEpoch..lastEpoch) {
                    out.add(HourlySlot(WeatherMath.clockMillisToLocal(srMs, tz), null, "日出", 1, true, report.current.condition, srMs))
                }
                if (ssMs != null && ssMs in firstEpoch..lastEpoch) {
                    out.add(HourlySlot(WeatherMath.clockMillisToLocal(ssMs, tz), null, "日落", 2, false, report.current.condition, ssMs))
                }
            }
        }
        out.sortedBy { it.epochMs }
    }

    AtmosCard(
        modifier = Modifier.fillMaxWidth(),
        scrollLink = scrollLink,
        header = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClick)
                    .padding(start = 16.dp, top = 14.dp, end = 12.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = when (mode) { 1 -> "降水"; 2 -> "风"; else -> "天气状况" },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = when (mode) {
                            1 -> "强度 · 降雨概率"
                            2 -> "风速（级）· 阵风"
                            else -> if (unit == TemperatureUnit.FAHRENHEIT) "气温 (°F)" else "气温 (°C)"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                        color = Color(0xE0FFFFFF),
                    )
                }

                HourlyModeToggle(
                    mode = mode,
                    onModeChange = onModeChange,
                    condition = report.current.condition,
                    isDay = report.current.isDay,
                )
            }
        },
    ) {
        if (mode == 1 || mode == 2) {
            HourlyMetricBody(
                slots = slots,
                mode = mode,
                onClick = onClick,
                currentWindSpeed = report.current.windSpeedKmh,
                currentGust = report.current.windGustKmh,
            )
        } else {
            LazyRow(
                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 12.dp),
            ) {
                items(slots.size) { i ->
                    val slot = slots[i]
                    Column(
                        modifier = Modifier.width(58.dp).clickable(onClick = onClick),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(slot.label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
                        Spacer(Modifier.height(10.dp))
                        Box(modifier = Modifier.width(58.dp).height(48.dp), contentAlignment = Alignment.Center) {
                            val prob = slot.hour?.precipitationProbability
                            val showProb = slot.specialLabel == null && prob != null && prob >= 20 && (slot.isDay || prob >= 40)
                            when {
                                slot.specialLabel != null -> {
                                    SunEventIcon(isSunset = slot.specialKind == 2, modifier = Modifier.size(32.dp))
                                }
                                showProb -> {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        WeatherConditionIcon(slot.condition, slot.isDay, modifier = Modifier.size(28.dp))
                                        Text(
                                            "$prob%",
                                            fontSize = 12.sp,
                                            lineHeight = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF3CD3FE),
                                            maxLines = 1,
                                        )
                                    }
                                }
                                else -> {
                                    WeatherConditionIcon(slot.condition, slot.isDay, modifier = Modifier.size(32.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        if (slot.specialLabel != null) {
                            Text(slot.specialLabel, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = Color.White)
                        } else {
                            Text(unit.format(slot.hour?.temperature), fontSize = 18.sp, fontWeight = FontWeight.Medium, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HourlyMetricBody(
    slots: List<HourlySlot>,
    mode: Int,
    onClick: () -> Unit,
    currentWindSpeed: Double?,
    currentGust: Double?,
) {
    val scrollState = rememberScrollState()
    val windAreaStops = arrayOf(
        0.0f to Color(0x737F9524),
        0.045f to Color(0x737B9224),
        0.131f to Color(0x7362912C),
        0.174f to Color(0x734F9335),
        0.367f to Color(0x73148040),
        0.56f to Color(0x7303825D),
        0.775f to Color(0x73018482),
        0.968f to Color(0x73167E92),
        1.0f to Color(0x7321899D),
    )
    Box(modifier = Modifier.fillMaxWidth()) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val d = 1.dp.toPx()
            if (mode == 1) {
                val y = 88.dp.toPx()
                val dash = 2.2.dp.toPx()
                drawLine(
                    color = Color(0x62FFFFFF),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = d,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)),
                )
            } else {
                val sx = scrollState.value.toFloat()
                val col0Center = 24.dp.toPx()
                val pitch = 58.dp.toPx()
                val dashOn = 5.dp.toPx()
                val dashOff = 4.dp.toPx()

                val hourWinds = arrayOfNulls<Double>(slots.size)
                val hourGusts = arrayOfNulls<Double>(slots.size)
                for (idx in slots.indices) {
                    val h = slots[idx].hour
                    hourWinds[idx] = h?.windSpeedKmh
                    hourGusts[idx] = h?.windGustKmh
                }

                val allWindVals = hourWinds.filterNotNull()
                val allGustVals = hourGusts.filterNotNull()
                val maxScale = max(20.0, max(allWindVals.maxOrNull() ?: 0.0, allGustVals.maxOrNull() ?: 0.0))
                val baseY = size.height - 20.dp.toPx()
                val amp = 17.5.dp.toPx()
                fun yOf(v: Double) = baseY - (v / maxScale).toFloat() * amp

                fun buildRuns(values: Array<Double?>): List<Triple<List<Float>, List<Float>, List<Float>>> {
                    val runs = ArrayList<Triple<List<Float>, List<Float>, List<Float>>>()
                    var xs = ArrayList<Float>()
                    var ys = ArrayList<Float>()
                    var ws = ArrayList<Float>()
                    fun flush() {
                        if (xs.size >= 2) runs.add(Triple(ArrayList(xs), ArrayList(ys), ArrayList(ws)))
                        xs = ArrayList(); ys = ArrayList(); ws = ArrayList()
                    }
                    for (idx in slots.indices) {
                        val v = values[idx]
                        if (v == null) {
                            // 仅在日出日落插入位（非整点数据槽）跨接相邻真实点，真实缺测小时处断开
                            if (slots[idx].hour != null) flush()
                            continue
                        }
                        val x = col0Center + pitch * idx - sx
                        xs.add(x); ys.add(yOf(v)); ws.add(v.toFloat())
                    }
                    flush()
                    return runs
                }

                for (run in buildRuns(hourGusts)) {
                    val (rx, ry) = run
                    if (rx.size < 2) continue
                    val areaPath = smoothCurvePath(rx, ry).apply {
                        lineTo(rx.last(), size.height)
                        lineTo(rx.first(), size.height)
                        close()
                    }
                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            colorStops = windAreaStops,
                            startY = size.height - 31.dp.toPx(),
                            endY = size.height,
                        ),
                    )
                }

                var i = 0
                while (true) {
                    val x = col0Center + pitch * i + 29.dp.toPx() - sx
                    if (x > size.width) break
                    if (x >= 0f) {
                        drawLine(
                            color = Color(0x4DFFFFFF),
                            start = Offset(x, 0.5.dp.toPx()),
                            end = Offset(x, size.height),
                            strokeWidth = d,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashOn, dashOff)),
                        )
                    }
                    i++
                }

                for (run in buildRuns(hourWinds)) {
                    val (xs, ys, ws) = run
                    if (xs.size < 2) continue
                    val linePath = smoothCurvePath(xs, ys)
                    val startX = xs.first()
                    val endX = xs.last().coerceAtLeast(startX + 1f)
                    val stops = Array(xs.size) { k ->
                        ((xs[k] - startX) / (endX - startX)).coerceIn(0f, 1f) to windCurveColor(ws[k])
                    }
                    drawPath(
                        path = linePath,
                        brush = Brush.horizontalGradient(colorStops = stops, startX = startX, endX = endX),
                        style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }

                val firstW = hourWinds.firstOrNull()
                if (firstW != null) {
                    val dotX = col0Center + 2.8.dp.toPx() - sx
                    val dotY = yOf(firstW)
                    drawCircle(Color(0xFF1C1C1E), radius = 4.5.dp.toPx(), center = Offset(dotX, dotY))
                    drawCircle(Color.White, radius = 2.2.dp.toPx(), center = Offset(dotX, dotY))
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .offset(x = (-5).dp)
                .padding(top = 6.dp, bottom = 12.dp),
        ) {
            slots.forEach { slot ->
                Column(
                    modifier = Modifier.width(58.dp).clickable(onClick = onClick),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(slot.label, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
                    Spacer(Modifier.height(8.dp))
                    if (mode == 1) {
                        Box(modifier = Modifier.width(30.dp).height(48.dp), contentAlignment = Alignment.Center) {
                            if (slot.specialLabel != null) {
                                SunEventIcon(isSunset = slot.specialKind == 2, modifier = Modifier.size(28.dp))
                            } else {
                                MacPrecipBar(
                                    fraction = run {
                                        val mm = slot.hour?.precipitationMm
                                        if (mm == null || mm <= 0.0) 0f else sqrt(mm / 8.0).toFloat().coerceIn(0.12f, 1f)
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        if (slot.specialLabel != null) {
                            Text(slot.specialLabel, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
                        } else {
                            val p = slot.hour?.precipitationProbability
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (p != null) {
                                    Icon(Icons.Filled.WaterDrop, contentDescription = null, tint = Color(0xFF3CD3FE), modifier = Modifier.size(11.dp))
                                    Spacer(Modifier.width(2.dp))
                                }
                                Text(if (p != null) "$p%" else "--", fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
                            }
                        }
                    } else {
                        Box(modifier = Modifier.width(58.dp).height(53.dp), contentAlignment = Alignment.Center) {
                            if (slot.specialLabel != null) {
                                SunEventIcon(isSunset = slot.specialKind == 2, modifier = Modifier.offset(y = 4.5.dp).size(28.dp))
                            } else {
                                val lvl = WeatherMath.beaufort(slot.hour?.windSpeedKmh)
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.offset(y = 4.5.dp),
                                ) {
                                    Text(lvl?.toString() ?: "--", fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                    if (lvl != null) {
                                        Text("级", fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium, color = Color.White, modifier = Modifier.offset(y = (-5).dp))
                                    }
                                }
                            }
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(22.dp))
                    }
                }
            }
        }
    }
}

private fun smoothCurvePath(xs: List<Float>, ys: List<Float>): Path {
    val p = Path()
    if (xs.isEmpty()) return p
    p.moveTo(xs[0], ys[0])
    for (i in 0 until xs.size - 1) {
        val x0 = xs[i]
        val y0 = ys[i]
        val x1 = xs[i + 1]
        val y1 = ys[i + 1]
        val prevX = if (i > 0) xs[i - 1] else x0
        val prevY = if (i > 0) ys[i - 1] else y0
        val nextX = if (i + 2 < xs.size) xs[i + 2] else x1
        val nextY = if (i + 2 < xs.size) ys[i + 2] else y1
        p.cubicTo(
            x0 + (x1 - prevX) / 6f,
            y0 + (y1 - prevY) / 6f,
            x1 - (nextX - x0) / 6f,
            y1 - (nextY - y0) / 6f,
            x1,
            y1,
        )
    }
    return p
}

private fun interpY(xs: List<Float>, ys: List<Float>, x: Float): Float {
    if (xs.size < 2) return ys.firstOrNull() ?: 0f
    for (i in 0 until xs.size - 1) {
        if (x <= xs[i + 1]) {
            val span = (xs[i + 1] - xs[i]).takeIf { it != 0f } ?: 1f
            val t = ((x - xs[i]) / span).coerceIn(0f, 1f)
            return ys[i] + (ys[i + 1] - ys[i]) * t
        }
    }
    return ys.last()
}

private fun windCurveColor(kmh: Float): Color {
    val stops = listOf(
        0.0 to Color(0xFF05BE9B),
        4.0 to Color(0xFF1AC2B8),
        8.0 to Color(0xFF23BAD1),
        14.0 to Color(0xFF28B4E4),
        24.0 to Color(0xFF2E9CF4),
        38.0 to Color(0xFF0A84FF),
        55.0 to Color(0xFF5E5CE6),
        75.0 to Color(0xFFBF5AF2),
    )
    val v = kmh.toDouble().coerceIn(0.0, 75.0)
    for (i in 1 until stops.size) {
        val (x1, c1) = stops[i]
        if (v <= x1) {
            val (x0, c0) = stops[i - 1]
            return lerp(c0, c1, ((v - x0) / (x1 - x0)).toFloat())
        }
    }
    return stops.last().second
}

@Composable
private fun MacPrecipBar(fraction: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val r = 5.dp.toPx()
        val cr = CornerRadius(r)
        drawRoundRect(Color(0x1FFFFFFF), size = size, cornerRadius = cr)
        if (fraction > 0f) {
            val bh = size.height * fraction
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF48B3F7), Color(0xFF3DCFFD)),
                    startY = size.height - bh,
                    endY = size.height,
                ),
                topLeft = Offset(0f, size.height - bh),
                size = Size(size.width, bh),
                cornerRadius = cr,
            )
        }
        val sw = 1.dp.toPx()
        val dash = 1.7.dp.toPx()
        val effect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))
        listOf(size.height / 3f, size.height * 2f / 3f).forEach { y ->
            drawLine(
                color = Color(0x6EFFFFFF),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = sw,
                pathEffect = effect,
            )
        }
    }
}

@Composable
private fun HourlyModeToggle(
    mode: Int,
    onModeChange: (Int) -> Unit,
    condition: io.github.spockets906.iweather.core.model.WeatherCondition,
    isDay: Boolean,
) {
    val pillX by animateDpAsState(
        targetValue = (2 + mode * 37).dp,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "modePill",
    )
    val iconTint = Color(0xDBFFFFFF)
    val capsule = RoundedCornerShape(percent = 50)

    Box(
        modifier = Modifier
            .width(111.dp)
            .height(32.dp)
            .clip(capsule)
            .background(Color.White.copy(alpha = 0.05f)),
    ) {
        Box(
            modifier = Modifier
                .offset(x = pillX, y = 2.dp)
                .width(33.dp)
                .height(28.dp)
                .clip(capsule)
                .background(Color.White.copy(alpha = 0.28f)),
        )
        Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            for (index in 0..2) {
                Box(
                    modifier = Modifier
                        .width(37.dp)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onModeChange(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    when (index) {
                        0 -> WeatherConditionIcon(
                            condition = condition,
                            isDay = isDay,
                            modifier = Modifier.size(20.dp),
                            colorFilter = ColorFilter.tint(iconTint),
                        )
                        1 -> Icon(
                            Icons.Filled.WaterDrop,
                            contentDescription = "降水模式",
                            tint = iconTint,
                            modifier = Modifier.size(17.dp),
                        )
                        else -> Icon(
                            Icons.Filled.Air,
                            contentDescription = "风模式",
                            tint = iconTint,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SunEventIcon(isSunset: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = minOf(size.width / 43f, size.height / 34.5f)
        fun pt(lx: Float, ly: Float) = Offset(size.width / 2f + lx * s, size.height / 2f + (ly + 12.15f) * s)
        val yellow = Color(0xFFFFCC00)
        val strokeW = 2.4f * s

        val sunCy = -4.5f
        drawCircle(yellow, radius = 7.5f * s, center = pt(0f, sunCy))

        drawLine(yellow, pt(-9.5f, sunCy), pt(-12.5f, sunCy), strokeWidth = strokeW, cap = StrokeCap.Round)
        drawLine(yellow, pt(9.5f, sunCy), pt(12.5f, sunCy), strokeWidth = strokeW, cap = StrokeCap.Round)
        drawLine(yellow, pt(-6.8f, sunCy - 6.8f), pt(-8.9f, sunCy - 8.9f), strokeWidth = strokeW, cap = StrokeCap.Round)
        drawLine(yellow, pt(6.8f, sunCy - 6.8f), pt(8.9f, sunCy - 8.9f), strokeWidth = strokeW, cap = StrokeCap.Round)

        drawLine(Color.White, pt(-19.5f, 3f), pt(19.5f, 3f), strokeWidth = strokeW, cap = StrokeCap.Round)

        val tipY = if (isSunset) -14.4f else -22.4f
        val tailY = if (isSunset) -23.4f else -14.4f
        val wingY = if (isSunset) -19.4f else -18.4f
        drawLine(Color.White, pt(0f, tailY), pt(0f, tipY), strokeWidth = strokeW, cap = StrokeCap.Round)
        drawLine(Color.White, pt(-4.4f, wingY), pt(0f, tipY), strokeWidth = strokeW, cap = StrokeCap.Round)
        drawLine(Color.White, pt(4.4f, wingY), pt(0f, tipY), strokeWidth = strokeW, cap = StrokeCap.Round)
    }
}

// ---------------- 10-day Card ----------------

@Composable
private fun TenDayForecastCard(
    report: WeatherReport,
    unit: TemperatureUnit,
    mode: Int,
    scrollLink: CardScrollLink,
    onRowClick: (Int) -> Unit,
) {
    val daily = report.daily.take(10)
    if (daily.isEmpty()) return
    val globalMin = daily.mapNotNull { it.minTemp }.minOrNull() ?: 0.0
    val globalMax = daily.mapNotNull { it.maxTemp }.maxOrNull() ?: globalMin
    val span = (globalMax - globalMin).coerceAtLeast(1.0)

    AtmosCard(
        modifier = Modifier.fillMaxWidth(),
        scrollLink = scrollLink,
        header = {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = RefSecondary, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(6.dp))
                Text("10 日天气预报", fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, color = RefSecondary)
            }
            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(0.5.dp).background(HairlineColor))
        },
    ) {
        daily.forEachIndexed { index, day ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (mode != 0) 46.5.dp else 50.dp)
                    .clickable { onRowClick(index) }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (mode == 0) {
                    Text(day.dayLabel, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color.White, modifier = Modifier.width(53.dp))
                    Box(modifier = Modifier.width(40.dp), contentAlignment = Alignment.Center) {
                        val maxProb = day.precipitationProbabilityMax
                        if (maxProb != null && maxProb >= 20) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                WeatherConditionIcon(day.condition, true, modifier = Modifier.size(23.dp))
                                Text(
                                    "${maxProb}%",
                                    fontSize = 12.sp,
                                    lineHeight = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF3CD3FE),
                                )
                            }
                        } else {
                            WeatherConditionIcon(day.condition, true, modifier = Modifier.size(26.dp))
                        }
                    }
                    Text(
                        unit.format(day.minTemp),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = RefTertiary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(46.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    TempRangeBar(
                        minT = day.minTemp,
                        maxT = day.maxTemp,
                        globalMin = globalMin,
                        span = span,
                        currentTemp = if (index == 0) report.current.temperature else null,
                        modifier = Modifier.weight(1f).height(6.5.dp),
                    )
                    Text(
                        unit.format(day.maxTemp),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(36.dp),
                    )
                } else if (mode == 1) {
                    val dayHours = report.allHourly.filter { it.time.startsWith(day.date) }
                    val bucketMm = DoubleArray(12)
                    val bucketSet = BooleanArray(12)
                    dayHours.forEach { h ->
                        val mm = h.precipitationMm ?: return@forEach
                        val hr = h.time.substringAfter('T').take(2).toIntOrNull() ?: 0
                        val k = (hr / 2).coerceIn(0, 11)
                        bucketMm[k] += mm
                        bucketSet[k] = true
                    }
                    val hasRain = (day.precipitationSumMm ?: 0.0) >= 0.05
                    val hasProb = (day.precipitationProbabilityMax ?: 0) > 0
                    Text(
                        day.dayLabel,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.width(50.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    Canvas(modifier = Modifier.width(105.dp).height(24.dp)) {
                        val bw = 6.dp.toPx()
                        val pitch = 9.dp.toPx()
                        val radius = CornerRadius(2.dp.toPx())
                        for (k in 0 until 12) {
                            val left = k * pitch
                            drawRoundRect(
                                color = if (k in 4..7) Color(0xFF728295) else Color(0xFF495A6D),
                                topLeft = Offset(left, 0f),
                                size = Size(bw, size.height),
                                cornerRadius = radius,
                            )
                            val mm = bucketMm[k]
                            if (bucketSet[k] && mm >= 0.03) {
                                val bh = (5.5 + kotlin.math.sqrt(mm / 2.5).coerceAtMost(1.0) * 18.5)
                                    .dp.toPx().coerceAtMost(size.height)
                                drawRoundRect(
                                    color = Color(0xFF3CD3FE).copy(alpha = 0.88f),
                                    topLeft = Offset(left, size.height - bh),
                                    size = Size(bw, bh),
                                    cornerRadius = radius,
                                )
                            }
                        }
                        if (index == 0) {
                            val nowHour = java.time.ZonedDateTime.now(ZoneId.of(report.timezone)).hour
                            val capK = (nowHour / 2).coerceIn(0, 11)
                            val capW = 7.dp.toPx()
                            val capH = 21.dp.toPx()
                            drawRoundRect(
                                color = Color.White,
                                topLeft = Offset(capK * pitch + (bw - capW) / 2f, (size.height - capH) / 2f),
                                size = Size(capW, capH),
                                cornerRadius = CornerRadius(capW / 2f),
                                style = Stroke(width = 1.1.dp.toPx()),
                            )
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        day.precipitationSumMm?.let { "${WeatherMath.precipText(it)}mm" } ?: "--",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (hasRain) Color.White else Color(0x8CFFFFFF),
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.width(64.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    Row(
                        modifier = Modifier.width(58.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (hasProb) {
                            Icon(
                                Icons.Filled.WaterDrop,
                                contentDescription = null,
                                tint = Color(0xFF3CD3FE),
                                modifier = Modifier.size(11.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                        }
                        Text(
                            day.precipitationProbabilityMax?.let { "$it%" } ?: "--",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (hasProb) Color(0xFFE5E9EC) else Color(0x99FFFFFF),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                } else {
                    val dayHours = report.allHourly.filter { it.time.startsWith(day.date) }
                    val levels = dayHours.mapNotNull { WeatherMath.beaufort(it.windSpeedKmh) }
                    val minL = levels.minOrNull()
                    val maxL = levels.maxOrNull() ?: WeatherMath.beaufort(day.windSpeedMaxKmh)
                    Text(day.dayLabel, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color.White, modifier = Modifier.width(53.dp))
                    Spacer(Modifier.weight(1f))
                    WindTrackSpark(
                        hours = dayHours,
                        isToday = index == 0,
                        nowHour = java.time.ZonedDateTime.now(ZoneId.of(report.timezone)).hour,
                        modifier = Modifier.width(102.dp).height(24.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = Color.White)) {
                                append(if (minL != null && maxL != null) "$minL - $maxL" else "--")
                            }
                            if (minL != null && maxL != null) {
                                append(" ")
                                withStyle(SpanStyle(color = Color(0xFF94A9C0))) {
                                    append("级")
                                }
                            }
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.width(64.dp),
                    )
                }
            }
            if (index < daily.size - 1) {
                Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(0.5.dp).background(HairlineColor))
            }
        }
    }
}

private const val MacTempSMin = -0.15f
private const val MacTempSMax = 1.8f

private val MacTempColorStops: Array<Pair<Float, Color>> = run {
    val raw = listOf(
        -0.15f to Color(0xFF55C4FB),
        -0.053f to Color(0xFF59C8FA),
        0.0f to Color(0xFF5AC9F8),
        0.092f to Color(0xFF5CCAF3),
        0.19f to Color(0xFF5ECCEA),
        0.286f to Color(0xFF60CFE2),
        0.383f to Color(0xFF63D1DA),
        0.48f to Color(0xFF64D3D4),
        0.529f to Color(0xFF65D3D1),
        0.577f to Color(0xFF67D4CF),
        0.626f to Color(0xFF72D4C9),
        0.674f to Color(0xFF7DD4C2),
        0.723f to Color(0xFF88D4BC),
        0.771f to Color(0xFF92D4B5),
        0.82f to Color(0xFF96D4B2),
        1.05f to Color(0xFFE1DC6E),
        1.3f to Color(0xFFF8D052),
        1.55f to Color(0xFFFC9846),
        1.8f to Color(0xFFF25442),
    )
    val d = MacTempSMax - MacTempSMin
    raw.map { ((it.first - MacTempSMin) / d) to it.second }.toTypedArray()
}

@Composable
private fun TempRangeBar(minT: Double?, maxT: Double?, globalMin: Double, span: Double, currentTemp: Double?, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val h = size.height
        val r = h / 2f
        val cy = h / 2f
        drawRoundRect(color = Color.Black.copy(alpha = 0.08f), size = size, cornerRadius = CornerRadius(r))
        if (minT == null || maxT == null) return@Canvas

        val f0 = ((minT - globalMin) / span).toFloat().coerceIn(0f, 1f)
        val f1 = ((maxT - globalMin) / span).toFloat().coerceIn(f0, 1f)
        val barW = (size.width * (f1 - f0)).coerceAtLeast(h).coerceAtMost(size.width)
        val bx0 = (size.width * f0).coerceIn(0f, size.width - barW)

        val globalMax = globalMin + span
        val warmShift = (((globalMax - 13.0).toFloat() * 0.06f).coerceIn(0f, 1.2f))
        val p0 = f0 - 0.039f + warmShift * 0.5f
        val p1 = f1 - 0.223f + warmShift
        val spanS = (p1 - p0).coerceAtLeast(0.05f)
        val d = MacTempSMax - MacTempSMin
        val gx0 = bx0 - barW * (p0 - MacTempSMin) / spanS
        val gx1 = gx0 + barW * d / spanS
        val brush = Brush.horizontalGradient(colorStops = MacTempColorStops, startX = gx0, endX = gx1)

        val barPath = Path().apply {
            addRoundRect(RoundRect(left = bx0, top = 0f, right = bx0 + barW, bottom = h, cornerRadius = CornerRadius(r)))
        }

        if (currentTemp != null) {
            val dotX = (size.width * ((currentTemp - globalMin) / span).toFloat()).coerceIn(0f, size.width)
            val cutoutR = 6.2.dp.toPx()
            val cutout = Path().apply {
                addOval(Rect(center = Offset(dotX, cy), radius = cutoutR))
            }
            barPath.op(barPath, cutout, PathOperation.Difference)
            drawPath(barPath, brush = brush)
            drawCircle(color = Color.White, radius = 3.dp.toPx(), center = Offset(dotX, cy))
        } else {
            drawPath(barPath, brush = brush)
        }
    }
}

private fun windSmoothPath(pts: List<Offset>): Path {
    val p = Path()
    if (pts.isEmpty()) return p
    p.moveTo(pts.first().x, pts.first().y)
    for (i in 0 until pts.size - 1) {
        val a = pts[i]
        val b = pts[i + 1]
        p.quadraticBezierTo(a.x, a.y, (a.x + b.x) / 2f, (a.y + b.y) / 2f)
    }
    if (pts.size > 1) p.lineTo(pts.last().x, pts.last().y)
    return p
}

@Composable
private fun WindTrackSpark(
    hours: List<HourlyForecast>,
    isToday: Boolean,
    nowHour: Int,
    modifier: Modifier = Modifier,
) {
    val levels = hours.map { WeatherMath.beaufort(it.windSpeedKmh) }
    Canvas(modifier = modifier) {
        val bandW = size.width / 3f
        drawRect(color = Color(0x14000000), topLeft = Offset.Zero, size = Size(bandW, size.height))
        drawRect(color = Color(0x15FFFFFF), topLeft = Offset(bandW, 0f), size = Size(bandW, size.height))
        drawRect(
            color = Color(0x14000000),
            topLeft = Offset(bandW * 2f, 0f),
            size = Size(size.width - bandW * 2f, size.height),
        )

        val nonNullLevels = levels.filterNotNull()
        if (nonNullLevels.size < 2) return@Canvas
        val minV = nonNullLevels.minOrNull() ?: 0
        val maxV = nonNullLevels.maxOrNull() ?: (minV + 1)
        val span = (maxV - minV).coerceAtLeast(2).toFloat()
        val lowY = size.height - 6.5.dp.toPx()
        val amp = 8.dp.toPx()
        val pts = hours.take(24).mapIndexedNotNull { idx, h ->
            val lvl = levels.getOrNull(idx) ?: return@mapIndexedNotNull null
            val hr = (h.time.substringAfter('T').take(2).toIntOrNull() ?: idx).coerceIn(0, 23)
            val norm = ((lvl - minV) / span).coerceIn(0f, 1f)
            Offset(size.width * hr / 23f, lowY - norm * amp)
        }.sortedBy { it.x }
        if (pts.size < 2) return@Canvas

        val lineStyle = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val cyan = Color(0xFF16C3CA)

        val topPts = pts.map { p ->
            val norm = ((lowY - p.y) / amp).coerceIn(0f, 1f)
            Offset(p.x, p.y - (6.5.dp.toPx() + norm * 2.dp.toPx()))
        }
        val ribbon = Path()
        ribbon.moveTo(topPts.first().x, topPts.first().y)
        for (i in 0 until topPts.size - 1) {
            val a = topPts[i]
            val b = topPts[i + 1]
            ribbon.quadraticBezierTo(a.x, a.y, (a.x + b.x) / 2f, (a.y + b.y) / 2f)
        }
        ribbon.lineTo(topPts.last().x, topPts.last().y)
        for (i in pts.indices.reversed()) ribbon.lineTo(pts[i].x, pts[i].y)
        ribbon.close()
        val topMinY = topPts.minOf { it.y }
        val lineMaxY = pts.maxOf { it.y }
        drawPath(
            path = ribbon,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0x4073BE19), Color(0x4D00AA82)),
                startY = topMinY,
                endY = lineMaxY,
            ),
        )

        if (isToday) {
            val dotX = (size.width * ((nowHour + 0.5f) / 24f)).coerceIn(0f, size.width)
            var dotY = pts.first().y
            for (i in 0 until pts.size - 1) {
                val a = pts[i]
                val b = pts[i + 1]
                if (dotX in a.x..b.x) {
                    val t = if (b.x == a.x) 0f else (dotX - a.x) / (b.x - a.x)
                    dotY = a.y + (b.y - a.y) * t
                    break
                }
            }
            val dot = Offset(dotX, dotY)
            val pastPts = pts.filter { it.x < dotX } + dot
            val futPts = listOf(dot) + pts.filter { it.x > dotX }
            drawPath(
                path = windSmoothPath(pastPts),
                color = cyan,
                style = Stroke(
                    width = lineStyle.width,
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.5.dp.toPx(), 4.dp.toPx()), 0f),
                ),
            )
            drawPath(path = windSmoothPath(futPts), color = cyan, style = lineStyle)
            drawCircle(color = Color.White, radius = 3.2.dp.toPx(), center = dot)
        } else {
            drawPath(path = windSmoothPath(pts), color = cyan, style = lineStyle)
        }
    }
}

// ---------------- Wide Cards: Wind, Moon ----------------

@Composable
private fun WindWideCard(report: WeatherReport, scrollLink: CardScrollLink, onClick: () -> Unit) {
    val level = WeatherMath.beaufort(report.current.windSpeedKmh)
    AtmosCard(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        scrollLink = scrollLink,
        header = { AtmosCardHeader(title = "风", icon = Icons.Filled.Air) },
    ) {
        val gustMs = report.current.windGustKmh?.div(3.6)?.roundToInt()
        val dirDeg = report.current.windDirectionDeg
        val dir16Names = listOf(
            "北", "北东北", "东北", "东东北", "东", "东东南", "东南", "南东南",
            "南", "南西南", "西南", "西西南", "西", "西西北", "西北", "北西北",
        )
        val dir16 = dirDeg?.let { dir16Names[((((it % 360) + 360) % 360) / 22.5).roundToInt() % 16] }
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 12.dp, top = 6.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val rows = listOf(
                    "风力" to (level?.let { "$it 级" } ?: "--"),
                    "阵风" to (gustMs?.let { "$it 米/秒" } ?: "--"),
                    "方向" to (if (dir16 != null && dirDeg != null) "${dir16}风${dirDeg}°" else "--"),
                )
                rows.forEachIndexed { i, (label, value) ->
                    if (i > 0) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x24FFFFFF)))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().height(38.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = Color(0xFFE5E8EB), maxLines = 1)
                        Spacer(Modifier.width(8.dp))
                        Text(value, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = Color(0xFF9AADC2), maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.width(6.dp))
            CompassDial(dirDeg?.toDouble(), level, modifier = Modifier.size(138.dp))
        }
    }
}

@Composable
private fun WideInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().height(38.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Normal,
            color = Color(0xE6FFFFFF),
            maxLines = 1,
            modifier = Modifier.weight(0.68f),
        )
        Text(
            text = value,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Normal,
            color = RefSecondary,
            maxLines = 1,
            modifier = Modifier.weight(0.32f),
        )
    }
}

@Composable
private fun MoonWideCard(report: WeatherReport, scrollLink: CardScrollLink, onClick: () -> Unit) {
    val tz = report.timezone
    val nowMs = System.currentTimeMillis()
    val illum = WeatherMath.moonIllumination(nowMs)
    val phaseName = WeatherMath.moonPhaseName(nowMs)
    val events = remember(report.city.latitude, report.city.longitude, tz) {
        WeatherMath.moonEvents(tz, report.city.latitude, report.city.longitude, nowMs)
    }
    val nextFullDays = WeatherMath.nextFullMoonDays(nowMs, tz)
    AtmosCard(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        scrollLink = scrollLink,
        header = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .background(Color(0x8CFFFFFF), CircleShape),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = phaseName,
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RefSecondary,
                )
            }
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 12.dp, bottom = 14.dp, top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                WideInfoRow("照射范围", "${(illum * 100).roundToInt()}%")
                DetailDivider()
                WideInfoRow(events.nextMoonEventLabel, events.nextMoonEventTime)
                DetailDivider()
                WideInfoRow("下次满月", if (nextFullDays == 0) "今天" else "${nextFullDays}天")
            }
            Spacer(Modifier.width(8.dp))
            MoonDisc(WeatherMath.moonPhaseFraction(nowMs), modifier = Modifier.size(126.dp))
        }
    }
}

// ---------------- Metric Grid (8 square cards) ----------------

@Composable
private fun MetricGridCards(report: WeatherReport, unit: TemperatureUnit, scrollLink: CardScrollLink, onOpenDetail: (DetailRoute) -> Unit) {
    val cur = report.current
    val tz = report.timezone
    val nowMs = System.currentTimeMillis()
    val nowZdt = WeatherMath.localNow(tz, nowMs)
    val previewHour by ScenePreviewDebug.previewHour.collectAsStateWithLifecycle()
    val today = report.daily.firstOrNull()
    val tomorrow = report.daily.getOrNull(1)

    fun clockMin(clock: String?): Int? {
        if (clock == null) return null
        val p = clock.split(':')
        if (p.size < 2) return null
        val h = p[0].toIntOrNull() ?: return null
        val m = p[1].toIntOrNull() ?: return null
        return h * 60 + m
    }

    val sunriseClock = today?.sunrise
    val sunsetClock = today?.sunset
    val srMin = clockMin(sunriseClock) ?: 390
    val ssMin = clockMin(sunsetClock) ?: 1080

    val nowSecondsOfDay = previewHour?.let { (it * 3600f).coerceIn(0f, 86399f) }
        ?: (nowZdt.hour * 3600 + nowZdt.minute * 60 + nowZdt.second).toFloat()

    val uv = cur.uvIndex
    val uvLvl = WeatherMath.uvLevelLabel(uv)
    val uvFootnote = remember(report.hourly, nowZdt.hour, uv) {
        val startHour = (nowZdt.hour - 1).coerceAtLeast(0)
        val todayHours = report.allHourly.filter { h ->
            val hd = h.time.substringBefore('T')
            hd == report.daily.firstOrNull()?.date && (h.time.substringAfter('T').take(2).toIntOrNull() ?: 0) >= startHour
        }.filter { it.uvIndex != null && it.uvIndex >= 3.0 }
        if (uv != null && uv >= 3.0 && todayHours.isNotEmpty()) {
            val lastH = todayHours.last().time.substringAfter('T').take(2).toIntOrNull() ?: nowZdt.hour
            "${lastH + 1}:00 前注意防晒。"
        } else if (todayHours.isNotEmpty()) {
            val fH = todayHours.first().time.substringAfter('T').take(2).toIntOrNull() ?: startHour
            val lH = todayHours.last().time.substringAfter('T').take(2).toIntOrNull() ?: fH
            "$fH:00 至 ${lH + 1}:00 注意防晒。"
        } else if (uv != null) {
            "接下来持续较低。"
        } else {
            "--"
        }
    }

    val feelsDiffOverride by ScenePreviewDebug.feelsDiffOffset.collectAsStateWithLifecycle()
    val apparent = feelsDiffOverride?.let { cur.temperature + it } ?: cur.apparentTemperature
    val feelsDiffC = apparent?.let { it - cur.temperature }
    val feelsFoot = when {
        feelsDiffC == null -> "--"
        feelsDiffC <= -2.0 -> "风使体感温度比实际气温低。"
        feelsDiffC >= 2.0 -> if (feelsDiffC >= 6.0) "体感比实际温度更热。" else "体感比实际温度更暖和。"
        else -> "与实际温度相似。"
    }

    val visKm = cur.visibilityKm
    val visFoot = when {
        visKm == null -> "--"
        visKm >= 16 -> "目前能见度极佳。"
        visKm >= 10 -> "目前能见度良好。"
        cur.weatherCode == 45 || cur.weatherCode == 48 -> "雾使能见度降低。"
        cur.weatherCode in 51 until 100 -> "降水影响了能见度。"
        visKm < 5 -> "雾霾影响了能见度。"
        else -> "能见度一般。"
    }
    val visValTxt = when {
        visKm == null -> "--"
        visKm >= 10 || kotlin.math.abs(visKm - visKm.roundToInt()) < 0.05 -> "${visKm.roundToInt()}"
        else -> String.format(Locale.US, "%.1f", visKm)
    }

    val dew = cur.dewPointC

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // 日出 / 日落
            SunSquareCard(
                srMin = srMin,
                ssMin = ssMin,
                sunriseClock = sunriseClock,
                sunsetClock = sunsetClock,
                tomorrowSunriseClock = tomorrow?.sunrise ?: sunriseClock,
                nowSecondsOfDay = nowSecondsOfDay,
                scrollLink = scrollLink,
                modifier = Modifier.weight(1f),
                onClick = { onOpenDetail(DetailRoute.Sun) },
            )
            // 紫外线指数
            UvSquareCard(
                uv = uv,
                uvLvl = uvLvl,
                footnote = uvFootnote,
                scrollLink = scrollLink,
                modifier = Modifier.weight(1f),
                onClick = { onOpenDetail(DetailRoute.Metric(MetricDetailType.UV, 0)) },
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FeelsLikeSquareCard(
                apparent = apparent,
                actual = cur.temperature,
                unit = unit,
                footnote = feelsFoot,
                scrollLink = scrollLink,
                modifier = Modifier.weight(1f),
                onClick = { onOpenDetail(DetailRoute.Metric(MetricDetailType.CONDITIONS, 0, feels = true)) },
            )
            SquareMetricCard(
                scrollLink = scrollLink,
                title = "能见度",
                icon = Icons.Filled.Visibility,
                modifier = Modifier.weight(1f),
                onClick = { onOpenDetail(DetailRoute.Metric(MetricDetailType.VISIBILITY, 0)) },
            ) {
                MetricValueUnit(visValTxt, if (visKm != null) "公里" else null)
                Spacer(Modifier.weight(1f))
                MetricFootnote(visFoot)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SquareMetricCard(
                scrollLink = scrollLink,
                title = "湿度",
                icon = Icons.Filled.WaterDrop,
                modifier = Modifier.weight(1f),
                onClick = { onOpenDetail(DetailRoute.Metric(MetricDetailType.HUMIDITY, 0)) },
            ) {
                MetricValueUnit(cur.humidity?.let { "$it%" } ?: "--", null)
                Spacer(Modifier.weight(1f))
                MetricFootnote(dew?.let { "目前露点温度为${unit.format(it)}。" } ?: "露点温度：--")
            }
            PressureSquareCard(
                pressure = cur.pressureHpa,
                rising = run {
                    val curP = cur.pressureHpa
                    val ps = report.hourly.drop(1).take(4).mapNotNull { it.pressureHpa }
                    if (curP != null && ps.isNotEmpty()) (ps.last() - curP) >= -0.4 else null
                },
                scrollLink = scrollLink,
                modifier = Modifier.weight(1f),
                onClick = { onOpenDetail(DetailRoute.Metric(MetricDetailType.PRESSURE, 0)) },
            )
        }
    }
}

@Composable
private fun SquareMetricCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    scrollLink: CardScrollLink,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    AtmosCard(
        modifier = modifier.aspectRatio(1f).clickable(onClick = onClick),
        scrollLink = scrollLink,
        header = { AtmosCardHeader(title = title, icon = icon) },
        bodyWeight = true,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
            content = content,
        )
    }
}

@Composable
private fun MetricValueUnit(value: String, unit: String?) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, fontSize = 30.sp, fontWeight = FontWeight.Medium, color = Color.White)
        if (unit != null) {
            Spacer(Modifier.width(4.dp))
            Text(unit, fontSize = 20.sp, fontWeight = FontWeight.Medium, color = Color.White, modifier = Modifier.padding(bottom = 3.dp))
        }
    }
}

@Composable
private fun MetricFootnote(text: String) {
    Text(text = text, fontSize = 14.sp, lineHeight = 18.sp, maxLines = 3, fontWeight = FontWeight.Normal, color = RefSecondary)
}

private val UvNativeStops = arrayOf(
    0.00f to Color(0xFF32CD5F),
    0.255f to Color(0xFFFFD303),
    0.47f to Color(0xFFFF992C),
    0.737f to Color(0xFFFF3B5E),
    1.00f to Color(0xFFDA34F1),
)

@Composable
private fun UvSquareCard(
    uv: Double?,
    uvLvl: String,
    footnote: String,
    scrollLink: CardScrollLink,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    AtmosCard(
        modifier = modifier.aspectRatio(1f).clickable(onClick = onClick),
        scrollLink = scrollLink,
        header = null,
        bodyWeight = true,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val wDpVal = maxWidth.value
            val hDpVal = maxHeight.value
            val headerTint = Color(0x54FFFFFF)
            val primaryTint = Color(0xFFE8ECF0)
            val fraction = uv?.let { (it / 11.0).coerceIn(0.0, 1.0).toFloat() }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val barLeft = 0.1115f * w
                val barRight = 0.892f * w
                val barH = 0.0279f * w
                val cy = 0.7073f * size.height
                val r = barH / 2f
                val dotCx = if (fraction != null) barLeft + r + fraction * ((barRight - barLeft) - 2f * r) else barLeft - 100f
                val maskR = 0.7f * barH
                val grad = Brush.horizontalGradient(
                    colorStops = UvNativeStops,
                    startX = barLeft,
                    endX = barRight,
                )

                val leftEnd = if (fraction == null) barLeft else dotCx - maskR
                if (leftEnd - barLeft > 0.5f) {
                    drawRoundRect(
                        brush = grad,
                        topLeft = Offset(barLeft, cy - r),
                        size = Size(leftEnd - barLeft, barH),
                        cornerRadius = CornerRadius(r),
                    )
                }
                val rightStart = dotCx + maskR
                if (barRight - rightStart > 0.5f) {
                    drawRoundRect(
                        brush = grad,
                        topLeft = Offset(rightStart, cy - r),
                        size = Size(barRight - rightStart, barH),
                        cornerRadius = CornerRadius(r),
                    )
                }
                if (fraction != null) {
                    drawCircle(color = Color.White, radius = r, center = Offset(dotCx, cy))
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (0.08f * wDpVal).dp, y = (0.068f * hDpVal).dp)
                    .height((0.088f * hDpVal).dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.WbSunny,
                    contentDescription = null,
                    tint = headerTint,
                    modifier = Modifier.size((0.088f * wDpVal).dp),
                )
                Spacer(Modifier.width((0.048f * wDpVal).dp))
                Text(
                    text = "紫外线指数",
                    fontSize = (0.073f * wDpVal).sp,
                    lineHeight = (0.073f * wDpVal).sp,
                    fontWeight = FontWeight.Medium,
                    color = headerTint,
                    maxLines = 1,
                    style = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                )
            }

            Text(
                text = uv?.roundToInt()?.toString() ?: "--",
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (0.108f * wDpVal).dp, y = (0.231f * hDpVal).dp),
                fontSize = (0.185f * wDpVal).sp,
                lineHeight = (0.185f * wDpVal).sp,
                fontWeight = FontWeight.Medium,
                color = primaryTint,
                maxLines = 1,
                style = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
            )

            Text(
                text = uvLvl,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (0.11f * wDpVal).dp, y = (0.425f * hDpVal).dp),
                fontSize = (0.085f * wDpVal).sp,
                lineHeight = (0.085f * wDpVal).sp,
                fontWeight = FontWeight.Bold,
                color = primaryTint,
                maxLines = 1,
                style = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
            )

            Text(
                text = footnote,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (0.108f * wDpVal).dp, y = (0.795f * hDpVal).dp)
                    .width((0.785f * wDpVal).dp),
                fontSize = (0.068f * wDpVal).sp,
                lineHeight = (0.086f * wDpVal).sp,
                fontWeight = FontWeight.SemiBold,
                color = primaryTint,
                maxLines = 2,
                softWrap = true,
                style = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
            )
        }
    }
}

@Composable
private fun SunSquareCard(
    srMin: Int,
    ssMin: Int,
    sunriseClock: String?,
    sunsetClock: String?,
    tomorrowSunriseClock: String?,
    nowSecondsOfDay: Float,
    scrollLink: CardScrollLink,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val nowMin = nowSecondsOfDay / 60f
    val isDay = nowMin >= srMin && nowMin < ssMin
    val header = if (isDay) "日落" else "日出"
    val value = (when {
        nowMin < srMin -> sunriseClock
        nowMin < ssMin -> sunsetClock
        else -> tomorrowSunriseClock
    }) ?: "--"
    val foot = if (isDay) "日出：${sunriseClock ?: "--"}" else "日落：${sunsetClock ?: "--"}"

    AtmosCard(
        modifier = modifier.aspectRatio(1f).clickable(onClick = onClick),
        scrollLink = scrollLink,
        header = null,
        bodyWeight = true,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val wDpVal = maxWidth.value
            val hDpVal = maxHeight.value
            val dayFracR0 = (srMin / 1440f - 0.004f).coerceIn(0.01f, 0.45f)
            val dayFracR1 = (ssMin / 1440f + 0.006f).coerceIn(dayFracR0 + 0.04f, 0.99f)
            val dayLenMin = (ssMin - srMin).coerceIn(60, 1400).toFloat()
            val nightLenMin = (1440f - dayLenMin).coerceIn(60f, 1400f)

            fun curveOffset(f: Float, h: Float): Float {
                val aAmp = h * dayLenMin / 4450f
                val bAmp = h * nightLenMin / 4450f
                return when {
                    f in dayFracR0..dayFracR1 -> {
                        -aAmp * sin(Math.PI * ((f - dayFracR0) / (dayFracR1 - dayFracR0))).toFloat()
                    }
                    f < dayFracR0 -> {
                        val span = dayFracR0 + 1f - dayFracR1
                        bAmp * sin(Math.PI * ((f - (dayFracR1 - 1f)) / span)).toFloat()
                    }
                    else -> {
                        val span = dayFracR0 + 1f - dayFracR1
                        bAmp * sin(Math.PI * ((f - dayFracR1) / span)).toFloat()
                    }
                }
            }

            val headerTint = Color(0x54FFFFFF)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val horizonY = h * 0.612f
                val horizonTh = 0.007f * w
                val horizonBottom = horizonY + horizonTh / 2f
                val strokeW = 0.022f * w

                val curve = Path()
                val steps = 240
                for (i in 0..steps) {
                    val f = i / steps.toFloat()
                    val x = f * w
                    val y = horizonY + curveOffset(f, h)
                    if (i == 0) curve.moveTo(x, y) else curve.lineTo(x, y)
                }
                clipRect(0f, 0f, w, horizonBottom) {
                    drawPath(curve, Color(0x52FFFFFF), style = Stroke(width = strokeW, cap = StrokeCap.Round))
                }
                clipRect(0f, horizonBottom, w, h) {
                    drawPath(curve, Color(0x38000000), style = Stroke(width = strokeW, cap = StrokeCap.Round))
                }

                drawLine(
                    color = Color(0x8CFFFFFF),
                    start = Offset(0f, horizonY),
                    end = Offset(w, horizonY),
                    strokeWidth = horizonTh,
                )

                val nowFrac = (nowSecondsOfDay / 86400f).coerceIn(0f, 1f)
                val cx = w * nowFrac
                val cy = horizonY + curveOffset(nowFrac, h)

                clipRect(0f, horizonBottom, w, h) {
                    val rFill = 0.0297f * w
                    val ringW = 0.0068f * w
                    drawCircle(color = Color(0xFF363636), radius = rFill, center = Offset(cx, cy))
                    drawCircle(
                        color = Color(0xEEFFFFFF),
                        radius = rFill + ringW / 2f,
                        center = Offset(cx, cy),
                        style = Stroke(width = ringW),
                    )
                }

                clipRect(0f, 0f, w, horizonBottom) {
                    val glowR = 0.115f * w
                    val center = Offset(cx, cy)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0xE6FFFFFF),
                                0.35f to Color(0x80FFFFFF),
                                0.65f to Color(0x33FFFFFF),
                                1.0f to Color(0x00FFFFFF),
                            ),
                            center = center,
                            radius = glowR,
                        ),
                        radius = glowR,
                        center = center,
                    )
                    drawCircle(color = Color.White, radius = 0.033f * w, center = center)
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (0.08f * wDpVal).dp, y = (0.061f * hDpVal).dp)
                    .height((0.088f * hDpVal).dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SunHorizonIcon(
                    isSunrise = !isDay,
                    color = headerTint,
                    modifier = Modifier.size((0.088f * wDpVal).dp),
                )
                Spacer(Modifier.width((0.048f * wDpVal).dp))
                Text(
                    text = header,
                    fontSize = (0.073f * wDpVal).sp,
                    lineHeight = (0.073f * wDpVal).sp,
                    fontWeight = FontWeight.Medium,
                    color = headerTint,
                    maxLines = 1,
                    style = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
                )
            }

            Text(
                text = value,
                fontSize = (0.185f * wDpVal).sp,
                lineHeight = (0.185f * wDpVal).sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFFE4E7EB),
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (0.066f * wDpVal).dp, y = (0.234f * hDpVal).dp),
                style = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
            )

            Text(
                text = foot,
                fontSize = (0.068f * wDpVal).sp,
                lineHeight = (0.086f * wDpVal).sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFF2F4F7),
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (0.078f * wDpVal).dp, y = (0.795f * hDpVal).dp),
                style = LocalTextStyle.current.copy(platformStyle = PlatformTextStyle(includeFontPadding = false)),
            )
        }
    }
}

@Composable
private fun SunHorizonIcon(isSunrise: Boolean, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val u = size.minDimension / 24f
        val cx = 12f * u
        val cy = 15.5f * u

        drawCircle(color = color, radius = 5.2f * u, center = Offset(cx, cy))

        for (deg in listOf(180.0, 225.0, 315.0, 360.0)) {
            val rad = Math.toRadians(deg)
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            drawLine(
                color = color,
                start = Offset(cx + 6.7f * u * cosA, cy + 6.7f * u * sinA),
                end = Offset(cx + 8.8f * u * cosA, cy + 8.8f * u * sinA),
                strokeWidth = 1.8f * u,
                cap = StrokeCap.Round,
            )
        }

        val arrow = Path()
        if (isSunrise) {
            arrow.moveTo(12f * u, 8.9f * u)
            arrow.lineTo(12f * u, 2.6f * u)
            arrow.moveTo(9.3f * u, 5.3f * u)
            arrow.lineTo(12f * u, 2.6f * u)
            arrow.lineTo(14.7f * u, 5.3f * u)
        } else {
            arrow.moveTo(12f * u, 2.6f * u)
            arrow.lineTo(12f * u, 8.9f * u)
            arrow.moveTo(9.3f * u, 6.2f * u)
            arrow.lineTo(12f * u, 8.9f * u)
            arrow.lineTo(14.7f * u, 6.2f * u)
        }
        drawPath(
            arrow,
            color,
            style = Stroke(width = 1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        drawLine(
            color = color,
            start = Offset(1.5f * u, 20.5f * u),
            end = Offset(22.5f * u, 20.5f * u),
            strokeWidth = 1.7f * u,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun PressureSquareCard(
    pressure: Double?,
    rising: Boolean?,
    scrollLink: CardScrollLink,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    AtmosCard(
        modifier = modifier.aspectRatio(1f).clickable(onClick = onClick),
        scrollLink = scrollLink,
        header = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Canvas(modifier = Modifier.size(14.dp)) {
                    val u = size.minDimension / 24f
                    drawCircle(RefSecondary, radius = 9.2f * u, center = Offset(12f * u, 12f * u), style = Stroke(width = 1.5f * u))
                    drawLine(RefSecondary, Offset(12f * u, 12f * u), Offset(16.2f * u, 7.8f * u), 1.6f * u, cap = StrokeCap.Round)
                    drawCircle(RefSecondary, radius = 1.3f * u, center = Offset(12f * u, 12f * u))
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "气压",
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RefSecondary,
                )
            }
        },
        bodyWeight = true,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(start = 8.dp, end = 8.dp, bottom = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            val s = minOf(maxWidth, maxHeight)
            Box(modifier = Modifier.size(s)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height * 0.47f
                    val r = size.minDimension * 0.40f
                    val startAngle = 150.0
                    val sweep = 240.0
                    val tickColor = Color(0x5EFFFFFF)
                    val tickInner = r * 0.78f
                    val sw = 1.8.dp.toPx()
                    for (i in 0..48) {
                        val deg = startAngle + sweep * (i / 48.0)
                        val rad = Math.toRadians(deg)
                        drawLine(
                            color = tickColor,
                            start = Offset((cx + cos(rad) * tickInner).toFloat(), (cy + sin(rad) * tickInner).toFloat()),
                            end = Offset((cx + cos(rad) * r).toFloat(), (cy + sin(rad) * r).toFloat()),
                            strokeWidth = sw,
                            cap = StrokeCap.Round,
                        )
                    }
                    if (pressure != null) {
                        val fraction = ((pressure - 950.0) / (1080.0 - 950.0)).coerceIn(0.0, 1.0)
                        val mdeg = Math.toRadians(startAngle + sweep * fraction)
                        val mIn = r * 0.73f
                        val mOut = r * 1.03f
                        drawLine(
                            color = Color.White,
                            start = Offset((cx + cos(mdeg) * mIn).toFloat(), (cy + sin(mdeg) * mIn).toFloat()),
                            end = Offset((cx + cos(mdeg) * mOut).toFloat(), (cy + sin(mdeg) * mOut).toFloat()),
                            strokeWidth = 4.2.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(y = s * 0.04f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (rising != null) {
                    Canvas(modifier = Modifier.size(width = 18.dp, height = 18.dp)) {
                        val w = size.width
                        val h = size.height
                        val p = Path()
                        if (rising) {
                            p.moveTo(w * 0.5f, h * 0.86f)
                            p.lineTo(w * 0.5f, h * 0.14f)
                            p.moveTo(w * 0.18f, h * 0.46f)
                            p.lineTo(w * 0.5f, h * 0.14f)
                            p.lineTo(w * 0.82f, h * 0.46f)
                        } else {
                            p.moveTo(w * 0.5f, h * 0.14f)
                            p.lineTo(w * 0.5f, h * 0.86f)
                            p.moveTo(w * 0.18f, h * 0.54f)
                            p.lineTo(w * 0.5f, h * 0.86f)
                            p.lineTo(w * 0.82f, h * 0.54f)
                        }
                        drawPath(p, Color.White, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = pressure?.let { String.format(Locale.US, "%,d", it.roundToInt()) } ?: "--",
                        fontSize = 23.sp,
                        lineHeight = 26.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "百帕",
                        fontSize = 13.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xE6FFFFFF),
                    )
                }
                Text(
                    text = "低",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xBFFFFFFF),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = s * 0.05f, bottom = s * 0.10f),
                )
                Text(
                    text = "高",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xBFFFFFFF),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = s * 0.05f, bottom = s * 0.10f),
                )
            }
        }
    }
}

@Composable
private fun FeelsLikeSquareCard(
    apparent: Double?,
    actual: Double,
    unit: TemperatureUnit,
    footnote: String,
    scrollLink: CardScrollLink,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    AtmosCard(
        modifier = modifier.aspectRatio(1f).clickable(onClick = onClick),
        scrollLink = scrollLink,
        header = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Canvas(modifier = Modifier.size(14.dp)) {
                    val u = size.minDimension / 24f
                    val stroke = Stroke(width = 1.5f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val tube = Path().apply {
                        moveTo(9.3f * u, 16.2f * u)
                        lineTo(9.3f * u, 5.4f * u)
                        cubicTo(9.3f * u, 3.9f * u, 10.5f * u, 2.7f * u, 12f * u, 2.7f * u)
                        cubicTo(13.5f * u, 2.7f * u, 14.7f * u, 3.9f * u, 14.7f * u, 5.4f * u)
                        lineTo(14.7f * u, 16.2f * u)
                        cubicTo(16.4f * u, 17.1f * u, 17.2f * u, 19.0f * u, 16.6f * u, 20.7f * u)
                        cubicTo(16.0f * u, 22.5f * u, 14.2f * u, 23.3f * u, 12f * u, 23.3f * u)
                        cubicTo(9.8f * u, 23.3f * u, 8.0f * u, 22.5f * u, 7.4f * u, 20.7f * u)
                        cubicTo(6.8f * u, 19.0f * u, 7.6f * u, 17.1f * u, 9.3f * u, 16.2f * u)
                        close()
                    }
                    drawPath(tube, RefSecondary, style = stroke)
                    drawLine(RefSecondary, Offset(12f * u, 8.6f * u), Offset(12f * u, 19.8f * u), 1.5f * u, cap = StrokeCap.Round)
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "体感温度",
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = RefSecondary,
                )
            }
        },
        bodyWeight = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(start = 14.dp, end = 14.dp, bottom = 10.dp),
        ) {
            Text(
                text = unit.format(apparent),
                fontSize = 32.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Normal,
                color = Color.White,
            )
            Text(
                text = "实际气温：${unit.format(actual)}",
                fontSize = 16.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Spacer(Modifier.height(8.dp))
            if (apparent != null && apparent - actual <= -2.0) {
                FeelsLikeVarianceBar(
                    actualC = actual,
                    feelsC = apparent,
                    unit = unit,
                    modifier = Modifier.fillMaxWidth().height(22.dp),
                )
            } else {
                Spacer(Modifier.height(22.dp))
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = footnote,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                fontWeight = FontWeight.Normal,
                color = RefSecondary,
            )
        }
    }
}

@Composable
private fun FeelsLikeVarianceBar(
    actualC: Double,
    feelsC: Double,
    unit: TemperatureUnit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val scale = if (unit == TemperatureUnit.FAHRENHEIT) 1.8 else 1.0
    val diffDisp = (feelsC - actualC) * scale
    val diffInt = diffDisp.roundToInt()
    val label = if (diffInt == 0) "0°" else "${abs(diffInt)}°"
    val lower = diffDisp < 0.0

    val trackColor = Color(0x40FFFFFF)

    val labelStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    val textMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
    val labelLayout = textMeasurer.measure(label, style = labelStyle, softWrap = false, maxLines = 1)

    Canvas(modifier = modifier) {
        val w = size.width
        val cy = size.height / 2f
        val trackH = 4.dp.toPx()
        val trackR = trackH / 2f
        val tickW = 2.5.dp.toPx()
        val tickH = 16.dp.toPx()
        val pillH = 20.dp.toPx()
        val padH = 9.dp.toPx()
        val arrowW = 8.dp.toPx()
        val arrowGap = 2.5.dp.toPx()
        val hasArrow = diffInt != 0
        val textW = labelLayout.size.width.toFloat()
        val innerW = (if (hasArrow) arrowW + arrowGap else 0f) + textW
        val pillW = innerW + padH * 2f
        val pillLeftMax = (w - pillW).coerceAtLeast(0f)

        val minGap = 6.dp.toPx()
        val perDegGap = w * 0.016f
        val gap = if (diffInt == 0) 3.dp.toPx() else minGap + perDegGap * min(abs(diffDisp).toFloat(), 14f)

        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, cy - trackR),
            size = Size(w, trackH),
            cornerRadius = CornerRadius(trackR),
        )

        val tickX: Float
        val pillLeft: Float
        if (lower) {
            tickX = (w - 1.dp.toPx()) * 0.93f
            pillLeft = (tickX - tickW / 2f - gap - pillW).coerceIn(0f, pillLeftMax)
        } else {
            tickX = (w - 1.dp.toPx()) * 0.07f
            pillLeft = (tickX + tickW / 2f + gap).coerceIn(0f, pillLeftMax)
        }
        val tickLeft = tickX - tickW / 2f

        val r = pillH / 2f
        val br = 3.5.dp.toPx()
        val bulbW = pillW
        val neckStart = bulbW - r * 0.45f
        val neckLenTarget = (r - br) * 1.8f
        val localTickX = if (lower) (tickX - pillLeft) else ((pillLeft + bulbW) - tickX)
        val capEndX = (localTickX - br).coerceAtLeast(neckStart)
        val neckEnd = (neckStart + neckLenTarget).coerceAtMost(capEndX)
        val span = (neckEnd - neckStart).coerceAtLeast(1.dp.toPx())
        val k1 = span * 0.5f
        val k2 = span * 0.5f

        val morph = Path().apply {
            moveTo(r, cy - r)
            lineTo(neckStart, cy - r)
            cubicTo(neckStart + k1, cy - r, neckEnd - k2, cy - br, neckEnd, cy - br)
            lineTo(capEndX, cy - br)
            arcTo(
                Rect(capEndX - br, cy - br, capEndX + br, cy + br),
                startAngleDegrees = -90f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false,
            )
            lineTo(neckEnd, cy + br)
            cubicTo(neckEnd - k2, cy + br, neckStart + k1, cy + r, neckStart, cy + r)
            lineTo(r, cy + r)
            arcTo(
                Rect(0f, cy - r, 2f * r, cy + r),
                startAngleDegrees = 90f,
                sweepAngleDegrees = 180f,
                forceMoveTo = false,
            )
            close()
        }

        val localBrush = Brush.linearGradient(
            colors = listOf(Color(0xFF3DBBE0), Color(0xFF62D3EE)),
            start = Offset(0f, cy),
            end = Offset(localTickX.coerceAtLeast(r * 2f), cy),
        )
        withTransform({
            if (lower) {
                translate(left = pillLeft, top = 0f)
            } else {
                translate(left = pillLeft + bulbW, top = 0f)
                scale(scaleX = -1f, scaleY = 1f, pivot = Offset.Zero)
            }
        }) {
            drawPath(morph, brush = localBrush)
        }

        var contentX = pillLeft + padH
        if (hasArrow) {
            val ax = contentX + arrowW / 2f
            val halfShaft = 5.4.dp.toPx()
            val headHalf = 2.7.dp.toPx()
            val dir = if (lower) 1f else -1f
            val tipY = cy + dir * halfShaft
            val tailY = cy - dir * halfShaft
            val arrow = Path().apply {
                moveTo(ax, tailY)
                lineTo(ax, tipY)
                moveTo(ax - headHalf, tipY - dir * headHalf)
                lineTo(ax, tipY)
                lineTo(ax + headHalf, tipY - dir * headHalf)
            }
            drawPath(
                arrow,
                Color.White,
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            contentX += arrowW + arrowGap
        }

        drawText(
            textLayoutResult = labelLayout,
            topLeft = Offset(contentX, cy - labelLayout.size.height / 2f),
        )

        drawRoundRect(
            color = Color.White,
            topLeft = Offset(tickLeft, cy - tickH / 2f),
            size = Size(tickW, tickH),
            cornerRadius = CornerRadius(tickW / 2f),
        )
    }
}

private val SmoothBlurEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

@Composable
private fun WeatherBackgroundHost(
    condition: WeatherCondition?,
    isDay: Boolean,
    modifier: Modifier = Modifier,
    cloudCoverPercent: Int? = null,
    windSpeedKmh: Float? = null,
    precipitationMm: Double? = null,
    hour: Float? = null,
    sunriseHour: Float? = null,
    sunsetHour: Float? = null,
    timeZone: String? = null,
    moonPhase: Int? = null,
    latitude: Double? = null,
    longitude: Double? = null,
    blurDp: Animatable<Float, AnimationVector1D>,
    crossfadeToken: Int = 0,
    crossfadeDurationMs: Int = 260,
    content: @Composable BoxScope.() -> Unit,
) {
    val density = LocalDensity.current
    val blurPx = with(density) { blurDp.value.dp.toPx() }
    WeatherBackground(
        condition = condition,
        isDay = isDay,
        modifier = modifier,
        cloudCoverPercent = cloudCoverPercent,
        windSpeedKmh = windSpeedKmh,
        precipitationMm = precipitationMm,
        hour = hour,
        sunriseHour = sunriseHour,
        sunsetHour = sunsetHour,
        timeZone = timeZone,
        moonPhase = moonPhase,
        latitude = latitude,
        longitude = longitude,
        blurRadiusPx = blurPx,
        crossfadeToken = crossfadeToken,
        crossfadeDurationMs = crossfadeDurationMs,
        content = content,
    )
}

// ---------------- Bottom Floating Bar ----------------

@Composable
private fun BottomFloatingBar(
    cityCount: Int,
    selectedIndex: Int,
    isCurrentLocation: Boolean,
    isLocating: Boolean,
    onSelectIndex: (Int) -> Unit,
    onLocationClick: () -> Unit,
    onOpenCities: () -> Unit,
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val backdrop = LocalFrostedBackdrop.current
    val locatingAlpha = rememberInfiniteTransition(label = "locatingAlpha").animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
        label = "arrowAlpha",
    )
    Row(
        modifier = modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .liquidGlass(backdrop, CircleShape)
                .clickable(onClick = onOpenSettings),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Settings, contentDescription = "设置", tint = Color.White, modifier = Modifier.size(24.dp))
        }

        Row(
            modifier = Modifier
                .height(54.dp)
                .liquidGlass(backdrop, CircleShape)
                .padding(start = 14.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Arrow slot (21.dp wide) centered 10.5.dp from left, first dot center 7.dp into its 14.dp slot:
            // center-to-center = 17.5.dp; arrow half (6.5) + dot half (3) + 8.dp gap = 17.5.dp (same 8.dp as dot-to-dot).
            Box(
                modifier = Modifier.size(width = 21.dp, height = 36.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .requiredSize(width = 44.dp, height = 54.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onLocationClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(13.dp)) {
                        val w = size.width
                        val h = size.height
                        val arrow = Path().apply {
                            moveTo(w * 0.82f, h * 0.16f)
                            lineTo(w * 0.14f, h * 0.56f)
                            lineTo(w * 0.46f, h * 0.64f)
                            lineTo(w * 0.56f, h * 0.86f)
                            close()
                        }
                        val baseColor = if (isCurrentLocation) Color.White else Color(0x8CFFFFFF)
                        drawPath(arrow, baseColor.copy(alpha = if (isLocating) locatingAlpha.value else baseColor.alpha))
                    }
                }
            }
            val count = cityCount.coerceAtLeast(1)
            Row {
                repeat(count) { i ->
                    val active = !isCurrentLocation && i == selectedIndex
                    Box(
                        modifier = Modifier
                            .size(width = 14.dp, height = 36.dp)
                            .clip(CircleShape)
                            .clickable { onSelectIndex(i) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(if (active) Color.White else Color(0x73FFFFFF), CircleShape),
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .size(54.dp)
                .liquidGlass(backdrop, CircleShape)
                .clickable(onClick = onOpenCities),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Filled.FormatListBulleted, contentDescription = "城市列表", tint = Color.White, modifier = Modifier.size(24.dp))
        }
    }
}
