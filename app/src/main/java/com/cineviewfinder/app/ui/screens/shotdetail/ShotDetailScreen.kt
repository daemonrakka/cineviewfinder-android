package com.cineviewfinder.app.ui.screens.shotdetail

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.cineviewfinder.app.data.local.entity.ShotAnnotation
import com.cineviewfinder.app.data.local.entity.ShotEntity
import com.cineviewfinder.app.data.local.entity.ShotMetadata
import com.cineviewfinder.app.domain.model.CameraMovement
import com.cineviewfinder.app.domain.model.EvSource
import com.cineviewfinder.app.domain.model.GpsFormat
import com.cineviewfinder.app.domain.model.ShotSize
import com.cineviewfinder.app.ui.components.ShotMetadataHudOverlay
import com.cineviewfinder.app.ui.theme.CineAmber
import java.io.File

/**
 * Éditeur de plan & annotations.
 * - S'adapte automatiquement en 2 panneaux côte à côte sur paysage / tablette (WindowSizeClass).
 * - Permet de basculer entre le mode Viseur (HUD superposé sur la photo) et le mode Photo propre
 *   avec fiche technique éditable en dessous.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShotDetailScreen(
    windowSizeClass: WindowSizeClass,
    gpsFormat: GpsFormat,
    onNavigateBack: () -> Unit,
    viewModel: ShotDetailViewModel = hiltViewModel()
) {
    val shot by viewModel.shot.collectAsStateWithLifecycle()
    val showHudOverlay by viewModel.showHudOverlay.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    val currentShot = shot ?: return
    var confirmDelete by remember { mutableStateOf(false) }

    // États de formulaire initialisés depuis le plan chargé
    var sceneNumber by remember(currentShot.id) { mutableStateOf(currentShot.annotation.sceneNumber) }
    var shotNumber by remember(currentShot.id) { mutableStateOf(currentShot.annotation.shotNumber) }
    var shotSize by remember(currentShot.id) { mutableStateOf(ShotSize.fromNameOrDefault(currentShot.annotation.shotSize)) }
    var cameraMovement by remember(currentShot.id) { mutableStateOf(CameraMovement.fromNameOrDefault(currentShot.annotation.cameraMovement)) }
    var directorNotes by remember(currentShot.id) { mutableStateOf(currentShot.annotation.directorNotes) }
    var lightingNotes by remember(currentShot.id) { mutableStateOf(currentShot.annotation.lightingNotes) }
    var audioNotes by remember(currentShot.id) { mutableStateOf(currentShot.annotation.audioNotes) }

    // Champs métadonnées techniques modifiables manuellement sur le tournage
    var focalEqInput by remember(currentShot.id) { mutableStateOf(currentShot.metadata.focalLength35mmEq?.toInt()?.toString().orEmpty()) }
    var pitchInput by remember(currentShot.id) { mutableStateOf(currentShot.metadata.pitchDegrees?.let { String.format("%.1f", it) }.orEmpty()) }
    var rollInput by remember(currentShot.id) { mutableStateOf(currentShot.metadata.rollDegrees?.let { String.format("%.1f", it) }.orEmpty()) }
    var azimuthInput by remember(currentShot.id) { mutableStateOf(currentShot.metadata.azimuthDegrees?.toInt()?.toString().orEmpty()) }
    var evInput by remember(currentShot.id) { mutableStateOf(currentShot.metadata.ev100?.let { String.format("%.1f", it) }.orEmpty()) }
    var luxInput by remember(currentShot.id) { mutableStateOf(currentShot.metadata.lux?.toInt()?.toString().orEmpty()) }
    var isoInput by remember(currentShot.id) { mutableStateOf(currentShot.metadata.iso?.toString().orEmpty()) }
    var apertureInput by remember(currentShot.id) { mutableStateOf(currentShot.metadata.aperture?.let { String.format("%.1f", it) }.orEmpty()) }

    val buildUpdatedMetadata: () -> ShotMetadata = {
        val parsedEv = evInput.replace(',', '.').toFloatOrNull()
        val evChanged = parsedEv != currentShot.metadata.ev100
        currentShot.metadata.copy(
            focalLength35mmEq = focalEqInput.replace(',', '.').toFloatOrNull(),
            pitchDegrees = pitchInput.replace(',', '.').toFloatOrNull(),
            rollDegrees = rollInput.replace(',', '.').toFloatOrNull(),
            azimuthDegrees = azimuthInput.replace(',', '.').toFloatOrNull(),
            ev100 = parsedEv,
            evSource = if (evChanged && parsedEv != null) EvSource.MANUAL.name else currentShot.metadata.evSource,
            lux = luxInput.replace(',', '.').toFloatOrNull(),
            iso = isoInput.toIntOrNull(),
            aperture = apertureInput.replace(',', '.').toFloatOrNull()
        )
    }

    val saveChanges: () -> Unit = {
        viewModel.saveShotChanges(
            updatedAnnotation = ShotAnnotation(
                sceneNumber = sceneNumber.trim().ifEmpty { "1" },
                shotNumber = shotNumber.trim().ifEmpty { "01" },
                shotSize = shotSize.name,
                cameraMovement = cameraMovement.name,
                directorNotes = directorNotes,
                lightingNotes = lightingNotes,
                audioNotes = audioNotes
            ),
            updatedMetadata = buildUpdatedMetadata()
        )
    }

    val isWideLayout = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                    }
                },
                title = { Text("SC $sceneNumber — Plan $shotNumber") },
                actions = {
                    IconButton(onClick = viewModel::toggleHudOverlay) {
                        Icon(
                            imageVector = if (showHudOverlay) Icons.Rounded.Layers else Icons.Rounded.LayersClear,
                            contentDescription = "Basculer HUD sur photo",
                            tint = if (showHudOverlay) CineAmber else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = { viewModel.exportSlate(context, gpsFormat) }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Exporter avec slate")
                    }
                    IconButton(onClick = saveChanges) {
                        Icon(Icons.Rounded.Save, contentDescription = "Enregistrer")
                    }
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Supprimer",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            )
        }
    ) { padding ->
        val previewMetadata = buildUpdatedMetadata()

        if (isWideLayout) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                ShotPhotoPanel(
                    shot = currentShot,
                    metadata = previewMetadata,
                    sceneNumber = sceneNumber,
                    shotNumber = shotNumber,
                    showHudOverlay = showHudOverlay,
                    gpsFormat = gpsFormat,
                    onToggleHud = viewModel::toggleHudOverlay,
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight()
                        .padding(12.dp)
                )
                ShotEditorForm(
                    sceneNumber = sceneNumber,
                    onSceneChange = { sceneNumber = it },
                    shotNumber = shotNumber,
                    onShotNumberChange = { shotNumber = it },
                    shotSize = shotSize,
                    onShotSizeChange = { shotSize = it },
                    cameraMovement = cameraMovement,
                    onCameraMovementChange = { cameraMovement = it },
                    directorNotes = directorNotes,
                    onDirectorNotesChange = { directorNotes = it },
                    lightingNotes = lightingNotes,
                    onLightingNotesChange = { lightingNotes = it },
                    audioNotes = audioNotes,
                    onAudioNotesChange = { audioNotes = it },
                    focalEqInput = focalEqInput,
                    onFocalEqChange = { focalEqInput = it },
                    pitchInput = pitchInput,
                    onPitchChange = { pitchInput = it },
                    rollInput = rollInput,
                    onRollChange = { rollInput = it },
                    azimuthInput = azimuthInput,
                    onAzimuthChange = { azimuthInput = it },
                    evInput = evInput,
                    onEvChange = { evInput = it },
                    luxInput = luxInput,
                    onLuxChange = { luxInput = it },
                    isoInput = isoInput,
                    onIsoChange = { isoInput = it },
                    apertureInput = apertureInput,
                    onApertureChange = { apertureInput = it },
                    onSaveClick = saveChanges,
                    modifier = Modifier
                        .weight(0.9f)
                        .fillMaxHeight()
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
            ) {
                ShotPhotoPanel(
                    shot = currentShot,
                    metadata = previewMetadata,
                    sceneNumber = sceneNumber,
                    shotNumber = shotNumber,
                    showHudOverlay = showHudOverlay,
                    gpsFormat = gpsFormat,
                    onToggleHud = viewModel::toggleHudOverlay,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f)
                )
                ShotEditorForm(
                    sceneNumber = sceneNumber,
                    onSceneChange = { sceneNumber = it },
                    shotNumber = shotNumber,
                    onShotNumberChange = { shotNumber = it },
                    shotSize = shotSize,
                    onShotSizeChange = { shotSize = it },
                    cameraMovement = cameraMovement,
                    onCameraMovementChange = { cameraMovement = it },
                    directorNotes = directorNotes,
                    onDirectorNotesChange = { directorNotes = it },
                    lightingNotes = lightingNotes,
                    onLightingNotesChange = { lightingNotes = it },
                    audioNotes = audioNotes,
                    onAudioNotesChange = { audioNotes = it },
                    focalEqInput = focalEqInput,
                    onFocalEqChange = { focalEqInput = it },
                    pitchInput = pitchInput,
                    onPitchChange = { pitchInput = it },
                    rollInput = rollInput,
                    onRollChange = { rollInput = it },
                    azimuthInput = azimuthInput,
                    onAzimuthChange = { azimuthInput = it },
                    evInput = evInput,
                    onEvChange = { evInput = it },
                    luxInput = luxInput,
                    onLuxChange = { luxInput = it },
                    isoInput = isoInput,
                    onIsoChange = { isoInput = it },
                    apertureInput = apertureInput,
                    onApertureChange = { apertureInput = it },
                    onSaveClick = saveChanges,
                    scrollable = false,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Supprimer ce plan ?") },
            text = { Text("Cette action supprimera la photo et toutes ses annotations.") },
            confirmButton = {
                Button(onClick = {
                    confirmDelete = false
                    viewModel.deleteShot(onDeleted = onNavigateBack)
                }) {
                    Text("Supprimer")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Annuler") }
            }
        )
    }
}

@Composable
private fun ShotPhotoPanel(
    shot: ShotEntity,
    metadata: ShotMetadata,
    sceneNumber: String,
    shotNumber: String,
    showHudOverlay: Boolean,
    gpsFormat: GpsFormat,
    onToggleHud: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(Color.Black, RoundedCornerShape(10.dp))
    ) {
        AsyncImage(
            model = File(shot.imagePath),
            contentDescription = "Photo du plan",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
        if (showHudOverlay) {
            ShotMetadataHudOverlay(
                metadata = metadata,
                sceneNumber = sceneNumber,
                shotNumber = shotNumber,
                gpsFormat = gpsFormat
            )
        }
        TextButton(
            onClick = onToggleHud,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp)
                .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
        ) {
            Text(
                text = if (showHudOverlay) "Mode Viseur : ON" else "Photo propre",
                color = if (showHudOverlay) CineAmber else Color.White,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun ShotEditorForm(
    sceneNumber: String,
    onSceneChange: (String) -> Unit,
    shotNumber: String,
    onShotNumberChange: (String) -> Unit,
    shotSize: ShotSize,
    onShotSizeChange: (ShotSize) -> Unit,
    cameraMovement: CameraMovement,
    onCameraMovementChange: (CameraMovement) -> Unit,
    directorNotes: String,
    onDirectorNotesChange: (String) -> Unit,
    lightingNotes: String,
    onLightingNotesChange: (String) -> Unit,
    audioNotes: String,
    onAudioNotesChange: (String) -> Unit,
    focalEqInput: String,
    onFocalEqChange: (String) -> Unit,
    pitchInput: String,
    onPitchChange: (String) -> Unit,
    rollInput: String,
    onRollChange: (String) -> Unit,
    azimuthInput: String,
    onAzimuthChange: (String) -> Unit,
    evInput: String,
    onEvChange: (String) -> Unit,
    luxInput: String,
    onLuxChange: (String) -> Unit,
    isoInput: String,
    onIsoChange: (String) -> Unit,
    apertureInput: String,
    onApertureChange: (String) -> Unit,
    onSaveClick: () -> Unit,
    scrollable: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colModifier = if (scrollable) {
        modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    } else {
        modifier.padding(16.dp)
    }

    Column(
        modifier = colModifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Annotations de tournage", style = MaterialTheme.typography.titleMedium)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = sceneNumber,
                onValueChange = onSceneChange,
                label = { Text("N° Scène") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = shotNumber,
                onValueChange = onShotNumberChange,
                label = { Text("N° Plan") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        // Valeur de plan
        Text("Valeur de plan", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ShotSize.entries.forEach { size ->
                FilterChip(
                    selected = shotSize == size,
                    onClick = { onShotSizeChange(size) },
                    label = { Text("${size.code} • ${size.label}") }
                )
            }
        }

        // Mouvement caméra
        Text("Mouvement de caméra", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CameraMovement.entries.forEach { movement ->
                FilterChip(
                    selected = cameraMovement == movement,
                    onClick = { onCameraMovementChange(movement) },
                    label = { Text(movement.label) }
                )
            }
        }

        OutlinedTextField(
            value = directorNotes,
            onValueChange = onDirectorNotesChange,
            label = { Text("Notes de réalisation") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = lightingNotes,
            onValueChange = onLightingNotesChange,
            label = { Text("Éclairage / Chef Opérateur") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = audioNotes,
            onValueChange = onAudioNotesChange,
            label = { Text("Audio / Son") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        Text("Métadonnées techniques (ajustables sur plateau)", style = MaterialTheme.typography.titleMedium)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumericField("Focale eq. 35mm", focalEqInput, onFocalEqChange, Modifier.weight(1f))
            NumericField("EV100", evInput, onEvChange, Modifier.weight(1f))
            NumericField("Lux", luxInput, onLuxChange, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumericField("Tilt (°)", pitchInput, onPitchChange, Modifier.weight(1f))
            NumericField("Roll (°)", rollInput, onRollChange, Modifier.weight(1f))
            NumericField("Cap (°)", azimuthInput, onAzimuthChange, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumericField("ISO", isoInput, onIsoChange, Modifier.weight(1f))
            NumericField("Ouverture (f/)", apertureInput, onApertureChange, Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = onSaveClick,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Save, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Enregistrer les modifications")
        }
    }
}

@Composable
private fun NumericField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}
