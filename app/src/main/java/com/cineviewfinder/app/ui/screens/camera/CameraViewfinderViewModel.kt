package com.cineviewfinder.app.ui.screens.camera

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cineviewfinder.app.data.local.entity.ShotMetadata
import com.cineviewfinder.app.data.preferences.UserPreferencesRepository
import com.cineviewfinder.app.data.repository.StoryboardRepository
import com.cineviewfinder.app.domain.model.EvSource
import com.cineviewfinder.app.domain.model.SimulatedFocalLength
import com.cineviewfinder.app.util.camera.CameraOpticsInfo
import com.cineviewfinder.app.util.camera.LiveCameraExposure
import com.cineviewfinder.app.util.location.GpsReading
import com.cineviewfinder.app.util.location.LocationTracker
import com.cineviewfinder.app.util.sensor.LightAndExposureMeter
import com.cineviewfinder.app.util.sensor.LightSensorReading
import com.cineviewfinder.app.util.sensor.OrientationReading
import com.cineviewfinder.app.util.sensor.OrientationSensorManager
import com.cineviewfinder.app.util.storage.ShotFileStorage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class CameraViewfinderUiState(
    val projectId: Long = 0L,
    /** Grille des tiers activée par défaut conformément au cahier des charges. */
    val showRuleOfThirds: Boolean = true,
    val showHud: Boolean = true,
    val selectedSimulatedFocal: SimulatedFocalLength = SimulatedFocalLength.NATIVE,
    val orientation: OrientationReading = OrientationReading(),
    val lightSensor: LightSensorReading = LightSensorReading(),
    val gps: GpsReading = GpsReading(),
    val optics: CameraOpticsInfo = CameraOpticsInfo(),
    val liveExposure: LiveCameraExposure = LiveCameraExposure(),
    val computedEv100: Float? = null,
    val evSource: EvSource = EvSource.NONE,
    val isCapturing: Boolean = false,
    val lastCapturedShotId: Long? = null,
    val lastCapturedImagePath: String? = null,
    val captureError: String? = null
)

