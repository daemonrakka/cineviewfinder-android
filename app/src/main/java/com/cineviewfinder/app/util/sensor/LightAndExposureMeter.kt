package com.cineviewfinder.app.util.sensor

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.cineviewfinder.app.domain.model.EvSource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ln

data class LightSensorReading(
    val lux: Float? = null,
    val hasHardwareSensor: Boolean = false
)

data class ExposureResult(
    val ev100: Float?,
    val source: EvSource
)

/**
 * Mesure de luminosité ambiante (Lux) et calcul de l'indice de lumination (EV100).
 *
 * Points d'attention :
 * - Certains appareils (tablettes, smartphones d'entrée de gamme) ne disposent pas de `Sensor.TYPE_LIGHT`,
 *   ou le capteur frontal est masqué par la main en mode paysage.
 * - La méthode `resolveEv100` privilégie donc l'EV calculé à partir des paramètres d'exposition réels
 *   de la caméra (`ISO`, `shutterSpeedNs`, `aperture` issus de CameraX/Camera2), qui fonctionne
 *   en portrait comme en paysage et reflète exactement la scène cadrée.
 * - Si les données caméra ne sont pas encore disponibles, elle bascule sur le calcul EV depuis les Lux.
 */
@Singleton
class LightAndExposureMeter @Inject constructor(
    private val sensorManager: SensorManager
) {
    val hasHardwareLightSensor: Boolean
        get() = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT) != null

    fun observeAmbientLux(): Flow<LightSensorReading> = callbackFlow {
        val lightSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)
        if (lightSensor == null) {
            trySend(LightSensorReading(lux = null, hasHardwareSensor = false))
            awaitClose {}
            return@callbackFlow
        }

        trySend(LightSensorReading(lux = null, hasHardwareSensor = true))

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val lux = event.values.firstOrNull()?.coerceAtLeast(0f)
                trySend(LightSensorReading(lux = lux, hasHardwareSensor = true))
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, lightSensor, SensorManager.SENSOR_DELAY_UI)

        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }

    companion object {
        private const val LN_2 = 0.6931471805599453

        /**
         * Formule photométrique standard :
         * EV100 = log2(N² / t) - log2(ISO / 100)
         * où N = ouverture (f-stop), t = temps d'exposition en secondes.
         */
        fun computeEv100FromCamera(
            aperture: Float?,
            shutterSpeedNs: Long?,
            iso: Int?
        ): Float? {
            if (aperture == null || shutterSpeedNs == null || iso == null) return null
            if (aperture <= 0f || shutterSpeedNs <= 0L || iso <= 0) return null
            val exposureSeconds = shutterSpeedNs / 1_000_000_000.0
            val evAtIso = ln((aperture * aperture) / exposureSeconds) / LN_2
            val isoOffset = ln(iso / 100.0) / LN_2
            return (evAtIso - isoOffset).toFloat()
        }

        /**
         * Fallback ISO 2720 (posemètre incident plan, constante C = 250) :
         * EV100 = log2(Lux / 2.5)
         */
        fun computeEv100FromLux(lux: Float?): Float? {
            if (lux == null || lux <= 0.01f) return null
            return (ln(lux / 2.5) / LN_2).toFloat()
        }

        fun resolveEv100(
            aperture: Float?,
            shutterSpeedNs: Long?,
            iso: Int?,
            lux: Float?
        ): ExposureResult {
            computeEv100FromCamera(aperture, shutterSpeedNs, iso)?.let {
                return ExposureResult(ev100 = it, source = EvSource.CAMERA)
            }
            computeEv100FromLux(lux)?.let {
                return ExposureResult(ev100 = it, source = EvSource.LUX)
            }
            return ExposureResult(ev100 = null, source = EvSource.NONE)
        }

        /** Formate la vitesse d'obturation en notation cinéma/photo lisible (ex. "1/50s" ou "0.5s"). */
        fun formatShutterSpeed(shutterSpeedNs: Long?): String {
            if (shutterSpeedNs == null || shutterSpeedNs <= 0L) return "--"
            val seconds = shutterSpeedNs / 1_000_000_000.0
            return if (seconds >= 0.5) {
                String.format("%.1fs", seconds)
            } else {
                val denom = (1.0 / seconds).toInt().coerceAtLeast(1)
                "1/${denom}s"
            }
        }
    }
}
