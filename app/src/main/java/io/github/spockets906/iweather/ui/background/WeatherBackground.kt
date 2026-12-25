package io.github.spockets906.iweather.ui.background

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import io.github.spockets906.iweather.core.model.WeatherCondition
import io.github.spockets906.iweather.ui.background.engine.WeatherDynamicBackground

@Composable
fun WeatherBackground(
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
    blurRadiusPx: Float = 0f,
    crossfadeToken: Int = 0,
    crossfadeDurationMs: Int = 520,
    content: @Composable BoxScope.() -> Unit,
) {
    val resolved = condition ?: WeatherCondition.CLEAR
    val fallbackBrush = Brush.verticalGradient(paletteFor(resolved, isDay))

    Box(modifier = modifier.fillMaxSize().background(fallbackBrush)) {
        WeatherDynamicBackground(
            condition = resolved,
            isDay = isDay,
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
            blurRadiusPx = blurRadiusPx,
            crossfadeToken = crossfadeToken,
            crossfadeDurationMs = crossfadeDurationMs,
            modifier = Modifier.fillMaxSize(),
        )
        content()
    }
}

private fun paletteFor(condition: WeatherCondition, isDay: Boolean): List<Color> {
    if (!isDay) {
        return when (condition) {
            WeatherCondition.CLEAR, WeatherCondition.MOSTLY_CLEAR ->
                listOf(Color(0xFF0B1533), Color(0xFF1A2F5A), Color(0xFF2B4372))
            WeatherCondition.THUNDERSTORM, WeatherCondition.THUNDERSTORM_HAIL ->
                listOf(Color(0xFF151A29), Color(0xFF262D40), Color(0xFF363D52))
            WeatherCondition.RAIN, WeatherCondition.HEAVY_RAIN, WeatherCondition.RAIN_SHOWERS ->
                listOf(Color(0xFF172235), Color(0xFF2B3B54), Color(0xFF435673))
            else ->
                listOf(Color(0xFF1B243B), Color(0xFF313D58), Color(0xFF4B5873))
        }
    }
    return when (condition) {
        WeatherCondition.CLEAR, WeatherCondition.MOSTLY_CLEAR ->
            listOf(Color(0xFF1E68C8), Color(0xFF3E8BE0), Color(0xFF78B8EE))
        WeatherCondition.PARTLY_CLOUDY, WeatherCondition.MOSTLY_CLOUDY ->
            listOf(Color(0xFF3C74B8), Color(0xFF6698C9), Color(0xFF9FC2DE))
        WeatherCondition.OVERCAST, WeatherCondition.FOG ->
            listOf(Color(0xFF5D7188), Color(0xFF7F93A7), Color(0xFFA8B5C2))
        WeatherCondition.RAIN, WeatherCondition.HEAVY_RAIN, WeatherCondition.RAIN_SHOWERS,
        WeatherCondition.DRIZZLE, WeatherCondition.FREEZING_DRIZZLE, WeatherCondition.FREEZING_RAIN ->
            listOf(Color(0xFF33475E), Color(0xFF526982), Color(0xFF7890A7))
        WeatherCondition.THUNDERSTORM, WeatherCondition.THUNDERSTORM_HAIL ->
            listOf(Color(0xFF273244), Color(0xFF414E65), Color(0xFF606F84))
        WeatherCondition.SNOW, WeatherCondition.HEAVY_SNOW, WeatherCondition.SNOW_SHOWERS ->
            listOf(Color(0xFF56789E), Color(0xFF86A8C9), Color(0xFFC2D7E9))
        else ->
            listOf(Color(0xFF2B74C9), Color(0xFF5E9CE0), Color(0xFF9BC7F0))
    }
}
