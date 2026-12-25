package io.github.spockets906.iweather.ui.background

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.spockets906.iweather.BuildConfig
import io.github.spockets906.iweather.core.model.WeatherCondition
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object ScenePreviewDebug {
    private val _preview = MutableStateFlow<Pair<WeatherCondition, Boolean>?>(null)
    val preview: StateFlow<Pair<WeatherCondition, Boolean>?> = _preview

    private val _previewHour = MutableStateFlow<Float?>(null)
    val previewHour: StateFlow<Float?> = _previewHour

    private val _panelVisible = MutableStateFlow(false)
    val panelVisible: StateFlow<Boolean> = _panelVisible

    val tagOverride = MutableStateFlow<Int?>(null)
    val debugWind = MutableStateFlow(false)
    val precipSizeScale = MutableStateFlow(1f)
    val precipDensityScale = MutableStateFlow(1f)
    val feelsDiffOffset = MutableStateFlow<Int?>(null)

    private val _cleanBg = MutableStateFlow(false)
    val cleanBg: StateFlow<Boolean> = _cleanBg

    private val _moonPhase = MutableStateFlow<Int?>(null)
    val moonPhase: StateFlow<Int?> = _moonPhase

    val cityTimeZone = MutableStateFlow<String?>(null)

    private class SceneOption(val label: String, val cond: WeatherCondition, val tag: Int? = null)

    private val options = listOf(
        SceneOption("晴", WeatherCondition.CLEAR),
        SceneOption("大部晴朗", WeatherCondition.MOSTLY_CLEAR),
        SceneOption("局部多云", WeatherCondition.PARTLY_CLOUDY),
        SceneOption("阴", WeatherCondition.OVERCAST),
        SceneOption("雨", WeatherCondition.RAIN),
        SceneOption("雪", WeatherCondition.SNOW),
        SceneOption("雷暴", WeatherCondition.THUNDERSTORM),
        SceneOption("雾", WeatherCondition.FOG),
    )

    private val extraOptions = listOf(
        SceneOption("快雪", WeatherCondition.SNOW, tag = 2),
        SceneOption("雨夹雪", WeatherCondition.FREEZING_RAIN, tag = 24),
        SceneOption("冰雹", WeatherCondition.THUNDERSTORM_HAIL),
    )

    private val rainConds = setOf(
        WeatherCondition.DRIZZLE, WeatherCondition.FREEZING_DRIZZLE, WeatherCondition.RAIN,
        WeatherCondition.FREEZING_RAIN, WeatherCondition.HEAVY_RAIN, WeatherCondition.RAIN_SHOWERS,
        WeatherCondition.THUNDERSTORM,
    )
    private val snowConds = setOf(
        WeatherCondition.SNOW, WeatherCondition.HEAVY_SNOW, WeatherCondition.SNOW_SHOWERS,
    )

    fun handleIntent(context: Context, intent: Intent?) {
        if (!BuildConfig.DEBUG || intent == null) return
        intent.getStringExtra("debug_condition")?.let { name ->
            val cond = runCatching { WeatherCondition.valueOf(name.uppercase()) }
                .getOrDefault(WeatherCondition.CLEAR)
            _preview.value = cond to intent.getBooleanExtra("debug_is_day", true)
        }
        if (intent.hasExtra("debug_hour")) {
            val raw = intent.extras?.get("debug_hour")
            val h = when (raw) {
                is Number -> raw.toFloat()
                is String -> raw.toFloatOrNull()
                else -> null
            }
            _previewHour.value = h
        }
        if (intent.hasExtra("debug_moon_phase")) {
            val raw = intent.extras?.get("debug_moon_phase")
            val m = when (raw) {
                is Number -> raw.toInt()
                is String -> raw.toIntOrNull()
                else -> null
            }
            _moonPhase.value = m?.coerceIn(0, 27)
        }
        if (intent.hasExtra("debug_clean_bg")) {
            _cleanBg.value = intent.getBooleanExtra("debug_clean_bg", false)
        }
        if (intent.hasExtra("debug_wind")) {
            debugWind.value = intent.getBooleanExtra("debug_wind", false)
        }
        if (intent.hasExtra("debug_tag")) {
            val t = when (val raw = intent.extras?.get("debug_tag")) {
                is Number -> raw.toInt()
                is String -> raw.toIntOrNull() ?: -1
                else -> -1
            }
            tagOverride.value = if (t >= 0) t else null
        }
        if (intent.hasExtra("debug_precip_size")) {
            val v = intent.extras?.get("debug_precip_size")?.let { (it as? Number)?.toFloat() ?: it.toString().toFloatOrNull() }
            if (v != null) precipSizeScale.value = v.coerceIn(0.2f, 3f)
        }
        if (intent.hasExtra("debug_precip_density")) {
            val v = intent.extras?.get("debug_precip_density")?.let { (it as? Number)?.toFloat() ?: it.toString().toFloatOrNull() }
            if (v != null) precipDensityScale.value = v.coerceIn(0.2f, 3f)
        }
        if (intent.hasExtra("debug_feels_diff")) {
            val raw = intent.extras?.get("debug_feels_diff")
            val v = when (raw) {
                is Number -> raw.toInt()
                is String -> raw.toIntOrNull()
                else -> null
            }
            feelsDiffOffset.value = v?.coerceIn(-20, 20)
        }
        if (intent.getBooleanExtra("debug_clear_preview", false)) {
            tagOverride.value = null
            debugWind.value = false
            precipSizeScale.value = 1f
            precipDensityScale.value = 1f
            feelsDiffOffset.value = null
            _preview.value = null
            _previewHour.value = null
            _moonPhase.value = null
            _cleanBg.value = false
        }
        if (intent.hasExtra("debug_scene_panel")) {
            _panelVisible.value = intent.getBooleanExtra("debug_scene_panel", false)
        }
    }

    @Composable
    fun PreviewBar(modifier: Modifier = Modifier) {
        if (!BuildConfig.DEBUG) return
        val visible by panelVisible.collectAsStateWithLifecycle()
        val current by preview.collectAsStateWithLifecycle()
        if (!visible) {
            Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(
                    onClick = { _panelVisible.value = true },
                    modifier = Modifier.padding(vertical = 2.dp),
                ) {
                    Surface(
                        color = Color(0xB0141E2E),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Text(
                            text = "切换动态背景场景",
                            color = Color(0xFFEAF2FF),
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        )
                    }
                }
            }
            return
        }
        val curHour by _previewHour.collectAsStateWithLifecycle()
        val isDay = curHour?.let { it in 6f..17.99f } ?: (current?.second ?: true)

        Surface(
            modifier = modifier,
            color = Color(0xD9141E2E),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val curTag by tagOverride.collectAsStateWithLifecycle()
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    options.forEach { opt ->
                        val selected = current?.first == opt.cond && curTag == opt.tag
                        OptionChip(opt.label, selected) {
                            tagOverride.value = opt.tag
                            _preview.value = opt.cond to isDay
                        }
                    }
                }
                val windOn by debugWind.collectAsStateWithLifecycle()
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    extraOptions.forEach { opt ->
                        val selected = current?.first == opt.cond && curTag == opt.tag
                        OptionChip(opt.label, selected) {
                            tagOverride.value = opt.tag
                            _preview.value = opt.cond to isDay
                        }
                    }
                    OptionChip("风", windOn) { debugWind.value = !windOn }
                }
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val cityTz by cityTimeZone.collectAsStateWithLifecycle()
                        val shownHour = curHour ?: io.github.spockets906.iweather.ui.background.engine.WSolar.currentLocalHour(cityTz)
                        val totalMin = (shownHour * 60f).toInt() % 1440
                        Text(
                            text = "时刻 %02d:%02d".format(totalMin / 60, totalMin % 60) +
                                if (curHour == null) "（跟随真实时间）" else "",
                            color = Color(0xFFEAF2FF),
                            fontSize = 12.sp,
                        )
                        if (curHour != null) {
                            TextButton(
                                onClick = { _previewHour.value = null },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            ) {
                                Text("恢复跟随时间", color = Color(0xFF9FD0FF), fontSize = 12.sp)
                            }
                        }
                    }
                    Slider(
                        value = (curHour ?: io.github.spockets906.iweather.ui.background.engine.WSolar.currentLocalHour()).coerceIn(0f, 23.99f),
                        onValueChange = { _previewHour.value = it },
                        valueRange = 0f..23.99f,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(
                            "黎明 6.2" to 6.2f,
                            "早晨 8.5" to 8.5f,
                            "正午 12" to 12f,
                            "黄昏 17.8" to 17.8f,
                            "暮光 18.3" to 18.3f,
                            "夜晚 22" to 22f,
                        ).forEach { (label, h) ->
                            FilterChip(
                                selected = curHour != null && kotlin.math.abs(curHour!! - h) < 0.15f,
                                onClick = { _previewHour.value = h },
                                label = { Text(label, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color(0x22FFFFFF),
                                    labelColor = Color(0xFFF2F6FC),
                                    selectedContainerColor = Color(0xFF9FD0FF),
                                    selectedLabelColor = Color(0xFF0B1728),
                                ),
                            )
                        }
                    }
                }
                val curMoon by _moonPhase.collectAsStateWithLifecycle()
                val effMoon = curMoon ?: io.github.spockets906.iweather.ui.background.engine.WSolar.moonPhaseIndex()
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "月相：${io.github.spockets906.iweather.ui.background.engine.WSolar.moonPhaseName(effMoon)}" +
                                if (curMoon == null) "（真实月相）" else "",
                            color = Color(0xFFEAF2FF),
                            fontSize = 12.sp,
                        )
                        if (curMoon != null) {
                            TextButton(
                                onClick = { _moonPhase.value = null },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            ) {
                                Text("跟随真实月相", color = Color(0xFF9FD0FF), fontSize = 12.sp)
                            }
                        }
                    }
                    Slider(
                        value = effMoon.toFloat(),
                        onValueChange = {
                            _moonPhase.value = it.roundToInt().coerceIn(0, 27)
                        },
                        valueRange = 0f..27f,
                        steps = 26,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(
                            "新月" to 0,
                            "娥眉月" to 4,
                            "上弦月" to 7,
                            "盈凸月" to 11,
                            "满月" to 14,
                            "下弦月" to 21,
                            "残月" to 25,
                        ).forEach { (label, idx) ->
                            FilterChip(
                                selected = curMoon == idx,
                                onClick = { _moonPhase.value = idx },
                                label = { Text(label, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color(0x22FFFFFF),
                                    labelColor = Color(0xFFF2F6FC),
                                    selectedContainerColor = Color(0xFF9FD0FF),
                                    selectedLabelColor = Color(0xFF0B1728),
                                ),
                            )
                        }
                    }
                }
                val sizeScale by precipSizeScale.collectAsStateWithLifecycle()
                val densScale by precipDensityScale.collectAsStateWithLifecycle()
                val curCond = current?.first
                val isRainSel = curTag == 24 || (curTag == null && curCond in rainConds)
                val isSnowSel = curTag == 2 || curTag == 12 || (curTag == null && curCond in snowConds)
                if (isRainSel || isSnowSel) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = (if (isRainSel && isSnowSel) "雨雪" else if (isRainSel) "雨滴" else "雪花") +
                                    "大小 ${(sizeScale * 100).roundToInt()}%",
                                color = Color(0xFFEAF2FF),
                                fontSize = 12.sp,
                            )
                            if (sizeScale != 1f || densScale != 1f) {
                                TextButton(
                                    onClick = { precipSizeScale.value = 1f; precipDensityScale.value = 1f },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                ) {
                                    Text("重置调节", color = Color(0xFF9FD0FF), fontSize = 12.sp)
                                }
                            }
                        }
                        Slider(
                            value = sizeScale,
                            onValueChange = { precipSizeScale.value = it },
                            valueRange = 0.4f..2.5f,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = (if (isRainSel && !isSnowSel) "雨量" else if (isSnowSel && !isRainSel) "雪量" else "雨雪量") +
                                "（密度）${(densScale * 100).roundToInt()}%",
                            color = Color(0xFFEAF2FF),
                            fontSize = 12.sp,
                        )
                        Slider(
                            value = densScale,
                            onValueChange = { precipDensityScale.value = it },
                            valueRange = 0.2f..2.5f,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                val feelsDiff by feelsDiffOffset.collectAsStateWithLifecycle()
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (feelsDiff == null) "体感温差：跟随真实天气" else "体感温差：${if (feelsDiff!! > 0) "+" else ""}${feelsDiff}°（体感 - 实际）",
                            color = Color(0xFFEAF2FF),
                            fontSize = 12.sp,
                        )
                        if (feelsDiff != null) {
                            TextButton(
                                onClick = { feelsDiffOffset.value = null },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            ) {
                                Text("跟随真实", color = Color(0xFF9FD0FF), fontSize = 12.sp)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(
                            "真实" to null,
                            "-10°" to -10,
                            "-6°" to -6,
                            "-3°" to -3,
                            "-1°" to -1,
                            "0°" to 0,
                            "+1°" to 1,
                            "+3°" to 3,
                            "+6°" to 6,
                            "+10°" to 10,
                        ).forEach { (label, v) ->
                            OptionChip(label, feelsDiff == v) { feelsDiffOffset.value = v }
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = {
                        val cond = current?.first ?: WeatherCondition.CLEAR
                        _preview.value = cond to !isDay
                        _previewHour.value = if (isDay) 22f else 12f
                    }) {
                        Text(if (isDay) "当前白天 · 切夜晚" else "当前夜晚 · 切白天", color = Color.White, fontSize = 13.sp)
                    }
                    TextButton(onClick = {
                        tagOverride.value = null
                        debugWind.value = false
                        precipSizeScale.value = 1f
                        precipDensityScale.value = 1f
                        feelsDiffOffset.value = null
                        _preview.value = null; _previewHour.value = null; _moonPhase.value = null
                    }) {
                        Text("恢复真实天气", color = Color(0xFF9FD0FF), fontSize = 13.sp)
                    }
                    TextButton(onClick = { _panelVisible.value = false }) {
                        Text("收起", color = Color(0xFFB0BEC5), fontSize = 13.sp)
                    }
                }
            }
        }
    }

    @Composable
    private fun OptionChip(label: String, selected: Boolean, onClick: () -> Unit) {
        FilterChip(
            selected = selected,
            onClick = onClick,
            label = {
                Text(
                    label,
                    color = if (selected) Color(0xFF0B1728) else Color(0xFFF2F6FC),
                    fontSize = 13.sp,
                )
            },
            colors = FilterChipDefaults.filterChipColors(
                containerColor = Color(0x22FFFFFF),
                labelColor = Color(0xFFF2F6FC),
                selectedContainerColor = Color(0xFF9FD0FF),
                selectedLabelColor = Color(0xFF0B1728),
            ),
        )
    }
}
