package io.github.spockets906.iweather

import android.app.Application
import io.github.spockets906.iweather.data.local.SavedCitiesStore
import io.github.spockets906.iweather.data.location.DeviceLocationProvider
import io.github.spockets906.iweather.data.remote.OpenMeteoApi
import io.github.spockets906.iweather.data.repository.DefaultWeatherRepository
import io.github.spockets906.iweather.data.repository.WeatherRepository
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

class WeatherApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

class AppContainer(app: Application) {
    private val okHttpClient = OkHttpClient.Builder()
        .cache(Cache(File(app.cacheDir, "http_cache"), 24L * 1024 * 1024))
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .addNetworkInterceptor { chain ->
            val response = chain.proceed(chain.request())
            val host = response.request.url.host
            if (!response.request.method.equals("GET", ignoreCase = true) ||
                !host.endsWith("open-meteo.com") || response.code != 200 ||
                host.startsWith("air-quality-api.")
            ) {
                response
            } else {
                val maxAgeSeconds = when {
                    host.startsWith("geocoding-api.") -> 24 * 60 * 60L
                    host.startsWith("archive-api.") -> 7L * 24 * 60 * 60
                    else -> 15 * 60L
                }
                response.newBuilder()
                    .removeHeader("Pragma")
                    .removeHeader("Expires")
                    .header("Cache-Control", "public, max-age=$maxAgeSeconds")
                    .build()
            }
        }
        .build()

    private val openMeteoApi = OpenMeteoApi(okHttpClient)

    val citiesStore = SavedCitiesStore(app)
    val locationProvider = DeviceLocationProvider(app, okHttpClient, openMeteoApi::searchCities)
    val weatherRepository: WeatherRepository = DefaultWeatherRepository(openMeteoApi)
}
