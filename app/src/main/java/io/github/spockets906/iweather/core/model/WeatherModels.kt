package io.github.spockets906.iweather.core.model

import java.util.Locale

data class City(
    val id: String,
    val name: String,
    val admin1: String? = null,
    val country: String? = null,
    val latitude: Double,
    val longitude: Double,
    val timezone: String? = null,
) {
    val subtitle: String
        get() = listOfNotNull(admin1?.takeIf { it.isNotBlank() && it != name }, country?.takeIf { it.isNotBlank() })
            .distinct()
            .joinToString(" · ")

    companion object {
        fun createId(latitude: Double, longitude: Double): String =
            String.format(Locale.US, "%.3f,%.3f", latitude, longitude)
    }
}

enum class WeatherCondition(val label: String) {
    CLEAR("晴"),
    MOSTLY_CLEAR("大部晴朗"),
    PARTLY_CLOUDY("局部多云"),
    MOSTLY_CLOUDY("大部多云"),
    OVERCAST("阴"),
    FOG("雾"),
    DRIZZLE("毛毛雨"),
    FREEZING_DRIZZLE("冻毛毛雨"),
    RAIN("雨"),
    FREEZING_RAIN("冻雨"),
    HEAVY_RAIN("大雨"),
    RAIN_SHOWERS("阵雨"),
    SNOW("雪"),
    HEAVY_SNOW("大雪"),
    SNOW_SHOWERS("阵雪"),
    THUNDERSTORM("雷暴"),
    THUNDERSTORM_HAIL("雷暴伴冰雹"),
    UNKNOWN("未知天气"),
}

enum class TemperatureUnit(val symbol: String, val shortLabel: String) {
    CELSIUS("°C", "°C"),
    FAHRENHEIT("°F", "°F");

    fun convert(celsius: Double): Double = when (this) {
        CELSIUS -> celsius
        FAHRENHEIT -> celsius * 9.0 / 5.0 + 32.0
    }

    fun format(celsius: Double?, showUnit: Boolean = false): String {
        if (celsius == null || celsius.isNaN()) return if (showUnit) "--$symbol" else "--°"
        val value = kotlin.math.round(convert(celsius)).toInt()
        val suffix = if (showUnit) symbol else "°"
        return "$value$suffix"
    }
}

data class CurrentWeather(
    val temperature: Double,
    val apparentTemperature: Double?,
    val humidity: Int?,
    val windSpeedKmh: Double?,
    val windDirectionDeg: Int?,
    val pressureHpa: Double?,
    val visibilityKm: Double?,
    val uvIndex: Double?,
    val isDay: Boolean,
    val precipitationMm: Double?,
    val cloudCoverPercent: Int?,
    val weatherCode: Int,
    val condition: WeatherCondition,
    val windGustKmh: Double? = null,
    val dewPointC: Double? = null,
)

data class HourlyForecast(
    val time: String,
    val label: String,
    val temperature: Double?,
    val precipitationProbability: Int?,
    val weatherCode: Int = -1,
    val isDay: Boolean,
    val condition: WeatherCondition,
    val windSpeedKmh: Double? = null,
    val windGustKmh: Double? = null,
    val precipitationMm: Double? = null,
    val uvIndex: Double? = null,
    val humidity: Int? = null,
    val dewPointC: Double? = null,
    val pressureHpa: Double? = null,
    val visibilityKm: Double? = null,
    val apparentTemperature: Double? = null,
    val windDirectionDeg: Int? = null,
)

data class DailyForecast(
    val date: String,
    val dayLabel: String,
    val weatherCode: Int,
    val condition: WeatherCondition,
    val minTemp: Double?,
    val maxTemp: Double?,
    val precipitationProbabilityMax: Int?,
    val sunrise: String?,
    val sunset: String?,
    val uvIndexMax: Double?,
    val windSpeedMaxKmh: Double?,
    val precipitationSumMm: Double? = null,
    val windGustMaxKmh: Double? = null,
    val daylightDurationSec: Long? = null,
)

data class AirQuality(
    val aqi: Int,
    val levelLabel: String,
    val primaryPollutant: String?,
    val pm25: Double?,
    val pm10: Double?,
    val ozone: Double?,
    val no2: Double?,
    val so2: Double?,
    val coUgM3: Double?,
)

data class HistoricalClimate(
    val maxTempByMonthDay: Map<String, Double> = emptyMap(),
    val precipByMonthDay: Map<String, Double> = emptyMap(),
) {
    fun avgMaxTempFor(date: String): Double? {
        val parts = date.split('-')
        if (parts.size < 3) return null
        val key = "${parts[1].toIntOrNull()}-${parts[2].toIntOrNull()}"
        return maxTempByMonthDay[key]
    }

    fun avgPrecipFor(date: String): Double? {
        val parts = date.split('-')
        if (parts.size < 3) return null
        val key = "${parts[1].toIntOrNull()}-${parts[2].toIntOrNull()}"
        return precipByMonthDay[key]
    }
}

data class WeatherReport(
    val city: City,
    val current: CurrentWeather,
    val hourly: List<HourlyForecast>,
    val daily: List<DailyForecast>,
    val timezone: String,
    val fetchedAtEpochMs: Long,
    val airQuality: AirQuality? = null,
    val climate: HistoricalClimate? = null,
    val allHourly: List<HourlyForecast> = emptyList(),
    val past24PrecipMm: Double? = null,
)
