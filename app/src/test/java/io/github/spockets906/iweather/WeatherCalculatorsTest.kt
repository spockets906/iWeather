package io.github.spockets906.iweather

import io.github.spockets906.iweather.core.weather.ChinaAqiCalculator
import io.github.spockets906.iweather.core.weather.WeatherMath
import io.github.spockets906.iweather.data.remote.OpenMeteoParser
import io.github.spockets906.iweather.core.model.City
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class WeatherCalculatorsTest {
    @Test
    fun cnAqiUsesHj633BreakpointsAndPrimaryPollutant() {
        val clean = ChinaAqiCalculator.fromConcentrations(20.0, 20.0, 80.0, 30.0, 5.0, 400.0)
        assertEquals(29, clean.aqi)
        assertEquals("优", clean.levelLabel)
        assertEquals("PM2.5", clean.primaryPollutant)

        // PM2.5 at 115 µg/m³ maps to IAQI 150 -> 轻度污染
        val heavy = ChinaAqiCalculator.fromConcentrations(115.0, 150.0, 100.0, 50.0, 20.0, 1000.0)
        assertEquals(150, heavy.aqi)
        assertEquals("轻度污染", heavy.levelLabel)
    }

    @Test
    fun windHelpersMatchReferenceRounding() {
        assertEquals(1, WeatherMath.beaufort(4.0))
        assertEquals(2, WeatherMath.beaufort(7.0))
        assertEquals("北风", WeatherMath.windDirectionLabel(7.0))
        assertEquals("东北风", WeatherMath.windDirectionLabel(45.0))
        assertEquals("0", WeatherMath.precipText(0.04))
    }

    @Test
    fun moonPhaseAndIlluminationAreConsistent() {
        val now = System.currentTimeMillis()
        val illum = WeatherMath.moonIllumination(now)
        assertTrue(illum in 0.0..1.0)
        assertTrue(WeatherMath.nextFullMoonMillis(now) > now)
        val fullIllum = WeatherMath.moonIllumination(WeatherMath.nextFullMoonMillis(now))
        assertTrue(fullIllum > 0.98)
    }

    @Test
    fun moonriseAndSunEventsProducePlausibleTimesForHongKong() {
        val tz = "Asia/Hong_Kong"
        val day = LocalDate.of(2026, 12, 24)
        val noonMs = day.atTime(12, 0).atZone(ZoneId.of(tz)).toInstant().toEpochMilli()
        val events = WeatherMath.moonEvents(tz, 22.3, 114.2, noonMs)
        assertTrue(events.nextMoonset != null || events.nextMoonrise != null)
        assertTrue(events.nextMoonEventTime.matches(Regex("\\d{2}:\\d{2}")))

        val sun = WeatherMath.sunDay(day, tz, 22.3, 114.2)
        assertTrue(sun.sunrise != null && sun.sunset != null)
        assertTrue(sun.dayLengthMillis!! in (10L * 3600_000)..(12L * 3600_000))
        val elev = WeatherMath.solarElevationDeg(noonMs, 22.3, 114.2)
        assertTrue(elev in 20.0..60.0)
    }

    @Test
    fun parserReadsOptionalWindPrecipAndClimateFields() {
        val json = """
            {
              "timezone": "Asia/Shanghai",
              "current": {
                "time": "2026-12-23T14:00",
                "temperature_2m": 10.0, "apparent_temperature": 9.0, "relative_humidity_2m": 60,
                "is_day": 1, "precipitation": 0, "weather_code": 1, "cloud_cover": 10,
                "pressure_msl": 1015.0, "wind_speed_10m": 8.0, "wind_direction_10m": 45,
                "visibility": 12000, "wind_gusts_10m": 15.0, "dew_point_2m": 4.0
              },
              "hourly": {
                "time": ["2026-12-23T12:00", "2026-12-23T13:00", "2026-12-23T14:00", "2026-12-23T15:00"],
                "temperature_2m": [9, 9.5, 10, 11],
                "apparent_temperature": [8, 8.5, 9, 10],
                "precipitation_probability": [0, 10, 20, 30],
                "precipitation": [0.4, 0.6, 0.0, 0.2],
                "weather_code": [1, 1, 2, 2], "is_day": [1, 1, 1, 1],
                "uv_index": [1, 2, 3, 4], "wind_speed_10m": [7, 8, 8, 12],
                "wind_gusts_10m": [12, 13, 15, 20], "relative_humidity_2m": [62, 61, 60, 55],
                "dew_point_2m": [4, 4, 4, 4], "pressure_msl": [1015, 1015, 1015, 1014],
                "visibility": [12000, 12000, 12000, 10000]
              },
              "daily": {
                "time": ["2026-12-23"],
                "weather_code": [1], "temperature_2m_max": [12], "temperature_2m_min": [4],
                "sunrise": ["2026-12-23T07:00"], "sunset": ["2026-12-23T17:30"],
                "uv_index_max": [4], "precipitation_probability_max": [30],
                "wind_speed_10m_max": [15], "precipitation_sum": [1.2], "wind_gusts_10m_max": [25],
                "daylight_duration": [37800]
              }
            }
        """.trimIndent()
        val report = OpenMeteoParser.parseForecast(json, City("1", "测试", latitude = 30.0, longitude = 120.0))
        assertEquals(2, report.hourly.size)
        assertEquals(15.0, report.current.windGustKmh!!, 0.01)
        assertEquals(1.0, report.past24PrecipMm!!, 0.01)
        assertEquals(1.2, report.daily[0].precipitationSumMm!!, 0.01)
        assertEquals(12.0, report.allHourly[3].windSpeedKmh!!, 0.01)
    }
}
