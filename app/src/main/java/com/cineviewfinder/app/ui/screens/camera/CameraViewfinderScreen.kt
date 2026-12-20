package com.cineviewfinder.app.ui.screens.camera

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Surface
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridOff
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.cineviewfinder.app.data.preferences.UserSettings
import com.cineviewfinder.app.domain.model.EvSource
import com.cineviewfinder.app.domain.model.GpsFormat
import com.cineviewfinder.app.domain.model.SimulatedFocalLength
import com.cineviewfinder.app.ui.components.HorizonBubbleLevel
import com.cineviewfinder.app.ui.components.RuleOfThirdsGridOverlay
import com.cineviewfinder.app.ui.components.SimulatedFocalFramelineOverlay
import com.cineviewfinder.app.ui.components.TelemetryChip
import com.cineviewfinder.app.ui.theme.CineAmber
import com.cineviewfinder.app.ui.theme.CineCyan
import com.cineviewfinder.app.ui.theme.CineGreenLevel
import com.cineviewfinder.app.util.camera.CameraOpticsHelper
import com.cineviewfinder.app.util.camera.CameraTelemetryCaptureCallback
import com.cineviewfinder.app.util.location.GpsFormatter
import com.cineviewfinder.app.util.sensor.LightAndExposureMeter
import java.io.File

/**
 * Écran Caméra & Viseur de Champ (Director's Viewfinder).
 *
 * Points d'attention techniques implémentés :
 * 1. Cycle de vie CameraX :
 *    - `ProcessCameraProvider` est lié au `LifecycleOwner` courant et libéré dans `DisposableEffect.onDispose`
 *      pour éviter toute fuite de session caméra au retour vers le storyboard.
 *    - `ImageCapture.targetRotation` est synchronisé à chaque changement de rotation de l'écran.
 * 2. Optimisation Paysage + Portrait :
 *    - En paysage (mode principal), les commandes (déclencheur, grille, HUD, focales simulées) sont placées
 *      sur deux rails latéraux accessibles au pouce afin de laisser le viseur plein écran dégagé.
 *    - En portrait, les commandes se replient proprement en barre supérieure / inférieure.
 * 3. Fallback capteur de lumière :
 *    - Si `Sensor.TYPE_LIGHT` est absent ou masqué, la mesure EV100 reste opérationnelle en direct grâce au
 *      callback Camera2Interop (`ISO`, `shutterSpeed`, `aperture`).
 */