@HiltViewModel
class CameraViewfinderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: StoryboardRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val orientationManager: OrientationSensorManager,
    private val lightMeter: LightAndExposureMeter,
    private val locationTracker: LocationTracker,
    private val shotFileStorage: ShotFileStorage
) : ViewModel() {

    val projectId: Long = checkNotNull(savedStateHandle["projectId"])

    private val _uiState = MutableStateFlow(CameraViewfinderUiState(projectId = projectId))
    val uiState: StateFlow<CameraViewfinderUiState> = _uiState.asStateFlow()

    private var orientationJob: Job? = null
    private var lightJob: Job? = null
    private var locationJob: Job? = null

    init {
        viewModelScope.launch {
            val defaultGrid = preferencesRepository.settingsFlow.first().defaultRuleOfThirds
            _uiState.update { it.copy(showRuleOfThirds = defaultGrid) }
        }
    }

    fun startTelemetry(displayRotationProvider: () -> Int) {
        if (orientationJob == null) {
            orientationJob = viewModelScope.launch {
                orientationManager.observeOrientation(displayRotationProvider).collect { reading ->
                    _uiState.update { it.copy(orientation = reading) }
                }
            }
        }
        if (lightJob == null) {
            lightJob = viewModelScope.launch {
                lightMeter.observeAmbientLux().collect { reading ->
                    _uiState.update { state ->
                        val exposure = LightAndExposureMeter.resolveEv100(
                            aperture = state.liveExposure.aperture ?: state.optics.defaultAperture,
                            shutterSpeedNs = state.liveExposure.shutterSpeedNs,
                            iso = state.liveExposure.iso,
                            lux = reading.lux
                        )
                        state.copy(
                            lightSensor = reading,
                            computedEv100 = exposure.ev100,
                            evSource = exposure.source
                        )
                    }
                }
            }
        }
        restartLocationUpdates()
    }

    fun restartLocationUpdates() {
        locationJob?.cancel()
        locationJob = viewModelScope.launch {
            locationTracker.observeLocation().collect { gpsReading ->
                _uiState.update { it.copy(gps = gpsReading) }
            }
        }
    }

    fun stopTelemetry() {
        orientationJob?.cancel()
        orientationJob = null
        lightJob?.cancel()
        lightJob = null
        locationJob?.cancel()
        locationJob = null
    }

    fun toggleRuleOfThirds() {
        _uiState.update { it.copy(showRuleOfThirds = !it.showRuleOfThirds) }
    }

    fun toggleHudVisibility() {
        _uiState.update { it.copy(showHud = !it.showHud) }
    }

    fun selectSimulatedFocal(focal: SimulatedFocalLength) {
        _uiState.update { it.copy(selectedSimulatedFocal = focal) }
    }

    fun updateOpticsInfo(opticsInfo: CameraOpticsInfo) {
        _uiState.update { state ->
            val exposure = LightAndExposureMeter.resolveEv100(
                aperture = state.liveExposure.aperture ?: opticsInfo.defaultAperture,
                shutterSpeedNs = state.liveExposure.shutterSpeedNs,
                iso = state.liveExposure.iso,
                lux = state.lightSensor.lux
            )
            state.copy(
                optics = opticsInfo,
                computedEv100 = exposure.ev100,
                evSource = exposure.source
            )
        }
    }

    fun updateLiveExposure(exposureData: LiveCameraExposure) {
        _uiState.update { state ->
            val effectiveAperture = exposureData.aperture ?: state.optics.defaultAperture
            val resolved = LightAndExposureMeter.resolveEv100(
                aperture = effectiveAperture,
                shutterSpeedNs = exposureData.shutterSpeedNs,
                iso = exposureData.iso,
                lux = state.lightSensor.lux
            )
            state.copy(
                liveExposure = exposureData,
                computedEv100 = resolved.ev100,
                evSource = resolved.source
            )
        }
    }

    fun createCaptureOutputFile(): File = shotFileStorage.createShotOutputFile(projectId)

    /**
     * Fige l'instantané exact de toute la télémétrie à l'instant T du déclenchement.
     */
    fun captureTelemetrySnapshot(): ShotMetadata {
        val state = _uiState.value
        val effectiveAperture = state.liveExposure.aperture ?: state.optics.defaultAperture
        val effectiveFocal = state.liveExposure.liveFocalLengthMm ?: state.optics.physicalFocalLengthMm
        return ShotMetadata(
            pitchDegrees = state.orientation.pitchDegrees.takeIf { state.orientation.isAvailable },
            rollDegrees = state.orientation.rollDegrees.takeIf { state.orientation.isAvailable },
            azimuthDegrees = state.orientation.azimuthDegrees.takeIf { state.orientation.isAvailable },
            lux = state.lightSensor.lux,
            ev100 = state.computedEv100,
            evSource = state.evSource.name,
            iso = state.liveExposure.iso,
            shutterSpeedNs = state.liveExposure.shutterSpeedNs,
            aperture = effectiveAperture,
            focalLengthMm = effectiveFocal,
            focalLength35mmEq = state.optics.equivalent35mmFocalLength,
            simulatedFocalMm = state.selectedSimulatedFocal.focalMm,
            latitude = state.gps.latitude,
            longitude = state.gps.longitude,
            altitudeMeters = state.gps.altitudeMeters
        )
    }

    fun setCapturing(capturing: Boolean) {
        _uiState.update { it.copy(isCapturing = capturing, captureError = null) }
    }

    fun onPhotoSaved(file: File, frozenMetadata: ShotMetadata) {
        viewModelScope.launch {
            val shotId = repository.addShot(projectId, file, frozenMetadata)
            _uiState.update {
                it.copy(
                    isCapturing = false,
                    lastCapturedShotId = shotId,
                    lastCapturedImagePath = file.absolutePath,
                    captureError = null
                )
            }
        }
    }

    fun onCaptureFailed(message: String) {
        _uiState.update { it.copy(isCapturing = false, captureError = message) }
    }

    override fun onCleared() {
        stopTelemetry()
        super.onCleared()
    }
}
