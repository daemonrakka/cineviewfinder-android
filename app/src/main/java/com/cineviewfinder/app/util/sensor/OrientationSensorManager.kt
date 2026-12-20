package com.cineviewfinder.app.util.sensor

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

data class OrientationReading(
    /** Inclinaison verticale (Tilt) de la caméra arrière : 0° = horizon, + = contre-plongée, - = plongée. */
    val pitchDegrees: Float = 0f,
    /** Roulis latéral (niveau à bulle) adapté à l'orientation courante de l'écran : 0° = niveau parfait. */
    val rollDegrees: Float = 0f,
    /** Cap boussole de l'axe optique arrière en degrés [0, 360) : 0° = Nord, 90° = Est. */
    val azimuthDegrees: Float = 0f,
    val isAvailable: Boolean = true
) {
    val cardinalDirection: String
        get() {
            val dirs = listOf("N", "NE", "E", "SE", "S", "SO", "O", "NO")
            val index = (((azimuthDegrees + 22.5f) % 360f) / 45f).toInt().coerceIn(0, 7)
            return dirs[index]
        }

    val isLevel: Boolean
        get() = kotlin.math.abs(rollDegrees) <= 1.2f
}

/**
 * Gère l'inclinaison (pitch/roll) et la boussole (azimut) via SensorManager.
 *
 * Points d'attention :
 * - Privilégie `TYPE_ROTATION_VECTOR` (fusion matérielle accéléro + gyro + magnéto).
 * - Bascule automatiquement sur `TYPE_ACCELEROMETER` + `TYPE_MAGNETIC_FIELD` sur les appareils sans gyroscope.
 * - Calcule les angles directement depuis la matrice de rotation monde←appareil pour rester exact
 *   aussi bien en mode paysage (principal) qu'en mode portrait, sans biais de gimbal lock.
 */
@Singleton
class OrientationSensorManager @Inject constructor(
    private val sensorManager: SensorManager
) {
    fun observeOrientation(displayRotationProvider: () -> Int): Flow<OrientationReading> = callbackFlow {
        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        if (rotationSensor == null && (accelSensor == null || magSensor == null)) {
            trySend(OrientationReading(isAvailable = false))
            awaitClose {}
            return@callbackFlow
        }

        val rotationMatrix = FloatArray(9)
        val lastAccel = FloatArray(3)
        val lastMag = FloatArray(3)
        var hasAccel = false
        var hasMag = false

        // Filtre passe-bas (EMA) pour stabiliser le HUD sans latence perceptible
        var smoothPitch = 0f
        var smoothRoll = 0f
        var smoothAzSin = 0f
        var smoothAzCos = 1f
        var initialized = false
        val alpha = 0.18f

        fun emitFromMatrix(r: FloatArray) {
            // Vecteur axe optique caméra arrière en repère appareil : (0, 0, -1)
            // Dans le repère monde (X=Est, Y=Nord magnétique, Z=Ciel) : R * (0, 0, -1) = (-R[2], -R[5], -R[8])
            val camEast = -r[2]
            val camNorth = -r[5]
            val camUp = -r[8]

            val rawPitch = Math.toDegrees(asin(camUp.coerceIn(-1f, 1f).toDouble())).toFloat()
            val rawAzimuth = ((Math.toDegrees(atan2(camEast.toDouble(), camNorth.toDouble())) + 360.0) % 360.0).toFloat()

            // Vecteurs "Droite" et "Haut" de l'écran selon la rotation physique de l'affichage
            val (rx, ry, ux, uy) = when (displayRotationProvider()) {
                Surface.ROTATION_90 -> Quad(0f, -1f, 1f, 0f)    // Paysage standard (haut à gauche)
                Surface.ROTATION_180 -> Quad(-1f, 0f, 0f, -1f)  // Portrait inversé
                Surface.ROTATION_270 -> Quad(0f, 1f, -1f, 0f)   // Paysage inversé (haut à droite)
                else -> Quad(1f, 0f, 0f, 1f)                    // Portrait standard (ROTATION_0)
            }

            // Projection verticale (composante Z monde = ligne 3 de R : R[6], R[7], R[8])
            val rightWorldUp = r[6] * rx + r[7] * ry
            val upWorldUp = r[6] * ux + r[7] * uy
            val rawRoll = if (kotlin.math.abs(rawPitch) > 84f) {
                // Près du zénith/nadir, le roulis horizontal devient géométriquement indéterminé
                smoothRoll
            } else {
                Math.toDegrees(atan2(rightWorldUp.toDouble(), upWorldUp.toDouble())).toFloat()
            }

            val azRad = Math.toRadians(rawAzimuth.toDouble())
            val azSin = sin(azRad).toFloat()
            val azCos = cos(azRad).toFloat()

            if (!initialized) {
                smoothPitch = rawPitch
                smoothRoll = rawRoll
                smoothAzSin = azSin
                smoothAzCos = azCos
                initialized = true
            } else {
                smoothPitch += alpha * (rawPitch - smoothPitch)
                smoothRoll += alpha * (rawRoll - smoothRoll)
                // Lissage circulaire pour éviter les sauts brusques au passage 359° ↔ 0°
                smoothAzSin += alpha * (azSin - smoothAzSin)
                smoothAzCos += alpha * (azCos - smoothAzCos)
            }

            val filteredAzimuth = ((Math.toDegrees(atan2(smoothAzSin.toDouble(), smoothAzCos.toDouble())) + 360.0) % 360.0).toFloat()

            trySend(
                OrientationReading(
                    pitchDegrees = smoothPitch,
                    rollDegrees = smoothRoll,
                    azimuthDegrees = filteredAzimuth,
                    isAvailable = true
                )
            )
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        emitFromMatrix(rotationMatrix)
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, lastAccel, 0, 3)
                        hasAccel = true
                        if (hasMag && SensorManager.getRotationMatrix(rotationMatrix, null, lastAccel, lastMag)) {
                            emitFromMatrix(rotationMatrix)
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, lastMag, 0, 3)
                        hasMag = true
                        if (hasAccel && SensorManager.getRotationMatrix(rotationMatrix, null, lastAccel, lastMag)) {
                            emitFromMatrix(rotationMatrix)
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
            sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
        }

        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }

    private data class Quad(val rx: Float, val ry: Float, val ux: Float, val uy: Float)
}
