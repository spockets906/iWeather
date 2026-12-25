package io.github.spockets906.iweather.ui.screen

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.spockets906.iweather.core.model.TemperatureUnit
import io.github.spockets906.iweather.data.local.FontMode
import io.github.spockets906.iweather.data.local.FontSettings
import io.github.spockets906.iweather.data.repository.WeatherSource
import kotlinx.coroutines.launch

private const val PAGE_MAIN = 0
private const val PAGE_SOURCE = 1
private const val PAGE_FONT = 2

private val SettingsBg = Color(0xFF1C1C1E)
private val SettingsCardBg = Color(0xFF2C2C2E)
private val SettingsFieldBg = Color(0xFF3A3A3C)
private val SettingsBlue = Color(0xFF0A84FF)
private val SettingsSecondary = Color(0xFF9A9AA0)
private val SettingsFooterInk = Color(0xFF8E8E93)
private val SettingsDivider = Color(0x1AFFFFFF)
private val SettingsChevronTint = Color(0x66FFFFFF)

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    weatherSource: WeatherSource = WeatherSource.XIAOMI,
    onSelectWeatherSource: (WeatherSource) -> Unit = {},
    caiyunApiKey: String = "",
    onCaiyunApiKeyChange: (String) -> Unit = {},
    fontSettings: FontSettings = FontSettings(),
    onSelectFontMode: (FontMode) -> Unit = {},
    onImportFont: (Uri) -> Unit = {},
    onDeleteCustomFont: () -> Unit = {},
    temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    onSelectUnit: (TemperatureUnit) -> Unit = {},
    onRefreshWeather: () -> Unit = {},
) {
    var page by rememberSaveable { mutableIntStateOf(PAGE_MAIN) }

    BackHandler(enabled = page != PAGE_MAIN) { page = PAGE_MAIN }

    when (page) {
        PAGE_SOURCE -> WeatherSourceSettingsPage(
            weatherSource = weatherSource,
            onSelect = onSelectWeatherSource,
            caiyunApiKey = caiyunApiKey,
            onCaiyunApiKeyChange = onCaiyunApiKeyChange,
            onBack = { page = PAGE_MAIN },
            onDone = onBack,
        )
        PAGE_FONT -> FontSettingsPage(
            fontSettings = fontSettings,
            onSelectFontMode = onSelectFontMode,
            onImportFont = onImportFont,
            onDeleteCustomFont = onDeleteCustomFont,
            onBack = { page = PAGE_MAIN },
            onDone = onBack,
        )
        else -> SettingsScaffold(
            title = "设置",
            onBack = onBack,
            onDone = onBack,
        ) {
            Spacer(Modifier.height(22.dp))
            SettingsGroupCard {
                SettingsNavRow(title = "字体设置", value = fontSettings.displayLabel) { page = PAGE_FONT }
            }

            SettingsGroupLabel("温度单位")
            SettingsGroupCard {
                SettingsCheckRow(title = "摄氏度 °C", checked = temperatureUnit == TemperatureUnit.CELSIUS) {
                    onSelectUnit(TemperatureUnit.CELSIUS)
                }
                SettingsInsetDivider()
                SettingsCheckRow(title = "华氏度 °F", checked = temperatureUnit == TemperatureUnit.FAHRENHEIT) {
                    onSelectUnit(TemperatureUnit.FAHRENHEIT)
                }
            }

            SettingsGroupLabel("数据")
            SettingsGroupCard {
                SettingsNavRow(title = "天气数据源", value = weatherSource.displayName) { page = PAGE_SOURCE }
                SettingsInsetDivider()
                SettingsPlainRow(title = "刷新天气数据", onClick = onRefreshWeather)
            }
            SettingsFooter("天气数据源支持小米天气、Open-Meteo 和彩云天气；彩云天气需填入 API Key 后使用。切换后立即重新加载数据，无真实数据的指标显示 --。")
        }
    }
}

@Composable
private fun SettingsScaffold(
    title: String,
    onBack: (() -> Unit)?,
    onDone: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsBg),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(60.dp)
                .padding(horizontal = 16.dp),
        ) {
            if (onBack != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onBack)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "返回",
                        tint = SettingsBlue,
                        modifier = Modifier.size(26.dp),
                    )
                    Text(text = "返回", fontSize = 17.sp, color = SettingsBlue)
                }
            }
            Text(
                text = title,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.align(Alignment.Center),
            )
            Text(
                text = "完成",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = SettingsBlue,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onDone)
                    .padding(horizontal = 4.dp, vertical = 8.dp),
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 36.dp),
            content = content,
        )
    }
}

@Composable
private fun SettingsGroupLabel(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        color = SettingsSecondary,
        modifier = Modifier.padding(start = 4.dp, top = 26.dp, bottom = 9.dp),
    )
}

@Composable
private fun SettingsFooter(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        lineHeight = 20.sp,
        color = SettingsFooterInk,
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 13.dp),
    )
}

@Composable
private fun SettingsGroupCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SettingsCardBg),
        content = content,
    )
}

@Composable
private fun SettingsInsetDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp)
            .height(0.5.dp)
            .background(SettingsDivider),
    )
}

@Composable
private fun SettingsCheckRow(title: String, checked: Boolean, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, fontSize = 17.sp, color = Color.White, modifier = Modifier.weight(1f))
        if (checked) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = SettingsBlue,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun SettingsNavRow(title: String, value: String? = null, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 17.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, fontSize = 17.sp, color = Color.White, modifier = Modifier.weight(1f))
        if (value != null) {
            Text(text = value, fontSize = 17.sp, color = SettingsSecondary)
            Spacer(Modifier.width(4.dp))
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = SettingsChevronTint,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun SettingsPlainRow(title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 17.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = title, fontSize = 17.sp, color = Color.White)
    }
}

