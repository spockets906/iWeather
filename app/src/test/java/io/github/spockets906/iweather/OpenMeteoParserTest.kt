package io.github.spockets906.iweather

import io.github.spockets906.iweather.core.model.City
import io.github.spockets906.iweather.core.model.WeatherCondition
import io.github.spockets906.iweather.data.remote.OpenMeteoParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenMeteoParserTest {
    private val city = City("39.904,116.407", "北京", latitude = 39.904, longitude = 116.407)

    @Test
    fun parsesForecastAndStartsHourlyAtCurrentHour() {
        val json = """
            {
              "timezone": "Asia/Shanghai",
              "current": {
                "time": "2026-12-23T14:00",
                "temperature_2m": -2.5,
                "apparent_temperature": -5.0,
                "relative_humidity_2m": 31,
                "is_day": 1,
                "precipitation": 0,
                "weather_code": 2,
                "cloud_cover": 40,
                "pressure_msl": 1024.3,
                "wind_speed_10m": 11.2,
                "wind_direction_10m": 315,
                "visibility": 24000
              },
              "hourly": {
                "time": ["2026-12-23T13:00", "2026-12-23T14:00", "2026-12-23T15:00"],
                "temperature_2m": [-3.0, -2.5, -1.0],
                "precipitation_probability": [0, 10, 20],
                "weather_code": [1, 2, 3],
                "is_day": [1, 1, 1],
                "uv_index": [1.0, 1.5, 1.0]
              },
              "daily": {
                "time": ["2026-12-23", "2026-12-24"],
                "weather_code": [2, 61],
                "temperature_2m_max": [0.5, -1.0],
                "temperature_2m_min": [-8.0, -9.0],
                "sunrise": ["2026-12-23T07:32", "2026-12-24T07:33"],
                "sunset": ["2026-12-23T16:50", "2026-12-24T16:51"],
                "uv_index_max": [2.1, 1.8],
                "precipitation_probability_max": [0, 60],
                "wind_speed_10m_max": [15.0, 18.0]
              }
            }
        """.trimIndent()

        val report = OpenMeteoParser.parseForecast(json, city, fetchedAtEpochMs = 123L)
        assertEquals("Asia/Shanghai", report.timezone)
        assertEquals(WeatherCondition.PARTLY_CLOUDY, report.current.condition)
        assertEquals(24.0, report.current.visibilityKm ?: 0.0, 0.01)
        assertEquals(1.5, report.current.uvIndex ?: 0.0, 0.01)
        assertEquals(2, report.hourly.size)
        assertEquals("现在", report.hourly.first().label)
        assertEquals("15时", report.hourly.last().label)
        assertEquals("今天", report.daily.first().dayLabel)
        assertEquals("周四", report.daily[1].dayLabel)
        assertEquals("07:32", report.daily.first().sunrise)
    }

    @Test
    fun parsesGeocodingResultsAndEmptyPayload() {
        val json = """
            {"results": [{"id": 1816670, "name": "北京", "latitude": 39.9042, "longitude": 116.4074, "admin1": "北京市", "country": "中国", "timezone": "Asia/Shanghai"}]}
        """.trimIndent()
        val cities = OpenMeteoParser.parseCities(json)
        assertEquals(1, cities.size)
        assertEquals("北京", cities.first().name)
        assertTrue(OpenMeteoParser.parseCities("{}").isEmpty())
    }
}
