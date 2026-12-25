package io.github.spockets906.iweather.ui.theme

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.spockets906.iweather.R

@OptIn(ExperimentalTextApi::class)
val GoogleSansFontFamily: FontFamily = FontFamily(
    ((100..900 step 10) + 140).sorted().distinct().map { w ->
        Font(
            resId = R.font.google_sans_flex_regular,
            weight = FontWeight(w),
            variationSettings = FontVariation.Settings(FontVariation.weight(w)),
        )
    },
)

private val WeatherColors = darkColorScheme(
    primary = Color.White,
    onPrimary = Color(0xFF1B2A4A),
    primaryContainer = Color(0xFF2E4C7E),
    onPrimaryContainer = Color.White,
    background = Color(0xFF142A50),
    onBackground = Color.White,
    surface = Color(0xFF243B67),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF315080),
    onSurfaceVariant = Color(0xFFD8E2F3),
)

private fun Typography.withFamily(family: FontFamily) = copy(
    displayLarge = displayLarge.copy(fontFamily = family),
    displayMedium = displayMedium.copy(fontFamily = family),
    displaySmall = displaySmall.copy(fontFamily = family),
    headlineLarge = headlineLarge.copy(fontFamily = family),
    headlineMedium = headlineMedium.copy(fontFamily = family),
    headlineSmall = headlineSmall.copy(fontFamily = family),
    titleLarge = titleLarge.copy(fontFamily = family),
    titleMedium = titleMedium.copy(fontFamily = family),
    titleSmall = titleSmall.copy(fontFamily = family),
    bodyLarge = bodyLarge.copy(fontFamily = family),
    bodyMedium = bodyMedium.copy(fontFamily = family),
    bodySmall = bodySmall.copy(fontFamily = family),
    labelLarge = labelLarge.copy(fontFamily = family),
    labelMedium = labelMedium.copy(fontFamily = family),
    labelSmall = labelSmall.copy(fontFamily = family),
)

val WeatherTypography = Typography(
    displayLarge = TextStyle(fontWeight = FontWeight.Light, fontSize = 96.sp, letterSpacing = (-2).sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 34.sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 28.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 20.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 17.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 13.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp),
).withFamily(GoogleSansFontFamily)

@Composable
fun IWeatherTheme(
    fontFamily: FontFamily = GoogleSansFontFamily,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = WeatherColors,
        typography = WeatherTypography.withFamily(fontFamily),
    ) {
        CompositionLocalProvider(
            LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = fontFamily),
            content = content,
        )
    }
}
