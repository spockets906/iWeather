package io.github.spockets906.iweather

import io.github.spockets906.iweather.core.model.WeatherCondition
import io.github.spockets906.iweather.core.weather.WmoWeatherMapper
import org.junit.Assert.assertEquals
import org.junit.Test

class WmoWeatherMapperTest {
    @Test
    fun mapsRepresentativeWmoCodes() {
        assertEquals(WeatherCondition.CLEAR, WmoWeatherMapper.toCondition(0))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, WmoWeatherMapper.toCondition(2))
        assertEquals(WeatherCondition.FOG, WmoWeatherMapper.toCondition(45))
        assertEquals(WeatherCondition.HEAVY_RAIN, WmoWeatherMapper.toCondition(65))
        assertEquals(WeatherCondition.SNOW, WmoWeatherMapper.toCondition(71))
        assertEquals(WeatherCondition.THUNDERSTORM_HAIL, WmoWeatherMapper.toCondition(96))
        assertEquals(WeatherCondition.UNKNOWN, WmoWeatherMapper.toCondition(1234))
    }
}
