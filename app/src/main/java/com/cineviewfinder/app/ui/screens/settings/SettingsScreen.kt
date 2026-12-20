package com.cineviewfinder.app.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cineviewfinder.app.domain.model.AppThemeMode
import com.cineviewfinder.app.domain.model.GpsFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                    }
                },
                title = { Text("Paramètres") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Thème de l'interface
            Text("Apparence", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = { viewModel.setThemeMode(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }

            HorizontalDivider()

            // 2. Viseur de champ & Capteurs
            Text("Viseur de champ", style = MaterialTheme.typography.titleMedium)
            SettingSwitchRow(
                title = "Grille des tiers par défaut",
                subtitle = "Active automatiquement le quadrillage 3×3 à l'ouverture de la caméra.",
                checked = settings.defaultRuleOfThirds,
                onCheckedChange = viewModel::setDefaultRuleOfThirds
            )

            Text("Format des coordonnées GPS", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GpsFormat.entries.forEach { format ->
                    FilterChip(
                        selected = settings.gpsFormat == format,
                        onClick = { viewModel.setGpsFormat(format) },
                        label = { Text(format.label) }
                    )
                }
            }

            HorizontalDivider()

            // 3. Storyboard & Sécurité
            Text("Storyboard & Sécurité", style = MaterialTheme.typography.titleMedium)
            SettingSwitchRow(
                title = "Renumérotation automatique",
                subtitle = "Met à jour les numéros de plans (01, 02, …) après un glisser-déposer.",
                checked = settings.autoRenumberOnDrag,
                onCheckedChange = viewModel::setAutoRenumberOnDrag
            )
            SettingSwitchRow(
                title = "Déverrouillage biométrique",
                subtitle = "Autoriser l'empreinte ou le visage pour ouvrir un projet protégé par mot de passe.",
                checked = settings.biometricUnlockEnabled,
                onCheckedChange = viewModel::setBiometricUnlockEnabled
            )

            HorizontalDivider()

            // 4. Diagnostic matériel capteurs
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Diagnostic capteurs", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(6.dp))
                    val lightStatus = if (viewModel.hasHardwareLightSensor) {
                        "Capteur de luminosité (Lux) détecté. L'EV100 est calculé en priorité depuis l'exposition CameraX/Camera2 avec secours Lux."
                    } else {
                        "Aucun capteur Lux matériel détecté sur cet appareil. Le posemètre bascule automatiquement sur le calcul EV100 depuis ISO / vitesse / ouverture CameraX."
                    }
                    Text(
                        text = lightStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
