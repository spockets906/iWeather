package io.github.spockets906.iweather

import android.Manifest
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import io.github.spockets906.iweather.data.local.FontMode
import io.github.spockets906.iweather.ui.theme.GoogleSansFontFamily
import io.github.spockets906.iweather.ui.theme.IWeatherTheme
import java.io.File
import io.github.spockets906.iweather.ui.background.ScenePreviewDebug
import io.github.spockets906.iweather.ui.state.WeatherViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ScenePreviewDebug.handleIntent(this, intent)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        setContent {
            val app = application as WeatherApplication
            val viewModel: WeatherViewModel = viewModel(factory = WeatherViewModel.factory(app))
            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions(),
            ) { result ->
                if (result.values.any { it }) viewModel.loadCurrentLocation()
            }

            LaunchedEffect(Unit) {
                if (!viewModel.hasLocationPermission()) {
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                            Manifest.permission.ACCESS_FINE_LOCATION,
                        )
                    )
                }
            }

            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val fontFamily = remember(uiState.fontSettings.mode, uiState.fontSettings.customFontPath) {
                val customPath = uiState.fontSettings.customFontPath
                val customFile = customPath?.let(::File)?.takeIf { it.exists() }
                when {
                    uiState.fontSettings.mode == FontMode.SYSTEM -> FontFamily.Default
                    uiState.fontSettings.mode == FontMode.CUSTOM && customFile != null ->
                        FontFamily((100..900 step 100).map { w -> Font(customFile, weight = FontWeight(w)) })
                    else -> GoogleSansFontFamily
                }
            }

            IWeatherTheme(fontFamily = fontFamily) {
                WeatherApp(
                    viewModel = viewModel,
                    onLocationClick = {
                        if (viewModel.hasLocationPermission()) {
                            viewModel.loadCurrentLocation()
                        } else {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                )
                            )
                        }
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ScenePreviewDebug.handleIntent(this, intent)
    }
}