@Composable
private fun FontOptionRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onDelete: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 17.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = SettingsSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (checked) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = SettingsBlue,
                modifier = Modifier.size(22.dp),
            )
        }
        if (onDelete != null) {
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "删除自定义字体",
                    tint = Color(0xFFFF453A),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun FontSettingsPage(
    fontSettings: FontSettings,
    onSelectFontMode: (FontMode) -> Unit,
    onImportFont: (Uri) -> Unit,
    onDeleteCustomFont: () -> Unit,
    onBack: () -> Unit,
    onDone: () -> Unit,
) {
    val fontLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) onImportFont(uri)
    }

    SettingsScaffold(
        title = "字体设置",
        onBack = onBack,
        onDone = onDone,
    ) {
        Spacer(Modifier.height(22.dp))
        SettingsGroupCard {
            FontOptionRow(
                title = "Google Sans",
                subtitle = "内置 Google Sans Flex 开源字体",
                checked = fontSettings.mode == FontMode.GOOGLE_SANS,
            ) { onSelectFontMode(FontMode.GOOGLE_SANS) }
            SettingsInsetDivider()
            FontOptionRow(
                title = "跟随系统字体",
                subtitle = "使用当前手机系统的默认字体",
                checked = fontSettings.mode == FontMode.SYSTEM,
            ) { onSelectFontMode(FontMode.SYSTEM) }
            if (fontSettings.customFontPath != null) {
                SettingsInsetDivider()
                FontOptionRow(
                    title = fontSettings.customFontName ?: "自定义字体",
                    subtitle = "已导入的自定义字体",
                    checked = fontSettings.mode == FontMode.CUSTOM,
                    onDelete = onDeleteCustomFont,
                ) { onSelectFontMode(FontMode.CUSTOM) }
            }
            SettingsInsetDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { fontLauncher.launch(arrayOf("*/*")) }
                    .padding(horizontal = 20.dp, vertical = 17.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "+  导入自定义字体 (.ttf / .otf)",
                    fontSize = 16.sp,
                    color = SettingsBlue,
                )
            }
        }
        SettingsFooter("Google Sans Flex 基于 SIL Open Font License 1.1 开源协议，仅包含拉丁字母与数字，中文会自动使用系统字体显示。导入的 .ttf / .otf 字体保存在应用内部，切换后立即在首页、城市列表与详情图表中全局生效，重启后依然保留。")
    }
}

@Composable
private fun WeatherSourceSettingsPage(
    weatherSource: WeatherSource,
    onSelect: (WeatherSource) -> Unit,
    caiyunApiKey: String,
    onCaiyunApiKeyChange: (String) -> Unit,
    onBack: () -> Unit,
    onDone: () -> Unit,
) {
    val sources = listOf(WeatherSource.XIAOMI, WeatherSource.OPEN_METEO, WeatherSource.CAIYUN)
    var keyInput by rememberSaveable(caiyunApiKey) { mutableStateOf(caiyunApiKey) }
    var keyEditing by rememberSaveable(caiyunApiKey) { mutableStateOf(caiyunApiKey.isBlank()) }
    val scope = rememberCoroutineScope()
    val keyBringIntoView = remember { BringIntoViewRequester() }
    val saveKey: () -> Unit = {
        onCaiyunApiKeyChange(keyInput)
        if (keyInput.isNotBlank()) {
            keyEditing = false
        }
    }

    SettingsScaffold(
        title = "天气源设置",
        onBack = onBack,
        onDone = onDone,
    ) {
        Spacer(Modifier.height(22.dp))
        SettingsGroupCard {
            sources.forEachIndexed { index, source ->
                if (index > 0) SettingsInsetDivider()
                SettingsCheckRow(
                    title = source.displayName,
                    checked = weatherSource == source,
                    onClick = { onSelect(source) },
                    onLongClick = if (source == WeatherSource.CAIYUN) {
                        {
                            keyInput = caiyunApiKey
                            keyEditing = true
                            scope.launch {
                                withFrameNanos { }
                                withFrameNanos { }
                                keyBringIntoView.bringIntoView()
                            }
                        }
                    } else null,
                )
            }
        }
        SettingsFooter(
            if (caiyunApiKey.isNotBlank() && !keyEditing) {
                "选择后立即切换当前天气数据源并刷新全部城市数据。彩云 API Key 已保存，长按「彩云天气」可更换。"
            } else {
                "选择后立即切换当前天气数据源并刷新全部城市数据，选择会自动保存。"
            },
        )

        if (keyEditing) {
            SettingsGroupLabel("彩云天气 API Key")
            Column(modifier = Modifier.bringIntoViewRequester(keyBringIntoView)) {
                SettingsGroupCard {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicTextField(
                            value = keyInput,
                            onValueChange = { keyInput = it },
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SettingsFieldBg)
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            singleLine = true,
                            textStyle = androidx.compose.material3.LocalTextStyle.current.copy(color = Color.White, fontSize = 14.sp),
                            cursorBrush = SolidColor(SettingsBlue),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { saveKey() }),
                            decorationBox = { inner ->
                                if (keyInput.isEmpty()) {
                                    Text("填写 API Key（Token）", color = SettingsSecondary, fontSize = 14.sp)
                                }
                                inner()
                            },
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(SettingsBlue)
                                .clickable(onClick = saveKey)
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("保存", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                SettingsFooter("填入彩云控制台获取的 Token，保存后输入框会自动隐藏；选择彩云天气即可使用。")
            }
        }
    }
}
