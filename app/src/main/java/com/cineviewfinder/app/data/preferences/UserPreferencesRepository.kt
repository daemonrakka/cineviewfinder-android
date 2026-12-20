package com.cineviewfinder.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.cineviewfinder.app.domain.model.AppThemeMode
import com.cineviewfinder.app.domain.model.GpsFormat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.userSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cine_viewfinder_settings"
)

data class UserSettings(
    val themeMode: AppThemeMode = AppThemeMode.DARK, // Thème sombre par défaut pour préserver la vision sur le terrain
    val defaultRuleOfThirds: Boolean = true,         // Grille des tiers activée par défaut
    val gpsFormat: GpsFormat = GpsFormat.DMS,
    val autoRenumberOnDrag: Boolean = true,
    val biometricUnlockEnabled: Boolean = true
)

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_RULE_OF_THIRDS = booleanPreferencesKey("default_rule_of_thirds")
        val GPS_FORMAT = stringPreferencesKey("gps_format")
        val AUTO_RENUMBER = booleanPreferencesKey("auto_renumber_on_drag")
        val BIOMETRIC_UNLOCK = booleanPreferencesKey("biometric_unlock_enabled")
    }

    val settingsFlow: Flow<UserSettings> = context.userSettingsDataStore.data.map { prefs ->
        UserSettings(
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
                ?: AppThemeMode.DARK,
            defaultRuleOfThirds = prefs[Keys.DEFAULT_RULE_OF_THIRDS] ?: true,
            gpsFormat = prefs[Keys.GPS_FORMAT]
                ?.let { runCatching { GpsFormat.valueOf(it) }.getOrNull() }
                ?: GpsFormat.DMS,
            autoRenumberOnDrag = prefs[Keys.AUTO_RENUMBER] ?: true,
            biometricUnlockEnabled = prefs[Keys.BIOMETRIC_UNLOCK] ?: true
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.userSettingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDefaultRuleOfThirds(enabled: Boolean) {
        context.userSettingsDataStore.edit { it[Keys.DEFAULT_RULE_OF_THIRDS] = enabled }
    }

    suspend fun setGpsFormat(format: GpsFormat) {
        context.userSettingsDataStore.edit { it[Keys.GPS_FORMAT] = format.name }
    }

    suspend fun setAutoRenumberOnDrag(enabled: Boolean) {
        context.userSettingsDataStore.edit { it[Keys.AUTO_RENUMBER] = enabled }
    }

    suspend fun setBiometricUnlockEnabled(enabled: Boolean) {
        context.userSettingsDataStore.edit { it[Keys.BIOMETRIC_UNLOCK] = enabled }
    }
}
