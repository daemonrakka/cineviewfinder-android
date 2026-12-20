package com.cineviewfinder.app.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cineviewfinder.app.data.preferences.UserPreferencesRepository
import com.cineviewfinder.app.data.preferences.UserSettings
import com.cineviewfinder.app.domain.model.AppThemeMode
import com.cineviewfinder.app.domain.model.GpsFormat
import com.cineviewfinder.app.util.sensor.LightAndExposureMeter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: UserPreferencesRepository,
    lightMeter: LightAndExposureMeter
) : ViewModel() {

    val settings: StateFlow<UserSettings> = preferencesRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UserSettings())

    val hasHardwareLightSensor: Boolean = lightMeter.hasHardwareLightSensor

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setDefaultRuleOfThirds(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setDefaultRuleOfThirds(enabled) }
    }

    fun setGpsFormat(format: GpsFormat) {
        viewModelScope.launch { preferencesRepository.setGpsFormat(format) }
    }

    fun setAutoRenumberOnDrag(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoRenumberOnDrag(enabled) }
    }

    fun setBiometricUnlockEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setBiometricUnlockEnabled(enabled) }
    }
}
