package com.cineviewfinder.app.util.camera

import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraInfo
import kotlin.math.sqrt

data class CameraOpticsInfo(
    /** Focale optique réelle en millimètres (ex. 4.7 mm sur capteur smartphone). */
    val physicalFocalLengthMm: Float? = null,
    /** Focale équivalente plein format 35mm (diagonale 43.27 mm). */
    val equivalent35mmFocalLength: Float? = null,
    /** Ouverture par défaut reportée par le capteur (ex. f/1.8). */
    val defaultAperture: Float? = null
)

data class LiveCameraExposure(
    val iso: Int? = null,
    val shutterSpeedNs: Long? = null,
    val aperture: Float? = null,
    val liveFocalLengthMm: Float? = null
)

/**
 * Extraction des caractéristiques optiques via Camera2 Interop et calcul des cadres de focales simulées.
 */
object CameraOpticsHelper {

    /** Diagonale standard d'un capteur plein format 36 x 24 mm. */
    private const val FULL_FRAME_DIAGONAL_MM = 43.266615f

    @OptIn(ExperimentalCamera2Interop::class)
    fun extractOpticsInfo(cameraInfo: CameraInfo): CameraOpticsInfo {
        return runCatching {
            val c2Info = Camera2CameraInfo.from(cameraInfo)
            val focalLengths = c2Info.getCameraCharacteristic(
                CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS
            )
            val sensorSize = c2Info.getCameraCharacteristic(
                CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE
            )
            val apertures = c2Info.getCameraCharacteristic(
                CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES
            )

            val focalMm = focalLengths?.firstOrNull()
            val eq35 = if (focalMm != null && sensorSize != null && sensorSize.width > 0f && sensorSize.height > 0f) {
                val diagonal = sqrt(
                    sensorSize.width * sensorSize.width +
                        sensorSize.height * sensorSize.height
                )
                focalMm * (FULL_FRAME_DIAGONAL_MM / diagonal)
            } else {
                null
            }

            CameraOpticsInfo(
                physicalFocalLengthMm = focalMm,
                equivalent35mmFocalLength = eq35,
                defaultAperture = apertures?.firstOrNull()
            )
        }.getOrDefault(CameraOpticsInfo())
    }

    /**
     * Calcule le ratio de recadrage [0.15 .. 1.0] pour dessiner un cadre de focale simulée (frameline)
     * dans le viseur. Retourne `null` si la focale demandée est plus large que l'optique native.
     */
    fun computeFramelineCropRatio(
        nativeEquivalent35mm: Float?,
        simulatedFocalMm: Int?
    ): Float? {
        if (simulatedFocalMm == null || nativeEquivalent35mm == null || nativeEquivalent35mm <= 0f) {
            return null
        }
        if (simulatedFocalMm <= nativeEquivalent35mm) return null
        return (nativeEquivalent35mm / simulatedFocalMm.toFloat()).coerceIn(0.15f, 0.98f)
    }
}

/**
 * Callback Camera2Interop branché sur la Preview CameraX afin d'extraire en direct
 * l'ISO, le temps de pose et l'ouverture pour le calcul EV100 en temps réel.
 *
 * Un throttling à 200 ms (~5 Hz) évite de saturer les recompositions Compose.
 */
class CameraTelemetryCaptureCallback(
    private val minIntervalMs: Long = 200L,
    private val onExposureUpdate: (LiveCameraExposure) -> Unit
) : CameraCaptureSession.CaptureCallback() {

    @Volatile
    private var lastDispatchMs: Long = 0L

    override fun onCaptureCompleted(
        session: CameraCaptureSession,
        request: CaptureRequest,
        result: TotalCaptureResult
    ) {
        val now = System.currentTimeMillis()
        if (now - lastDispatchMs < minIntervalMs) return
        lastDispatchMs = now

        val iso = result.get(CaptureResult.SENSOR_SENSITIVITY)
        val exposureNs = result.get(CaptureResult.SENSOR_EXPOSURE_TIME)
        val aperture = result.get(CaptureResult.LENS_APERTURE)
        val focal = result.get(CaptureResult.LENS_FOCAL_LENGTH)

        onExposureUpdate(
            LiveCameraExposure(
                iso = iso,
                shutterSpeedNs = exposureNs,
                aperture = aperture,
                liveFocalLengthMm = focal
            )
        )
    }
}
