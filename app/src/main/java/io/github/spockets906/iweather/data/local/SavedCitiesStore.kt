package io.github.spockets906.iweather.data.local

import android.content.Context
import io.github.spockets906.iweather.core.model.City
import io.github.spockets906.iweather.core.model.TemperatureUnit
import io.github.spockets906.iweather.data.repository.WeatherSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

enum class FontMode(val storageKey: String) {
    GOOGLE_SANS("google_sans"),
    SYSTEM("system"),
    CUSTOM("custom");

    companion object {
        fun fromStorage(key: String?): FontMode = entries.firstOrNull { it.storageKey == key } ?: GOOGLE_SANS
    }
}

data class FontSettings(
    val mode: FontMode = FontMode.GOOGLE_SANS,
    val customFontPath: String? = null,
    val customFontName: String? = null,
) {
    val displayLabel: String
        get() = when (mode) {
            FontMode.GOOGLE_SANS -> "Google Sans"
            FontMode.SYSTEM -> "跟随系统"
            FontMode.CUSTOM -> (customFontName ?: "自定义字体").substringBeforeLast('.').take(10)
        }
}

class SavedCitiesStore(context: Context) {
    private val prefs = context.getSharedPreferences("weather_preferences", Context.MODE_PRIVATE)

    private val _cities = MutableStateFlow(loadCities())
    val cities: StateFlow<List<City>> = _cities.asStateFlow()

    init {
        if (!prefs.getBoolean(KEY_DEFAULT_BEIJING_REMOVED, false)) {
            val cleaned = _cities.value.filterNot { isPresetBeijing(it) }
            if (cleaned.size != _cities.value.size) {
                updateCities(cleaned)
            }
            prefs.edit().putBoolean(KEY_DEFAULT_BEIJING_REMOVED, true).apply()
        }
    }

    private fun isPresetBeijing(city: City): Boolean =
        city.name == "北京" &&
            kotlin.math.abs(city.latitude - 39.9042) < 0.0005 &&
            kotlin.math.abs(city.longitude - 116.4074) < 0.0005

    private val _lastLocationCity = MutableStateFlow(loadLastLocationCity())
    val lastLocationCity: StateFlow<City?> = _lastLocationCity.asStateFlow()

    private fun isLocationIdSelected(): Boolean {
        val id = prefs.getString(KEY_SELECTED_ID, null) ?: return true
        return _cities.value.none { it.id == id }
    }

    private val PLACEHOLDER_CITY = City(
        id = City.createId(31.2304, 121.4737),
        name = "上海",
        admin1 = "上海市",
        country = "中国",
        latitude = 31.2304,
        longitude = 121.4737,
    )

    private val _selectedCity = MutableStateFlow(
        _cities.value.firstOrNull { it.id == prefs.getString(KEY_SELECTED_ID, null) }
            ?: (if (isLocationIdSelected()) _lastLocationCity.value else null)
            ?: _cities.value.firstOrNull()
            ?: _lastLocationCity.value
            ?: PLACEHOLDER_CITY
    )
    val selectedCity: StateFlow<City> = _selectedCity.asStateFlow()

    fun wasLocationSelected(): Boolean = isLocationIdSelected()

    fun setLastLocationCity(city: City) {
        _lastLocationCity.value = city
        prefs.edit().putString(KEY_LAST_LOCATION_CITY, cityToJson(city).toString()).apply()
    }

    private fun loadLastLocationCity(): City? {
        val raw = prefs.getString(KEY_LAST_LOCATION_CITY, null) ?: return null
        return runCatching { cityFromJson(JSONObject(raw)) }.getOrNull()
    }

    private fun cityToJson(city: City) = JSONObject()
        .put("id", city.id)
        .put("name", city.name)
        .put("admin1", city.admin1)
        .put("country", city.country)
        .put("latitude", city.latitude)
        .put("longitude", city.longitude)
        .put("timezone", city.timezone)

    private fun cityFromJson(obj: JSONObject) = City(
        id = obj.getString("id"),
        name = obj.getString("name"),
        admin1 = if (obj.isNull("admin1")) null else obj.optString("admin1"),
        country = if (obj.isNull("country")) null else obj.optString("country"),
        latitude = obj.getDouble("latitude"),
        longitude = obj.getDouble("longitude"),
        timezone = if (obj.isNull("timezone")) null else obj.optString("timezone"),
    )

    private val _temperatureUnit = MutableStateFlow(
        if (prefs.getString(KEY_UNIT, "C") == "F") TemperatureUnit.FAHRENHEIT else TemperatureUnit.CELSIUS
    )
    val temperatureUnit: StateFlow<TemperatureUnit> = _temperatureUnit.asStateFlow()

    private val _weatherSource = MutableStateFlow(WeatherSource.fromStorage(prefs.getString(KEY_WEATHER_SOURCE, null)))
    val weatherSource: StateFlow<WeatherSource> = _weatherSource.asStateFlow()

    fun setWeatherSource(source: WeatherSource) {
        _weatherSource.value = source
        prefs.edit().putString(KEY_WEATHER_SOURCE, source.storageKey).apply()
    }

