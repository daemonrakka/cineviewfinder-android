package com.cineviewfinder.app.util.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.cineviewfinder.app.domain.model.GpsFormat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

data class GpsReading(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val altitudeMeters: Double? = null,
    val accuracyMeters: Float? = null,
    val hasPermission: Boolean = false
)

@Singleton
class LocationTracker @Inject constructor(
    @ApplicationContext private val context: Context,
    private val fusedLocationClient: FusedLocationProviderClient
) {
    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun observeLocation(): Flow<GpsReading> = callbackFlow {
        if (!hasLocationPermission()) {
            trySend(GpsReading(hasPermission = false))
            awaitClose {}
            return@callbackFlow
        }

        trySend(GpsReading(hasPermission = true))

        // Récupère immédiatement la dernière position connue pour éviter un écran vide au démarrage
        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            if (location != null) {
                trySend(
                    GpsReading(
                        latitude = location.latitude,
                        longitude = location.longitude,
                        altitudeMeters = if (location.hasAltitude()) location.altitude else null,
                        accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
                        hasPermission = true
                    )
                )
            }
        }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3_000L)
            .setMinUpdateIntervalMillis(1_500L)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                trySend(
                    GpsReading(
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        altitudeMeters = if (loc.hasAltitude()) loc.altitude else null,
                        accuracyMeters = if (loc.hasAccuracy()) loc.accuracy else null,
                        hasPermission = true
                    )
                )
            }
        }

        fusedLocationClient.requestLocationUpdates(request, callback, Looper.getMainLooper())

        awaitClose {
            fusedLocationClient.removeLocationUpdates(callback)
        }
    }
}

object GpsFormatter {

    fun formatCoordinates(
        latitude: Double?,
        longitude: Double?,
        format: GpsFormat
    ): String {
        if (latitude == null || longitude == null) return "GPS --"
        return when (format) {
            GpsFormat.DECIMAL -> String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
            GpsFormat.DMS -> "${toDms(latitude, isLat = true)}  ${toDms(longitude, isLat = false)}"
        }
    }

    private fun toDms(value: Double, isLat: Boolean): String {
        val hemisphere = if (isLat) {
            if (value >= 0) "N" else "S"
        } else {
            if (value >= 0) "E" else "O"
        }
        val absVal = abs(value)
        val degrees = absVal.toInt()
        val minutesFull = (absVal - degrees) * 60.0
        val minutes = minutesFull.toInt()
        val seconds = (minutesFull - minutes) * 60.0
        return String.format(Locale.US, "%d°%02d'%04.1f\"%s", degrees, minutes, seconds, hemisphere)
    }
}
