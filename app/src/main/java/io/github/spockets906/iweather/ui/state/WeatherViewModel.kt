package io.github.spockets906.iweather.ui.state

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.spockets906.iweather.WeatherApplication
import io.github.spockets906.iweather.core.model.City
import io.github.spockets906.iweather.core.model.TemperatureUnit
import io.github.spockets906.iweather.core.model.WeatherReport
import io.github.spockets906.iweather.data.local.FontMode
import io.github.spockets906.iweather.data.local.FontSettings
import io.github.spockets906.iweather.data.local.SavedCitiesStore
import io.github.spockets906.iweather.data.location.DeviceLocationProvider
import io.github.spockets906.iweather.data.repository.WeatherRepository
import io.github.spockets906.iweather.data.repository.WeatherSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File

data class WeatherUiState(
    val selectedCity: City,
    val report: WeatherReport? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val cities: List<City> = emptyList(),
    val cityReports: Map<String, WeatherReport> = emptyMap(),
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val searchQuery: String = "",
    val searchResults: List<City> = emptyList(),
    val isSearching: Boolean = false,
    val isLocating: Boolean = false,
    val isCurrentLocation: Boolean = false,
    val locationCity: City? = null,
    val notice: String? = null,
    val weatherSource: WeatherSource = WeatherSource.OPEN_METEO,
    val caiyunApiKey: String = "",
    val fontSettings: FontSettings = FontSettings(),
) {
    val cityList: List<City>
        get() = if (locationCity != null) listOf(locationCity) + cities else cities
}

