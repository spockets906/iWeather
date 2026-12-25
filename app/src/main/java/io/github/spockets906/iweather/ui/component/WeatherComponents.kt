package io.github.spockets906.iweather.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.spockets906.iweather.R
import io.github.spockets906.iweather.core.model.WeatherCondition

val CardWhite: Color = Color(0x24FFFFFF)
val CardBorder: Color = Color(0x38FFFFFF)
val SecondaryText: Color = Color(0xCCFFFFFF)
val SunYellow: Color = Color(0xFFFFD60A)
val RainBlue: Color = Color(0xFF64B5F6)

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    header: String? = null,
    headerIcon: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = CardWhite,
        border = BorderStroke(0.7.dp, CardBorder),
        contentColor = Color.White,
    ) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
            content = {
                if (header != null) {
                    Row {
                        headerIcon?.invoke()
                        if (headerIcon != null) Spacer(Modifier.width(5.dp))
                        Text(
                            text = header,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = SecondaryText,
                            letterSpacing = 0.5.sp,
                        )
                    }
                    Spacer(Modifier.size(10.dp))
                }
                content()
            },
        )
    }
}

@Composable
fun WeatherConditionIcon(
    condition: WeatherCondition,
    isDay: Boolean,
    modifier: Modifier = Modifier,
    isFilled: Boolean = true,
    colorFilter: ColorFilter? = null,
) {
    Image(
        painter = painterResource(id = weatherIconRes(condition, isDay, isFilled)),
        contentDescription = condition.label,
        modifier = modifier,
        contentScale = ContentScale.Fit,
        colorFilter = colorFilter,
    )
}

// Maps our WMO conditions onto WeatherUI's conditionIcon(isDaylight:isFilled:) symbols and palettes.
private fun weatherIconRes(condition: WeatherCondition, isDay: Boolean, isFilled: Boolean): Int = when (condition) {
    WeatherCondition.CLEAR, WeatherCondition.MOSTLY_CLEAR ->
        if (isFilled) (if (isDay) R.drawable.ic_wx_sun_max_fill else R.drawable.ic_wx_moon_stars_fill)
        else (if (isDay) R.drawable.ic_wx_sun_max else R.drawable.ic_wx_moon_stars)
    WeatherCondition.PARTLY_CLOUDY ->
        if (isFilled) (if (isDay) R.drawable.ic_wx_cloud_sun_fill else R.drawable.ic_wx_cloud_moon_fill)
        else (if (isDay) R.drawable.ic_wx_cloud_sun else R.drawable.ic_wx_cloud_moon)
    WeatherCondition.MOSTLY_CLOUDY, WeatherCondition.OVERCAST ->
        if (isFilled) R.drawable.ic_wx_cloud_fill else R.drawable.ic_wx_cloud
    WeatherCondition.FOG ->
        if (isFilled) R.drawable.ic_wx_cloud_fog_fill else R.drawable.ic_wx_cloud_fog
    WeatherCondition.DRIZZLE ->
        if (isFilled) (if (isDay) R.drawable.ic_wx_cloud_drizzle_fill else R.drawable.ic_wx_cloud_moon_rain_fill)
        else (if (isDay) R.drawable.ic_wx_cloud_drizzle else R.drawable.ic_wx_cloud_moon_rain)
    WeatherCondition.FREEZING_DRIZZLE ->
        if (isFilled) R.drawable.ic_wx_cloud_drizzle_fill else R.drawable.ic_wx_cloud_drizzle
    WeatherCondition.RAIN ->
        if (isFilled) R.drawable.ic_wx_cloud_rain_fill else R.drawable.ic_wx_cloud_rain
    WeatherCondition.HEAVY_RAIN ->
        if (isFilled) R.drawable.ic_wx_cloud_heavyrain_fill else R.drawable.ic_wx_cloud_heavyrain
    WeatherCondition.RAIN_SHOWERS ->
        if (isFilled) R.drawable.ic_wx_cloud_sun_rain_fill else R.drawable.ic_wx_cloud_sun_rain
    WeatherCondition.FREEZING_RAIN ->
        if (isFilled) R.drawable.ic_wx_cloud_sleet_fill else R.drawable.ic_wx_cloud_sleet
    WeatherCondition.SNOW, WeatherCondition.SNOW_SHOWERS ->
        R.drawable.ic_wx_snowflake
    WeatherCondition.HEAVY_SNOW ->
        if (isFilled) R.drawable.ic_wx_cloud_snow_fill else R.drawable.ic_wx_cloud_snow
    WeatherCondition.THUNDERSTORM ->
        if (isFilled) R.drawable.ic_wx_cloud_bolt_rain_fill else R.drawable.ic_wx_cloud_bolt_rain
    WeatherCondition.THUNDERSTORM_HAIL ->
        if (isFilled) R.drawable.ic_wx_cloud_hail_fill else R.drawable.ic_wx_cloud_hail
    WeatherCondition.UNKNOWN ->
        if (isFilled) R.drawable.ic_wx_sun_max_fill else R.drawable.ic_wx_sun_max
}
