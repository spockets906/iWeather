package io.github.spockets906.iweather.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import io.github.spockets906.iweather.core.model.City
import io.github.spockets906.iweather.core.model.TemperatureUnit
import io.github.spockets906.iweather.core.model.WeatherCondition
import io.github.spockets906.iweather.ui.component.WeatherConditionIcon
import io.github.spockets906.iweather.ui.state.WeatherUiState
import kotlinx.coroutines.delay
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

private val ScreenBg = Color(0xFF0E0E10)
private val CardSurface = Color(0xFF1C1C1E)
private val MenuSurface = Color(0xFF2C2C2E)
private val CardBorder = Color(0x14FFFFFF)
private val PrimaryInk = Color(0xFFFFFFFF)
private val TitleInk = Color(0xFFFFFFFF)
private val MutedInk = Color(0x8CFFFFFF)
private val IconTint = Color(0xFF9EC4E3)
private val AccentColor = Color(0xFF0A84FF)

@Composable
fun CitiesScreen(
    state: WeatherUiState,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCitySelected: (City) -> Unit,
    onLocationSelected: () -> Unit,
    onRemoveCity: (City) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searching by remember { mutableStateOf(state.searchQuery.isNotEmpty()) }
    var revealedDeleteId by remember { mutableStateOf<String?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }

    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? android.app.Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            controller?.isAppearanceLightStatusBars = false
            controller?.isAppearanceLightNavigationBars = false
        }
    }

    val clockTick by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(20_000L)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ScreenBg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                        contentDescription = "返回",
                        tint = PrimaryInk,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Spacer(Modifier.width(2.dp))
                Text(
                    text = "天气",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = TitleInk,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable {
                            searching = true
                            runCatching { focusRequester.requestFocus() }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "搜索城市",
                        tint = PrimaryInk,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            if (searching) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .background(MenuSurface, RoundedCornerShape(24.dp))
                            .border(0.7.dp, CardBorder, RoundedCornerShape(24.dp))
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = MutedInk,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (state.searchQuery.isEmpty()) {
                                Text("搜索城市或机场", color = MutedInk, fontSize = 15.sp, maxLines = 1)
                            }
                            BasicTextField(
                                value = state.searchQuery,
                                onValueChange = onQueryChange,
                                singleLine = true,
                                textStyle = androidx.compose.material3.LocalTextStyle.current.copy(color = PrimaryInk, fontSize = 15.sp),
                                cursorBrush = SolidColor(AccentColor),
                                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                            )
                        }
                        if (state.searchQuery.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "清空搜索",
                                tint = MutedInk,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .clickable { onQueryChange("") },
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "取消",
                        fontSize = 15.sp,
                        color = PrimaryInk,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                onQueryChange("")
                                searching = false
                                keyboard?.hide()
                            }
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                    )
                }
                LaunchedEffect(Unit) {
                    runCatching { focusRequester.requestFocus() }
                }
            }

            val showResults = searching && state.searchQuery.isNotBlank()
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (showResults) {
                    if (state.isSearching) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(top = 32.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = AccentColor, modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                            }
                        }
                    } else if (state.searchResults.isEmpty()) {
                        item {
                            Text(
                                text = "未找到匹配城市",
                                fontSize = 14.sp,
                                color = MutedInk,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(top = 36.dp),
                            )
                        }
                    }
                    itemsIndexed(state.searchResults, key = { _, city -> city.id }) { _, city ->
                        SearchResultCard(
                            city = city,
                            onClick = {
                                keyboard?.hide()
                                onCitySelected(city)
                                onQueryChange("")
                                searching = false
                            },
                        )
                    }
                } else {
                    item(key = "fixed_location_card") {
                        val locCity = state.locationCity
                        if (locCity != null) {
                            CitySummaryCard(
                                city = locCity,
                                isLocationCard = true,
                                state = state,
                                clockTick = clockTick,
                                canDelete = false,
                                onRemove = null,
                                onClick = onLocationSelected,
                            )
                        } else {
                            UnlocatedCard(onClick = onLocationSelected)
                        }
                    }
                    item(key = "saved_cities_header") {
                        Text(
                            text = "我的收藏",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MutedInk,
                            modifier = Modifier.padding(start = 6.dp, bottom = 2.dp),
                        )
                    }
                    if (state.cities.isEmpty()) {
                        item(key = "empty_saved_hint") {
                            Text(
                                text = "暂无收藏城市，点击右上角搜索添加",
                                fontSize = 14.sp,
                                color = MutedInk,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                            )
                        }
                    }
                    itemsIndexed(state.cities, key = { _, city -> "saved_${city.id}" }) { _, city ->
                        CitySummaryCard(
                            city = city,
                            isLocationCard = false,
                            state = state,
                            clockTick = clockTick,
                            canDelete = true,
                            onRemove = { onRemoveCity(city) },
                            isDeleteRevealed = revealedDeleteId == city.id,
                            onRevealDelete = { revealedDeleteId = city.id },
                            onDismissDelete = { if (revealedDeleteId == city.id) revealedDeleteId = null },
                            onClick = {
                                revealedDeleteId = null
                                onCitySelected(city)
                                onQueryChange("")
                            },
                        )
                    }
                    item {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "轻点卡片切换城市 · 长按卡片显示删除按钮",
                            fontSize = 12.sp,
                            color = MutedInk,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "天气数据：${state.weatherSource.displayName}",
                            fontSize = 12.sp,
                            color = MutedInk,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

private fun cityLocalClockLabel(city: City, reportTz: String?): String {
    return try {
        val zone = ZoneId.of(reportTz ?: city.timezone ?: "Asia/Shanghai")
        val now = ZonedDateTime.now(zone)
        val weekday = when (now.dayOfWeek.value) {
            1 -> "周一"
            2 -> "周二"
            3 -> "周三"
            4 -> "周四"
            5 -> "周五"
            6 -> "周六"
            else -> "周日"
        }
        now.format(DateTimeFormatter.ofPattern("M月d日")) + " $weekday " + now.format(DateTimeFormatter.ofPattern("HH:mm"))
    } catch (_: Exception) {
        ""
    }
}

private fun cityRegionSubtitle(city: City): String {
    val parts = listOfNotNull(
        city.admin1?.takeIf { it.isNotBlank() && it != city.name },
        city.country?.takeIf { it.isNotBlank() },
    ).distinct()
    return if (parts.isNotEmpty()) parts.joinToString(", ") else city.subtitle.replace(" · ", ", ")
}

@Composable
private fun CitySummaryCard(
    city: City,
    isLocationCard: Boolean,
    state: WeatherUiState,
    clockTick: Long,
    canDelete: Boolean,
    onRemove: (() -> Unit)?,
    onClick: () -> Unit,
    isDeleteRevealed: Boolean = false,
    onRevealDelete: (() -> Unit)? = null,
    onDismissDelete: () -> Unit = {},
) {
    val report = state.cityReports[city.id]
        ?: state.report?.takeIf { it.city.id == city.id }
    val current = report?.current
    val condition = current?.condition ?: WeatherCondition.PARTLY_CLOUDY
    val isDay = current?.isDay ?: true
    val high = report?.daily?.firstOrNull()?.maxTemp
    val low = report?.daily?.firstOrNull()?.minTemp
    val clockLabel = remember(city.id, report?.timezone, clockTick) {
        cityLocalClockLabel(city, report?.timezone)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(CardSurface)
            .border(0.7.dp, CardBorder, RoundedCornerShape(28.dp))
            .combinedClickable(
                onClick = { if (isDeleteRevealed) onDismissDelete() else onClick() },
                onLongClick = { onRevealDelete?.invoke() },
            )
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isLocationCard) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = "当前位置",
                        tint = PrimaryInk,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = city.name,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                )
            }
            if (clockLabel.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(text = clockLabel, fontSize = 15.sp, color = MutedInk, maxLines = 1)
            }
        }

        Spacer(Modifier.width(12.dp))

        Box(contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.graphicsLayer { alpha = if (isDeleteRevealed && onRemove != null) 0f else 1f },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WeatherConditionIcon(
                        condition = condition,
                        isDay = isDay,
                        modifier = Modifier.size(42.dp),
                        colorFilter = ColorFilter.tint(IconTint),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = current?.let { state.temperatureUnit.format(it.temperature) } ?: "--°",
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (high != null && low != null) {
                        "${state.temperatureUnit.format(high)} / ${state.temperatureUnit.format(low)}"
                    } else {
                        "--° / --°"
                    },
                    fontSize = 14.sp,
                    color = MutedInk,
                    maxLines = 1,
                )
            }
            if (isDeleteRevealed && onRemove != null) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(enabled = canDelete) {
                            onDismissDelete()
                            onRemove()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = if (canDelete) "删除城市" else "至少保留一个收藏城市",
                        tint = if (canDelete) Color(0xFFFF3B30) else Color(0xFFFF3B30).copy(alpha = 0.35f),
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun UnlocatedCard(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(CardSurface)
            .border(0.7.dp, CardBorder, RoundedCornerShape(28.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.LocationOn,
            contentDescription = "当前位置",
            tint = PrimaryInk,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(6.dp))
        Column {
            Text("当前位置", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(Modifier.height(4.dp))
            Text("点击获取当前位置天气", fontSize = 15.sp, color = MutedInk)
        }
    }
}

@Composable
private fun SearchResultCard(city: City, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(CardSurface)
            .border(0.7.dp, CardBorder, RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Text(city.name, color = PrimaryInk, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        val sub = cityRegionSubtitle(city)
        if (sub.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(sub, color = MutedInk, fontSize = 14.sp)
        }
    }
}
