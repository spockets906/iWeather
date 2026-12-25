package io.github.spockets906.iweather

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.spockets906.iweather.ui.screen.CitiesScreen
import io.github.spockets906.iweather.ui.screen.WeatherScreen
import io.github.spockets906.iweather.ui.state.WeatherViewModel

private enum class Destination { WEATHER, CITIES }

@Composable
fun WeatherApp(
    viewModel: WeatherViewModel,
    onLocationClick: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var destination by rememberSaveable { mutableStateOf(Destination.WEATHER) }
    val snackbarHostState = remember { SnackbarHostState() }
    val showCities = destination == Destination.CITIES

    BackHandler(enabled = showCities) {
        destination = Destination.WEATHER
    }

    LaunchedEffect(state.notice) {
        val message = state.notice
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearNotice()
        }
    }

    LaunchedEffect(showCities) {
        if (showCities) viewModel.loadCitySummaries()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        WeatherScreen(
            state = state,
            onOpenCities = { destination = Destination.CITIES },
            onLocationClick = onLocationClick,
            onSwitchToLocation = viewModel::selectCurrentLocationPage,
            onRefresh = viewModel::refresh,
            onToggleUnit = {
                viewModel.setTemperatureUnit(
                    if (state.temperatureUnit == io.github.spockets906.iweather.core.model.TemperatureUnit.CELSIUS) {
                        io.github.spockets906.iweather.core.model.TemperatureUnit.FAHRENHEIT
                    } else {
                        io.github.spockets906.iweather.core.model.TemperatureUnit.CELSIUS
                    }
                )
            },
            onSelectCity = viewModel::selectCity,
            onSelectWeatherSource = viewModel::setWeatherSource,
            onSetCaiyunApiKey = viewModel::setCaiyunApiKey,
            onSelectTemperatureUnit = viewModel::setTemperatureUnit,
            onSelectFontMode = viewModel::setFontMode,
            onImportFont = viewModel::importCustomFont,
            onDeleteCustomFont = viewModel::deleteCustomFont,
            modifier = Modifier.fillMaxSize(),
        )

        AnimatedVisibility(
            visible = showCities,
            enter = fadeIn(animationSpec = tween(durationMillis = 320)),
            exit = fadeOut(animationSpec = tween(durationMillis = 280)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable(onClick = { destination = Destination.WEATHER }),
            )
        }

        AnimatedVisibility(
            visible = showCities,
            enter = slideInVertically(
                initialOffsetY = { fullHeight -> fullHeight },
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
            ),
            exit = slideOutVertically(
                targetOffsetY = { fullHeight -> fullHeight },
                animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
            ),
        ) {
            CitiesScreen(
                state = state,
                onBack = { destination = Destination.WEATHER },
                onQueryChange = viewModel::onSearchQueryChange,
                onCitySelected = { city ->
                    viewModel.addAndSelectCity(city)
                    destination = Destination.WEATHER
                },
                onLocationSelected = {
                    viewModel.selectCurrentLocationPage()
                    destination = Destination.WEATHER
                },
                onRemoveCity = viewModel::removeCity,
                modifier = Modifier.fillMaxSize(),
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 84.dp),
        )
    }
}
