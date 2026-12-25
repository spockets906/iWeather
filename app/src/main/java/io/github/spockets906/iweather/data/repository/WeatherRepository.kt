package io.github.spockets906.iweather.data.repository

import io.github.spockets906.iweather.core.model.AirQuality
import io.github.spockets906.iweather.core.model.City
import io.github.spockets906.iweather.core.model.WeatherReport
import io.github.spockets906.iweather.data.remote.OpenMeteoApi
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

enum class WeatherSource(val storageKey: String, val displayName: String) {
    XIAOMI("xiaomi", "小米天气"),
    OPEN_METEO("open_meteo", "Open-Meteo"),
    CAIYUN("caiyun", "彩云天气");

    companion object {
        fun fromStorage(key: String?): WeatherSource = entries.firstOrNull { it.storageKey == key } ?: OPEN_METEO
    }
}

interface WeatherRepository {
    suspend fun getWeather(
        city: City,
        forceRefresh: Boolean = false,
        source: WeatherSource = WeatherSource.OPEN_METEO,
        caiyunApiKey: String = "",
    ): WeatherReport
    suspend fun searchCities(query: String): List<City>
}

class DefaultWeatherRepository(private val api: OpenMeteoApi) : WeatherRepository {
    private val cache = ConcurrentHashMap<String, CachedReport>()
    private val lastAirQuality = ConcurrentHashMap<String, AirQuality>()
    private val keyMutexes = ConcurrentHashMap<String, Mutex>()
    private val ttlMillis = 15 * 60 * 1000L

    private fun mergeAirQuality(report: WeatherReport, key: String): WeatherReport {
        val aqi = report.airQuality ?: lastAirQuality[key]
        if (report.airQuality != null) {
            lastAirQuality[key] = report.airQuality
        }
        return if (aqi != report.airQuality) report.copy(airQuality = aqi) else report
    }

    override suspend fun getWeather(city: City, forceRefresh: Boolean, source: WeatherSource, caiyunApiKey: String): WeatherReport {
        val key = cacheKey(city, source, caiyunApiKey)
        cache[key]?.takeIf { !forceRefresh && System.currentTimeMillis() - it.savedAt < ttlMillis }
            ?.let { return mergeAirQuality(it.report, key).copy(city = city.copy(timezone = it.report.timezone)) }

        val lock = keyMutexes.getOrPut(key) { Mutex() }
        return lock.withLock {
            val cached = cache[key]
            if (!forceRefresh && cached != null && System.currentTimeMillis() - cached.savedAt < ttlMillis) {
                return@withLock mergeAirQuality(cached.report, key).copy(city = city.copy(timezone = cached.report.timezone))
            }
            val fresh = try {
                api.fetchForecast(city, forceRefresh = forceRefresh, source = source, caiyunApiKey = caiyunApiKey)
            } catch (t: Throwable) {
                if (cached != null) return@withLock mergeAirQuality(cached.report, key).copy(city = city.copy(timezone = cached.report.timezone))
                throw t
            }
            val merged = mergeAirQuality(fresh, key)
            val reportWithCity = merged.copy(city = city.copy(timezone = merged.timezone))
            cache[key] = CachedReport(System.currentTimeMillis(), reportWithCity)
            reportWithCity
        }
    }

    override suspend fun searchCities(query: String): List<City> = api.searchCities(query)

    private fun cacheKey(city: City, source: WeatherSource, caiyunApiKey: String): String =
        "${source.storageKey}:${City.createId(city.latitude, city.longitude)}:${if (source == WeatherSource.CAIYUN) caiyunApiKey else ""}"

    private data class CachedReport(val savedAt: Long, val report: WeatherReport)
}
