package io.github.spockets906.iweather.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import io.github.spockets906.iweather.core.model.City
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.nio.charset.Charset
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * 国内可用的定位实现：只使用系统 GNSS（GPS_PROVIDER）与系统网络定位（NETWORK_PROVIDER），
 * 不使用 Google Play Services / fused 定位；坐标或 Geocoder 不可用（如国内无 GMS 环境）时，
 * 回退到国内 IP 定位接口确定城市，再经城市搜索补全精确经纬度。
 */
class DeviceLocationProvider(
    private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val citySearcher: suspend (String) -> List<City>,
) {
    fun hasLocationPermission(): Boolean {
        return hasFinePermission() || hasCoarsePermission()
    }

    private fun hasFinePermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    private fun hasCoarsePermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    data class LocationResolveResult(
        val city: City,
        val isApproximate: Boolean,
    )

    suspend fun getCityAtCurrentLocation(): LocationResolveResult? {
        if (!hasLocationPermission()) return null
        val manager = context.getSystemService(LocationManager::class.java) ?: return null

        val freshLastKnown = lastKnownLocation(manager)?.takeIf {
            System.currentTimeMillis() - it.time < FRESH_LOCATION_AGE_MS &&
                (!it.hasAccuracy() || it.accuracy <= 500f)
        }
        val location = freshLastKnown
            ?: withTimeoutOrNull(ACTIVE_FIX_TIMEOUT_MS) { requestFromSystemProviders(manager) }
            ?: lastKnownLocation(manager)

        if (location != null) {
            val city = withTimeoutOrNull(LOCATION_GEOCODE_BUDGET_MS) { locationToCity(location) }
            if (city != null) return LocationResolveResult(city = city, isApproximate = false)
            return null
        }
        return ipFallbackCity()?.let { LocationResolveResult(city = it, isApproximate = true) }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestFromSystemProviders(manager: LocationManager): Location? =
        suspendCancellableCoroutine { continuation ->
            val handler = Handler(Looper.getMainLooper())
            var bestLocation: Location? = null

            fun isBetter(candidate: Location, current: Location?): Boolean {
                if (current == null) return true
                if (candidate.hasAccuracy() && current.hasAccuracy()) {
                    if (candidate.accuracy <= current.accuracy * 0.8f) return true
                    if (candidate.accuracy > current.accuracy * 1.5f) return false
                } else if (candidate.hasAccuracy() && !current.hasAccuracy()) {
                    return true
                }
                return candidate.time > current.time
            }

            var listenerRef: LocationListener? = null
            fun finish(result: Location?) {
                if (continuation.isActive) {
                    listenerRef?.let { l -> runCatching { manager.removeUpdates(l) } }
                    continuation.resume(result)
                }
            }

            val fallbackTimeout = object : Runnable {
                override fun run() {
                    val best = bestLocation
                    if (best != null) {
                        finish(best)
                    } else if (continuation.isActive) {
                        handler.postDelayed(this, 2_000L)
                    }
                }
            }

            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    if (isBetter(location, bestLocation)) bestLocation = location
                    val acc = location.accuracy.takeIf { location.hasAccuracy() } ?: Float.MAX_VALUE
                    if (acc <= GOOD_ACCURACY_METERS) {
                        handler.removeCallbacks(fallbackTimeout)
                        finish(location)
                    }
                }

                override fun onProviderEnabled(provider: String) = Unit
                override fun onProviderDisabled(provider: String) = Unit

                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            }

            var registered = false
            if (hasFinePermission()) {
                runCatching {
                    if (manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                        manager.requestLocationUpdates(
                            LocationManager.GPS_PROVIDER, 0L, 0f, listener, Looper.getMainLooper()
                        )
                        registered = true
                    }
                }
            }
            runCatching {
                if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    manager.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER, 0L, 0f, listener, Looper.getMainLooper()
                    )
                    registered = true
                }
            }
            if (!registered) {
                if (continuation.isActive) continuation.resume(null)
                return@suspendCancellableCoroutine
            }

            listenerRef = listener
            handler.postDelayed(fallbackTimeout, COARSE_GRACE_MS)
            continuation.invokeOnCancellation {
                handler.removeCallbacks(fallbackTimeout)
                runCatching { manager.removeUpdates(listener) }
            }
        }

    @SuppressLint("MissingPermission")
    private fun lastKnownLocation(manager: LocationManager): Location? {
        return listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
            .maxByOrNull { it.time }
    }

    private data class DistrictPlace(
        val districtName: String,
        val contextArea: String?,
        val country: String?,
    )

    @Suppress("DEPRECATION")
    private suspend fun locationToCity(location: Location): City? {
        val address = withTimeoutOrNull(GEOCODER_TIMEOUT_MS) {
            runCatching {
                Geocoder(context, Locale.SIMPLIFIED_CHINESE)
                    .getFromLocation(location.latitude, location.longitude, 1)
                    ?.firstOrNull()
            }.getOrNull()
        }

        val subLocality = address?.subLocality?.trim()?.takeIf { it.isNotBlank() }
        val cityLocality = address?.let { it.locality ?: it.subAdminArea }?.trim()?.takeIf { it.isNotBlank() }
        val adminArea = address?.adminArea?.trim()?.takeIf { it.isNotBlank() }
        val country = address?.countryName?.trim()?.takeIf { it.isNotBlank() }

        if (subLocality != null) {
            return City(
                id = City.createId(location.latitude, location.longitude),
                name = subLocality,
                admin1 = cityLocality?.takeIf { it != subLocality } ?: adminArea,
                country = country ?: "中国",
                latitude = location.latitude,
                longitude = location.longitude,
            )
        }

        val networkPlace = fetchDistrictPlaceNetwork(location.latitude, location.longitude)
        if (networkPlace != null) {
            return City(
                id = City.createId(location.latitude, location.longitude),
                name = networkPlace.districtName,
                admin1 = networkPlace.contextArea,
                country = networkPlace.country ?: country ?: "中国",
                latitude = location.latitude,
                longitude = location.longitude,
            )
        }

        if (cityLocality != null) {
            return City(
                id = City.createId(location.latitude, location.longitude),
                name = cityLocality.removeSuffix("市"),
                admin1 = adminArea,
                country = country ?: "中国",
                latitude = location.latitude,
                longitude = location.longitude,
            )
        }
        return null
    }

    private suspend fun fetchDistrictPlaceNetwork(lat: Double, lon: Double): DistrictPlace? =
        withContext(Dispatchers.IO) {
            withTimeoutOrNull(5_000L) {
                val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=$lat&lon=$lon&zoom=15&accept-language=zh-CN"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "iWeather/1.0")
                    .header("Accept-Language", "zh-CN")
                    .get()
                    .build()
                val client = okHttpClient.newBuilder()
                    .connectTimeout(3, TimeUnit.SECONDS)
                    .readTimeout(4, TimeUnit.SECONDS)
                    .build()
                runCatching {
                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) return@use null
                        val body = response.body?.string() ?: return@use null
                        val address = JSONObject(body).optJSONObject("address") ?: return@use null
                        fun opt(key: String) = address.optString(key).takeIf { it.isNotBlank() }

                        val province = opt("state") ?: opt("province")
                        val district = opt("city_district")
                            ?: opt("county")
                            ?: opt("city")?.takeIf { it != province }
                        val raw = district ?: opt("city") ?: opt("municipality") ?: return@use null
                        val cleaned = raw.trim().removeSuffix("市")
                        if (cleaned.isBlank()) return@use null
                        DistrictPlace(
                            districtName = cleaned,
                            contextArea = province,
                            country = opt("country") ?: "中国",
                        )
                    }
                }.getOrNull()
            }
        }

    private data class IpPlace(val city: String, val province: String?)

    private suspend fun ipFallbackCity(): City? {
        val place = fetchIpPlace() ?: return null
        val matched = withTimeoutOrNull(6_000L) {
            runCatching { citySearcher(place.city) }.getOrNull()
        }.orEmpty()

        return matched.firstOrNull { c ->
            (c.country == "中国" || c.country == "China" || c.country == "CN") &&
                (c.name.contains(place.city) || c.admin1?.contains(place.city) == true)
        } ?: matched.firstOrNull { it.country == "中国" || it.country == "China" || it.country == "CN" }
            ?: matched.firstOrNull()
    }

    private suspend fun fetchIpPlace(): IpPlace? = withContext(Dispatchers.IO) {
        withTimeoutOrNull(5_000L) {
            val request = Request.Builder()
                .url("https://whois.pconline.com.cn/ipJson.jsp?json=true")
                .header("User-Agent", "Mozilla/5.0")
                .get()
                .build()
            val client = okHttpClient.newBuilder()
                .connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(4, TimeUnit.SECONDS)
                .build()
            runCatching {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val bytes = response.body?.bytes() ?: return@use null
                    val json = JSONObject(String(bytes, Charset.forName("GBK")))
                    val city = json.optString("city")
                        .ifBlank { json.optString("pro") }
                        .trim()
                        .removeSuffix("市")
                    if (city.isBlank() || json.optString("err").isNotBlank()) return@use null
                    IpPlace(city = city, province = json.optString("pro").takeIf { it.isNotBlank() })
                }
            }.getOrNull()
        }
    }

    private companion object {
        const val FRESH_LOCATION_AGE_MS = 120_000L
        const val ACTIVE_FIX_TIMEOUT_MS = 22_000L
        const val COARSE_GRACE_MS = 5_000L
        const val GOOD_ACCURACY_METERS = 120f
        const val GEOCODER_TIMEOUT_MS = 3_500L
        const val LOCATION_GEOCODE_BUDGET_MS = 9_000L
    }
}