    private val _caiyunApiKey = MutableStateFlow(prefs.getString(KEY_CAIYUN_API_KEY, "") ?: "")
    val caiyunApiKey: StateFlow<String> = _caiyunApiKey.asStateFlow()

    fun setCaiyunApiKey(key: String) {
        val trimmed = key.trim()
        _caiyunApiKey.value = trimmed
        prefs.edit().putString(KEY_CAIYUN_API_KEY, trimmed).apply()
    }

    private val _fontSettings = MutableStateFlow(
        FontSettings(
            mode = FontMode.fromStorage(prefs.getString(KEY_FONT_MODE, null)).let { mode ->
                if (mode == FontMode.CUSTOM && prefs.getString(KEY_CUSTOM_FONT_PATH, null).isNullOrBlank()) {
                    FontMode.GOOGLE_SANS
                } else mode
            },
            customFontPath = prefs.getString(KEY_CUSTOM_FONT_PATH, null),
            customFontName = prefs.getString(KEY_CUSTOM_FONT_NAME, null),
        )
    )
    val fontSettings: StateFlow<FontSettings> = _fontSettings.asStateFlow()

    fun setFontMode(mode: FontMode) {
        val current = _fontSettings.value
        if (mode == FontMode.CUSTOM && current.customFontPath.isNullOrBlank()) return
        _fontSettings.value = current.copy(mode = mode)
        prefs.edit().putString(KEY_FONT_MODE, mode.storageKey).apply()
    }

    fun setCustomFont(path: String, name: String) {
        _fontSettings.value = FontSettings(FontMode.CUSTOM, path, name)
        prefs.edit()
            .putString(KEY_FONT_MODE, FontMode.CUSTOM.storageKey)
            .putString(KEY_CUSTOM_FONT_PATH, path)
            .putString(KEY_CUSTOM_FONT_NAME, name)
            .apply()
    }

    fun clearCustomFont() {
        val path = _fontSettings.value.customFontPath
        val nextMode = if (_fontSettings.value.mode == FontMode.CUSTOM) FontMode.GOOGLE_SANS else _fontSettings.value.mode
        _fontSettings.value = FontSettings(nextMode, null, null)
        prefs.edit()
            .putString(KEY_FONT_MODE, nextMode.storageKey)
            .remove(KEY_CUSTOM_FONT_PATH)
            .remove(KEY_CUSTOM_FONT_NAME)
            .apply()
        path?.let { runCatching { java.io.File(it).delete() } }
    }

    fun selectCity(city: City) {
        _selectedCity.value = city
        prefs.edit().putString(KEY_SELECTED_ID, city.id).apply()
    }

    fun selectCityById(cityId: String) {
        _cities.value.firstOrNull { it.id == cityId }?.let(::selectCity)
    }

    fun addCity(city: City) {
        val current = _cities.value
        if (current.none { it.id == city.id }) {
            updateCities(current + city)
        }
    }

    fun removeCity(city: City) {
        val updated = _cities.value.filterNot { it.id == city.id }
        updateCities(updated)
        if (_selectedCity.value.id == city.id) {
            if (updated.isNotEmpty()) {
                selectCity(updated.first())
            } else {
                prefs.edit().remove(KEY_SELECTED_ID).apply()
                _selectedCity.value = _lastLocationCity.value ?: PLACEHOLDER_CITY
            }
        }
    }

    fun setTemperatureUnit(unit: TemperatureUnit) {
        _temperatureUnit.value = unit
        prefs.edit().putString(KEY_UNIT, if (unit == TemperatureUnit.CELSIUS) "C" else "F").apply()
    }

    private fun updateCities(cities: List<City>) {
        _cities.value = cities
        val array = JSONArray()
        cities.forEach { city ->
            array.put(
                JSONObject()
                    .put("id", city.id)
                    .put("name", city.name)
                    .put("admin1", city.admin1)
                    .put("country", city.country)
                    .put("latitude", city.latitude)
                    .put("longitude", city.longitude)
                    .put("timezone", city.timezone)
            )
        }
        prefs.edit().putString(KEY_CITIES, array.toString()).apply()
    }

    private fun loadCities(): List<City> {
        val raw = prefs.getString(KEY_CITIES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        City(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            admin1 = if (obj.isNull("admin1")) null else obj.optString("admin1"),
                            country = if (obj.isNull("country")) null else obj.optString("country"),
                            latitude = obj.getDouble("latitude"),
                            longitude = obj.getDouble("longitude"),
                            timezone = if (obj.isNull("timezone")) null else obj.optString("timezone"),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private companion object {
        const val KEY_CITIES = "saved_cities"
        const val KEY_SELECTED_ID = "selected_city_id"
        const val KEY_UNIT = "temperature_unit"
        const val KEY_WEATHER_SOURCE = "weather_source"
        const val KEY_CAIYUN_API_KEY = "caiyun_api_key"
        const val KEY_FONT_MODE = "font_mode"
        const val KEY_CUSTOM_FONT_PATH = "custom_font_path"
        const val KEY_CUSTOM_FONT_NAME = "custom_font_name"
        const val KEY_LAST_LOCATION_CITY = "last_location_city"
        const val KEY_DEFAULT_BEIJING_REMOVED = "default_beijing_removed_v1"
    }
}