class WeatherViewModel(
    private val appContext: Context,
    private val repository: WeatherRepository,
    private val store: SavedCitiesStore,
    private val locationProvider: DeviceLocationProvider,
) : ViewModel() {
    private val _uiState = MutableStateFlow(
        WeatherUiState(
            selectedCity = store.selectedCity.value,
            cities = store.cities.value,
            weatherSource = store.weatherSource.value,
            caiyunApiKey = store.caiyunApiKey.value,
            fontSettings = store.fontSettings.value,
            isCurrentLocation = store.wasLocationSelected(),
            locationCity = store.lastLocationCity.value,
        )
    )
    val uiState: StateFlow<WeatherUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var citySummaryJob: Job? = null
    private val summarySemaphore = Semaphore(3)

    init {
        viewModelScope.launch {
            store.cities.collect { cities -> _uiState.update { it.copy(cities = cities) } }
        }
        viewModelScope.launch {
            store.temperatureUnit.collect { unit -> _uiState.update { it.copy(temperatureUnit = unit) } }
        }
        viewModelScope.launch {
            store.weatherSource.collect { source -> _uiState.update { it.copy(weatherSource = source) } }
        }
        viewModelScope.launch {
            store.caiyunApiKey.collect { key -> _uiState.update { it.copy(caiyunApiKey = key) } }
        }
        viewModelScope.launch {
            store.fontSettings.collect { settings -> _uiState.update { it.copy(fontSettings = settings) } }
        }
        viewModelScope.launch {
            store.selectedCity.collect { city ->
                val currentReportCity = _uiState.value.report?.city
                val changed = city.id != currentReportCity?.id || city.name != currentReportCity.name
                _uiState.update { it.copy(selectedCity = city, errorMessage = null) }
                if (changed) loadWeather(city, forceRefresh = false)
            }
        }
        loadWeather(store.selectedCity.value, forceRefresh = false)
        loadCitySummaries()
        if (locationProvider.hasLocationPermission()) {
            loadCurrentLocation()
        }
    }

    fun selectCity(city: City) {
        _uiState.update { it.copy(isCurrentLocation = false) }
        store.selectCity(city)
    }

    fun selectCityById(cityId: String) {
        _uiState.update { it.copy(isCurrentLocation = false) }
        store.selectCityById(cityId)
    }

    fun addAndSelectCity(city: City) {
        _uiState.update { it.copy(isCurrentLocation = false) }
        store.addCity(city)
        store.selectCity(city)
        _uiState.update { it.copy(searchQuery = "", searchResults = emptyList()) }
    }

    fun removeCity(city: City) {
        val wasShowingRemoved = _uiState.value.selectedCity.id == city.id && !_uiState.value.isCurrentLocation
        store.removeCity(city)
        if (wasShowingRemoved) {
            val next = store.cities.value.firstOrNull()
            if (next != null) {
                selectCity(next)
            } else {
                _uiState.update { it.copy(isCurrentLocation = true) }
                selectCurrentLocationPage()
            }
        }
    }

    fun setTemperatureUnit(unit: TemperatureUnit) = store.setTemperatureUnit(unit)

    fun setWeatherSource(source: WeatherSource) {
        if (_uiState.value.weatherSource == source) return
        store.setWeatherSource(source)
        _uiState.update { it.copy(weatherSource = source, cityReports = emptyMap()) }
        loadWeather(_uiState.value.selectedCity, forceRefresh = true)
        loadCitySummaries()
    }

    fun setCaiyunApiKey(key: String) {
        val trimmed = key.trim()
        store.setCaiyunApiKey(trimmed)
        _uiState.update { it.copy(caiyunApiKey = trimmed) }
        if (_uiState.value.weatherSource == WeatherSource.CAIYUN) {
            _uiState.update { it.copy(cityReports = emptyMap()) }
            loadWeather(_uiState.value.selectedCity, forceRefresh = true)
            loadCitySummaries()
        }
    }

    fun refresh() = loadWeather(_uiState.value.selectedCity, forceRefresh = true)

    fun setFontMode(mode: FontMode) = store.setFontMode(mode)

    fun importCustomFont(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val displayName = appContext.contentResolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME),
                        null,
                        null,
                        null,
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    }
                    val ext = displayName?.substringAfterLast('.', "")?.lowercase()
                    require(ext == "ttf" || ext == "otf") { "请选择 .ttf 或 .otf 格式的字体文件" }

                    val fontsDir = File(appContext.filesDir, "fonts").apply { mkdirs() }
                    val tempFile = File(fontsDir, "custom_font_tmp.ttf")
                    val destFile = File(fontsDir, "custom_font.ttf")
                    appContext.contentResolver.openInputStream(uri)?.use { input ->
                        tempFile.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("无法读取所选文件")

                    val header = ByteArray(4)
                    tempFile.inputStream().use { check(it.read(header) == 4) }
                    val tag = String(header, Charsets.ISO_8859_1)
                    val isSfnt = (header[0].toInt() and 0xFF) == 0x00 && (header[1].toInt() and 0xFF) == 0x01 ||
                        tag == "OTTO" || tag == "true"
                    if (!isSfnt) {
                        tempFile.delete()
                        error("文件内容不是有效的字体")
                    }
                    runCatching { Typeface.Builder(tempFile).build() }
                        .onFailure {
                            tempFile.delete()
                            error("字体文件无法解析")
                        }
                    if (destFile.exists()) destFile.delete()
                    check(tempFile.renameTo(destFile)) { "保存字体文件失败" }
                    destFile.absolutePath to (displayName ?: "自定义字体.ttf")
                }
            }
            result.onSuccess { (path, name) ->
                store.setCustomFont(path, name)
                _uiState.update { it.copy(notice = "已导入并应用字体：${name.substringBeforeLast('.')}") }
            }.onFailure { e ->
                _uiState.update { it.copy(notice = e.message ?: "字体导入失败") }
            }
        }
    }

    fun deleteCustomFont() {
        store.clearCustomFont()
        viewModelScope.launch(Dispatchers.IO) {
            File(File(appContext.filesDir, "fonts"), "custom_font.ttf").delete()
        }
        _uiState.update { it.copy(notice = "已删除自定义字体") }
    }

    fun hasLocationPermission(): Boolean = locationProvider.hasLocationPermission()

    fun loadCurrentLocation() {
        if (_uiState.value.isLocating) return
        viewModelScope.launch {
            val remembered = _uiState.value.locationCity ?: store.lastLocationCity.value
            _uiState.update { it.copy(isLocating = true, notice = null) }
            if (remembered != null) {
                if (_uiState.value.isCurrentLocation) {
                    val alreadyShowingMemory = _uiState.value.selectedCity.id == remembered.id &&
                        _uiState.value.selectedCity.name == remembered.name
                    if (!alreadyShowingMemory) {
                        applyResolvedLocation(remembered, saveMemory = false)
                    }
                } else {
                    _uiState.update { it.copy(locationCity = remembered) }
                }
            }

            val result = runCatching { locationProvider.getCityAtCurrentLocation() }.getOrNull()
            val preciseCity = result?.takeIf { !it.isApproximate }?.city
            when {
                preciseCity != null -> {
                    if (_uiState.value.isCurrentLocation) {
                        applyResolvedLocation(preciseCity, saveMemory = true)
                    } else {
                        store.setLastLocationCity(preciseCity)
                        _uiState.update { it.copy(locationCity = preciseCity) }
                    }
                }
                remembered != null -> {
                    if (_uiState.value.isCurrentLocation) {
                        applyResolvedLocation(remembered, saveMemory = false)
                        _uiState.update {
                            it.copy(notice = "本次定位未获取到新位置，已沿用上次定位（${remembered.name}）")
                        }
                    }
                }
                result != null -> {
                    if (_uiState.value.isCurrentLocation) {
                        applyResolvedLocation(result.city, saveMemory = false)
                    } else {
                        _uiState.update { it.copy(locationCity = result.city) }
                    }
                }
                else -> {
                    if (_uiState.value.isCurrentLocation) {
                        _uiState.update { it.copy(notice = "暂时无法获取当前位置，请检查定位开关或稍后重试") }
                    }
                }
            }
            _uiState.update { it.copy(isLocating = false) }
        }
    }

    private fun applyResolvedLocation(city: City, saveMemory: Boolean) {
        if (saveMemory) {
            store.setLastLocationCity(city)
        }
        _uiState.update { state ->
            state.copy(
                isCurrentLocation = true,
                locationCity = city,
                selectedCity = city,
            )
        }
        store.selectCity(city)
        loadWeather(city, forceRefresh = false)
    }

    fun selectCurrentLocationPage(): City? {
        val loc = _uiState.value.locationCity
        if (loc != null) {
            _uiState.update { it.copy(isCurrentLocation = true) }
            store.selectCity(loc)
            return loc
        }
        loadCurrentLocation()
        return null
    }

    fun clearNotice() = _uiState.update { it.copy(notice = null) }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query, isSearching = query.isNotBlank()) }
        searchJob?.cancel()
        if (query.isBlank()) {
            _uiState.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(300)
            runCatching { repository.searchCities(query) }
                .onSuccess { results ->
                    if (_uiState.value.searchQuery == query) {
                        _uiState.update { it.copy(searchResults = results, isSearching = false) }
                    }
                }
                .onFailure {
                    if (_uiState.value.searchQuery == query) {
                        _uiState.update { it.copy(searchResults = emptyList(), isSearching = false) }
                    }
                }
        }
    }

    fun loadCitySummaries() {
        if (citySummaryJob?.isActive == true) return
        val cities = (listOfNotNull(_uiState.value.locationCity) + store.cities.value).distinctBy { it.id }
        citySummaryJob = viewModelScope.launch {
            val loaded = coroutineScope {
                cities.map { city ->
                    async {
                        summarySemaphore.withPermit {
                            runCatching { repository.getWeather(city, source = _uiState.value.weatherSource, caiyunApiKey = _uiState.value.caiyunApiKey) }.getOrNull()?.let { city.id to it }
                        }
                    }
                }.awaitAll().filterNotNull().toMap()
            }
            _uiState.update { it.copy(cityReports = it.cityReports + loaded) }
        }
    }

    private fun loadWeather(city: City, forceRefresh: Boolean) {
        viewModelScope.launch {
            val startMs = System.currentTimeMillis()
            val showSpinner = _uiState.value.report?.city?.id != city.id
            _uiState.update { it.copy(isLoading = if (showSpinner) true else it.isLoading, isRefreshing = it.isRefreshing || forceRefresh) }
            runCatching { repository.getWeather(city, forceRefresh, source = _uiState.value.weatherSource, caiyunApiKey = _uiState.value.caiyunApiKey) }
                .onSuccess { report ->
                    _uiState.update { state ->
                        val knownAqi = state.cityReports[city.id]?.airQuality
                            ?: state.report?.takeIf { it.city.id == city.id }?.airQuality
                        val mergedReport = if (report.airQuality == null && knownAqi != null) report.copy(airQuality = knownAqi) else report
                        state.copy(
                            report = mergedReport,
                            isLoading = false,
                            errorMessage = null,
                            cityReports = state.cityReports + (city.id to mergedReport),
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            errorMessage = if (state.report == null) (error.message ?: "天气加载失败") else null,
                            notice = if (state.report != null) {
                                if (state.weatherSource == WeatherSource.CAIYUN) error.message ?: "彩云天气获取失败" else "更新失败，请稍后重试"
                            } else state.notice,
                        )
                    }
                }
            if (forceRefresh) {
                val remain = 900L - (System.currentTimeMillis() - startMs)
                if (remain > 0) delay(remain)
                _uiState.update { it.copy(isRefreshing = false) }
            }
        }
    }

    companion object {
        fun factory(app: WeatherApplication): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                WeatherViewModel(
                    appContext = app.applicationContext,
                    repository = app.container.weatherRepository,
                    store = app.container.citiesStore,
                    locationProvider = app.container.locationProvider,
                )
            }
        }
    }
}
