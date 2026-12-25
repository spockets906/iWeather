package io.github.spockets906.iweather.ui.background.engine

import android.opengl.GLSurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.spockets906.iweather.core.model.WeatherCondition

@Composable
fun WeatherDynamicBackground(
    condition: WeatherCondition,
    isDay: Boolean,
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
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val fallbackColors = remember(condition, isDay) { fallbackPalette(condition, isDay) }
    val renderer = remember {
        WeatherGLRenderer(
            context = context.applicationContext,
            initialCondition = condition,
            initialIsDay = isDay,
            initialCloudCoverPercent = cloudCoverPercent,
            initialWindSpeedKmh = windSpeedKmh,
        ).also { it.updateTimeConfig(hour, sunriseHour, sunsetHour, timeZone, moonPhase, latitude, longitude) }
    }
    val glView = remember(context) {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(3)
            setEGLConfigChooser(8, 8, 8, 8, 0, 0)
            preserveEGLContextOnPause = true
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    val lastCrossfadeToken = remember { intArrayOf(crossfadeToken) }
    SideEffect {
        renderer.setBlurRadiusPx(blurRadiusPx)
        if (crossfadeToken != lastCrossfadeToken[0]) {
            lastCrossfadeToken[0] = crossfadeToken
            renderer.crossfadeToState(
                condition, isDay, cloudCoverPercent, windSpeedKmh, precipitationMm,
                hour, sunriseHour, sunsetHour, timeZone, moonPhase, latitude, longitude,
                crossfadeDurationMs.toFloat(),
            )
        } else {
            renderer.updateState(condition, isDay, cloudCoverPercent, windSpeedKmh, precipitationMm)
            renderer.updateTimeConfig(hour, sunriseHour, sunsetHour, timeZone, moonPhase, latitude, longitude)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Compose gradient under the GL surface prevents black/white flashes before the first GL frame.
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(fallbackColors))
        )

        DisposableEffect(lifecycleOwner, glView) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> glView.onResume()
                    Lifecycle.Event.ON_PAUSE -> glView.onPause()
                    else -> {}
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                glView.onResume()
            }
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                try {
                    glView.onPause()
                } catch (_: Exception) {
                }
            }
        }

        AndroidView(
            factory = { glView },
            update = { },
            modifier = Modifier.matchParentSize(),
        )
    }
}

private fun fallbackPalette(condition: WeatherCondition, isDay: Boolean): List<Color> {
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
