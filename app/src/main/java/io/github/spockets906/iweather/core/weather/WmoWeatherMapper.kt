package io.github.spockets906.iweather.core.weather

import io.github.spockets906.iweather.core.model.WeatherCondition

object WmoWeatherMapper {
    fun toCondition(code: Int): WeatherCondition = when (code) {
        0 -> WeatherCondition.CLEAR
        1 -> WeatherCondition.MOSTLY_CLEAR
        2 -> WeatherCondition.PARTLY_CLOUDY
        3 -> WeatherCondition.MOSTLY_CLOUDY
        45, 48 -> WeatherCondition.FOG
        51, 53, 55, 56 -> WeatherCondition.DRIZZLE
        57 -> WeatherCondition.FREEZING_DRIZZLE
        61, 80 -> WeatherCondition.RAIN
        63, 81 -> WeatherCondition.RAIN
        65, 82 -> WeatherCondition.HEAVY_RAIN
        66, 67 -> WeatherCondition.FREEZING_RAIN
        71, 77, 85 -> WeatherCondition.SNOW
        73, 86 -> WeatherCondition.HEAVY_SNOW
        75 -> WeatherCondition.HEAVY_SNOW
        95 -> WeatherCondition.THUNDERSTORM
        96, 99 -> WeatherCondition.THUNDERSTORM_HAIL
        else -> WeatherCondition.UNKNOWN
    }

    fun label(code: Int): String = toCondition(code).label
}