@Composable
fun CameraViewfinderScreen(
    windowSizeClass: WindowSizeClass,
    userSettings: UserSettings,
    onClose: () -> Unit,
    onOpenShotDetail: (Long) -> Unit,
    viewModel: CameraViewfinderViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Mode immersif plein écran pour le viseur (restauré proprement à la sortie)
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Gestion des permissions Caméra + GPS
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasCameraPermission = results[Manifest.permission.CAMERA] == true
        if (results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            viewModel.restartLocationUpdates()
        }
    }

    LaunchedEffect(Unit) {
        val missing = buildList {
            if (!hasCameraPermission) add(Manifest.permission.CAMERA)
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    // Démarrage / arrêt de la télémétrie capteurs synchronisé au cycle de vie de l'écran
    DisposableEffect(lifecycleOwner) {
        viewModel.startTelemetry(displayRotationProvider = { currentDisplayRotation(context) })
        onDispose {
            viewModel.stopTelemetry()
        }
    }

    if (!hasCameraPermission) {
        CameraPermissionFallback(
            onRequestPermission = {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.CAMERA,
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            },
            onClose = onClose
        )
        return
    }

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }

    // Synchronise la rotation de capture lors des rotations paysage ↔ portrait
    LaunchedEffect(configuration.orientation, imageCapture) {
        imageCapture?.targetRotation = currentDisplayRotation(context)
    }

    val onShutterPressed: () -> Unit = {
        val capture = imageCapture
        if (capture != null && !uiState.isCapturing) {
            triggerShutterHaptic(context)
            viewModel.setCapturing(true)
            // Fige les métadonnées exactes de l'instant T avant la fin de l'écriture disque
            val frozenMetadata = viewModel.captureTelemetrySnapshot()
            val outputFile = viewModel.createCaptureOutputFile()
            val outputOptions = ImageCapture.OutputFileOptions.Builder(outputFile).build()

            capture.takePicture(
                outputOptions,
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        viewModel.onPhotoSaved(outputFile, frozenMetadata)
                    }

                    override fun onError(exception: ImageCaptureException) {
                        outputFile.delete()
                        viewModel.onCaptureFailed(exception.message ?: "Erreur de capture")
                    }
                }
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // 1. Prévisualisation CameraX plein écran + Camera2Interop pour télémétrie exposition/optique
        CameraXPreviewSurface(
            modifier = Modifier.fillMaxSize(),
            onImageCaptureReady = { imageCapture = it },
            onOpticsResolved = viewModel::updateOpticsInfo,
            onExposureUpdate = viewModel::updateLiveExposure
        )

        // 2. Grille des tiers (activée par défaut, désactivable d'un tap)
        if (uiState.showRuleOfThirds) {
            RuleOfThirdsGridOverlay()
        }

        // 3. Cadre de focale simulée (frameline cinéma) si sélectionné
        val cropRatio = CameraOpticsHelper.computeFramelineCropRatio(
            nativeEquivalent35mm = uiState.optics.equivalent35mmFocalLength,
            simulatedFocalMm = uiState.selectedSimulatedFocal.focalMm
        )
        SimulatedFocalFramelineOverlay(
            cropRatio = cropRatio,
            focalLabel = uiState.selectedSimulatedFocal.label
        )

        // 4. Niveau à bulle électronique central (Roll / Pitch)
        if (uiState.showHud && uiState.orientation.isAvailable) {
            HorizonBubbleLevel(
                rollDegrees = uiState.orientation.rollDegrees,
                pitchDegrees = uiState.orientation.pitchDegrees,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // 5. Interface ergonomique adaptée Paysage (prioritaire) vs Portrait
        if (isLandscape) {
            LandscapeViewfinderChrome(
                uiState = uiState,
                gpsFormat = userSettings.gpsFormat,
                onClose = onClose,
                onToggleGrid = viewModel::toggleRuleOfThirds,
                onToggleHud = viewModel::toggleHudVisibility,
                onSelectFocal = viewModel::selectSimulatedFocal,
                onShutterClick = onShutterPressed,
                onLastShotClick = { uiState.lastCapturedShotId?.let(onOpenShotDetail) }
            )
        } else {
            PortraitViewfinderChrome(
                uiState = uiState,
                gpsFormat = userSettings.gpsFormat,
                onClose = onClose,
                onToggleGrid = viewModel::toggleRuleOfThirds,
                onToggleHud = viewModel::toggleHudVisibility,
                onSelectFocal = viewModel::selectSimulatedFocal,
                onShutterClick = onShutterPressed,
                onLastShotClick = { uiState.lastCapturedShotId?.let(onOpenShotDetail) }
            )
        }

        // Message d'erreur capture éventuel
        uiState.captureError?.let { error ->
            Text(
                text = error,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
                    .background(MaterialTheme.colorScheme.error, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@OptIn(ExperimentalCamera2Interop::class)
@Composable
private fun CameraXPreviewSurface(
    modifier: Modifier = Modifier,
    onImageCaptureReady: (ImageCapture) -> Unit,
    onOpticsResolved: (com.cineviewfinder.app.util.camera.CameraOpticsInfo) -> Unit,
    onExposureUpdate: (com.cineviewfinder.app.util.camera.LiveCameraExposure) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.PERFORMANCE
        }
    }

    DisposableEffect(lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var boundProvider: ProcessCameraProvider? = null

        providerFuture.addListener({
            val provider = providerFuture.get()
            boundProvider = provider

            val previewBuilder = Preview.Builder()
            // Branche le callback Camera2Interop pour lire ISO / vitesse / ouverture en direct
            Camera2Interop.Extender(previewBuilder).setSessionCaptureCallback(
                CameraTelemetryCaptureCallback(onExposureUpdate = onExposureUpdate)
            )

            val preview = previewBuilder.build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }

            val capture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .setTargetRotation(currentDisplayRotation(context))
                .build()

            try {
                provider.unbindAll()
                val camera = provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    capture
                )
                onOpticsResolved(CameraOpticsHelper.extractOpticsInfo(camera.cameraInfo))
                onImageCaptureReady(capture)
            } catch (_: Exception) {
                // La caméra peut être temporairement occupée par une autre application
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            boundProvider?.unbindAll()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}

/**
 * Mise en page prioritaire Paysage :
 * - Rail gauche (pouce gauche) : Fermer, Grille des tiers, HUD, Sélecteur rapide de focale simulée.
 * - Centre haut & bas : Bandeaux de télémétrie pro discrets (Tilt/Roll/Cap, Lux/EV, Expo, GPS).
 * - Rail droit (pouce droit) : Bouton déclencheur pro + miniature du dernier plan capturé.
 */
@Composable
private fun LandscapeViewfinderChrome(
    uiState: CameraViewfinderUiState,
    gpsFormat: GpsFormat,
    onClose: () -> Unit,
    onToggleGrid: () -> Unit,
    onToggleHud: () -> Unit,
    onSelectFocal: (SimulatedFocalLength) -> Unit,
    onShutterClick: () -> Unit,
    onLastShotClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Rail gauche ergonomique
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(72.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ViewfinderIconButton(
                icon = { Icon(Icons.Rounded.Close, contentDescription = "Fermer", tint = Color.White) },
                onClick = onClose
            )

            // Sélecteur rapide de focale simulée
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SimulatedFocalLength.entries.forEach { focal ->
                    FocalChip(
                        label = focal.label,
                        selected = uiState.selectedSimulatedFocal == focal,
                        onClick = { onSelectFocal(focal) }
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ViewfinderIconButton(
                    icon = {
                        Icon(
                            imageVector = if (uiState.showRuleOfThirds) Icons.Rounded.GridOn else Icons.Rounded.GridOff,
                            contentDescription = "Grille des tiers",
                            tint = if (uiState.showRuleOfThirds) CineAmber else Color.White
                        )
                    },
                    onClick = onToggleGrid
                )
                ViewfinderIconButton(
                    icon = {
                        Icon(
                            imageVector = if (uiState.showHud) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = "Afficher/Masquer HUD",
                            tint = if (uiState.showHud) CineCyan else Color.White
                        )
                    },
                    onClick = onToggleHud
                )
            }
        }

        // Zone centrale : bandeaux de télémétrie en haut et en bas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(horizontal = 12.dp)
        ) {
            if (uiState.showHud) {
                TopTelemetryBar(
                    uiState = uiState,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
                BottomTelemetryBar(
                    uiState = uiState,
                    gpsFormat = gpsFormat,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }

        // Rail droit : déclencheur principal au pouce droit + dernier plan
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(86.dp),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.size(48.dp))
            ShutterButton(
                isCapturing = uiState.isCapturing,
                onClick = onShutterClick
            )
            LastShotThumbnail(
                imagePath = uiState.lastCapturedImagePath,
                onClick = onLastShotClick
            )
        }
    }
}

/**
 * Mise en page responsive Portrait : entièrement fonctionnelle avec mesures Lux/EV, GPS, Tilt/Roll et focales.
 */
@Composable
private fun PortraitViewfinderChrome(
    uiState: CameraViewfinderUiState,
    gpsFormat: GpsFormat,
    onClose: () -> Unit,
    onToggleGrid: () -> Unit,
    onToggleHud: () -> Unit,
    onSelectFocal: (SimulatedFocalLength) -> Unit,
    onShutterClick: () -> Unit,
    onLastShotClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Barre haute : commandes rapides + télémétrie
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ViewfinderIconButton(
                    icon = { Icon(Icons.Rounded.Close, contentDescription = "Fermer", tint = Color.White) },
                    onClick = onClose
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ViewfinderIconButton(
                        icon = {
                            Icon(
                                imageVector = if (uiState.showRuleOfThirds) Icons.Rounded.GridOn else Icons.Rounded.GridOff,
                                contentDescription = "Grille des tiers",
                                tint = if (uiState.showRuleOfThirds) CineAmber else Color.White
                            )
                        },
                        onClick = onToggleGrid
                    )
                    ViewfinderIconButton(
                        icon = {
                            Icon(
                                imageVector = if (uiState.showHud) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                contentDescription = "HUD",
                                tint = if (uiState.showHud) CineCyan else Color.White
                            )
                        },
                        onClick = onToggleHud
                    )
                }
            }
            if (uiState.showHud) {
                TopTelemetryBar(uiState = uiState)
            }
        }

        // Zone basse : télémétrie secondaire + focales simulées + déclencheur
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (uiState.showHud) {
                BottomTelemetryBar(uiState = uiState, gpsFormat = gpsFormat)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
            ) {
                SimulatedFocalLength.entries.forEach { focal ->
                    FocalChip(
                        label = focal.label,
                        selected = uiState.selectedSimulatedFocal == focal,
                        onClick = { onSelectFocal(focal) }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.size(52.dp))
                ShutterButton(
                    isCapturing = uiState.isCapturing,
                    onClick = onShutterClick
                )
                LastShotThumbnail(
                    imagePath = uiState.lastCapturedImagePath,
                    onClick = onLastShotClick
                )
            }
        }
    }
}

@Composable
private fun TopTelemetryBar(
    uiState: CameraViewfinderUiState,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        // Inclinaison (Tilt / Pitch) & Roulis
        val tiltVal = if (uiState.orientation.isAvailable) {
            String.format("%+.1f°", uiState.orientation.pitchDegrees)
        } else "--"
        val rollVal = if (uiState.orientation.isAvailable) {
            String.format("%+.1f°", uiState.orientation.rollDegrees)
        } else "--"
        TelemetryChip(
            label = "TILT",
            value = tiltVal,
            accentColor = Color.White
        )
        TelemetryChip(
            label = "ROLL",
            value = rollVal,
            accentColor = if (uiState.orientation.isLevel) CineGreenLevel else Color.White
        )

        // Cap boussole
        val compassVal = if (uiState.orientation.isAvailable) {
            "${uiState.orientation.azimuthDegrees.toInt()}° ${uiState.orientation.cardinalDirection}"
        } else "--"
        TelemetryChip(label = "CAP", value = compassVal, accentColor = CineAmber)

        // Optique : focale réelle et équivalente 35mm
        val opticsText = buildString {
            uiState.optics.equivalent35mmFocalLength?.let { append("${it.toInt()}mm eq") } ?: append("--")
            val realMm = uiState.liveExposure.liveFocalLengthMm ?: uiState.optics.physicalFocalLengthMm
            realMm?.let { append(String.format(" (%.1f)", it)) }
        }
        TelemetryChip(label = "OPT", value = opticsText)
    }
}

@Composable
private fun BottomTelemetryBar(
    uiState: CameraViewfinderUiState,
    gpsFormat: GpsFormat,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        // Mesure lumière : Lux (avec gestion propre si capteur absent) + EV100
        val luxValue = when {
            !uiState.lightSensor.hasHardwareSensor -> "N/A"
            uiState.lightSensor.lux != null -> "${uiState.lightSensor.lux.toInt()} lx"
            else -> "--"
        }
        TelemetryChip(label = "LUX", value = luxValue)

        val evSuffix = when (uiState.evSource) {
            EvSource.CAMERA -> ""
            EvSource.LUX -> " (lx)"
            else -> ""
        }
        val evValue = uiState.computedEv100?.let { String.format("%.1f%s", it, evSuffix) } ?: "--"
        TelemetryChip(label = "EV", value = evValue, accentColor = CineCyan)

        // Exposition temps réel (ISO / Shutter / Ouverture)
        val expoVal = buildString {
            append("ISO ${uiState.liveExposure.iso ?: "--"}")
            append(" ${LightAndExposureMeter.formatShutterSpeed(uiState.liveExposure.shutterSpeedNs)}")
            val ap = uiState.liveExposure.aperture ?: uiState.optics.defaultAperture
            ap?.let { append(String.format(" f/%.1f", it)) }
        }
        TelemetryChip(label = "EXP", value = expoVal)

        // Coordonnées GPS
        val gpsVal = if (!uiState.gps.hasPermission) {
            "Non autorisé"
        } else {
            GpsFormatter.formatCoordinates(uiState.gps.latitude, uiState.gps.longitude, gpsFormat)
        }
        TelemetryChip(label = "GPS", value = gpsVal)
    }
}

@Composable
private fun ViewfinderIconButton(
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.56f))
    ) {
        icon()
    }
}

