package com.cineviewfinder.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cineviewfinder.app.data.preferences.UserPreferencesRepository
import com.cineviewfinder.app.data.preferences.UserSettings
import com.cineviewfinder.app.domain.model.AppThemeMode
import com.cineviewfinder.app.ui.navigation.CineNavGraph
import com.cineviewfinder.app.ui.theme.CineViewfinderTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Hérite de `FragmentActivity` (sous-classe de `ComponentActivity`) afin de supporter
 * nativement `BiometricPrompt` pour le déverrouillage biométrique des projets protégés.
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var preferencesRepository: UserPreferencesRepository

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val settings by preferencesRepository.settingsFlow.collectAsStateWithLifecycle(
                initialValue = UserSettings()
            )
            val windowSizeClass = calculateWindowSizeClass(this)

            val darkTheme = when (settings.themeMode) {
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            CineViewfinderTheme(darkTheme = darkTheme) {
                CineNavGraph(
                    windowSizeClass = windowSizeClass,
                    userSettings = settings
                )
            }
        }
    }
}