@Composable
private fun FocalChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) CineAmber else Color.Black.copy(alpha = 0.56f))
            .border(
                width = 1.dp,
                color = if (selected) CineAmber else Color.White.copy(alpha = 0.25f),
                shape = RoundedCornerShape(6.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color.Black else Color.White,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ShutterButton(
    isCapturing: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(74.dp)
            .clip(CircleShape)
            .border(3.dp, Color.White, CircleShape)
            .clickable(enabled = !isCapturing, onClick = onClick)
            .padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isCapturing) {
            CircularProgressIndicator(
                color = CineAmber,
                strokeWidth = 3.dp,
                modifier = Modifier.size(32.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}

@Composable
private fun LastShotThumbnail(
    imagePath: String?,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black.copy(alpha = 0.55f))
            .border(1.5.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
            .clickable(enabled = imagePath != null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (imagePath != null) {
            AsyncImage(
                model = File(imagePath),
                contentDescription = "Dernier plan",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = "--",
                color = Color.White.copy(alpha = 0.5f),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun CameraPermissionFallback(
    onRequestPermission: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Accès caméra requis",
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Autorisez la caméra (et optionnellement la localisation GPS) pour utiliser le viseur de champ.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onRequestPermission) { Text("Autoriser") }
            Button(onClick = onClose) { Text("Retour") }
        }
    }
}

@Suppress("DEPRECATION")
private fun currentDisplayRotation(context: Context): Int {
    val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        context.display
    } else {
        (context as? Activity)?.windowManager?.defaultDisplay
    }
    return display?.rotation ?: Surface.ROTATION_0
}

@Suppress("DEPRECATION")
private fun triggerShutterHaptic(context: Context) {
    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
    vibrator?.vibrate(VibrationEffect.createOneShot(25L, VibrationEffect.DEFAULT_AMPLITUDE))
}
