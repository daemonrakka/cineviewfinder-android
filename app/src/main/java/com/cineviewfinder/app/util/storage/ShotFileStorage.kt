package com.cineviewfinder.app.util.storage

import android.content.Context
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.cineviewfinder.app.data.local.entity.ShotMetadata
import com.cineviewfinder.app.domain.model.EvSource
import com.cineviewfinder.app.util.sensor.LightAndExposureMeter
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class ImportedShotFile(
    val file: File,
    val metadata: ShotMetadata
)

/**
 * Gère le stockage interne privé des photos (`filesDir/shots/project_<id>/`)
 * afin qu'aucune image de repérage confidentiel ne soit exposée dans la galerie publique.
 */
@Singleton
class ShotFileStorage @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val rootDir: File
        get() = File(context.filesDir, "shots").apply { mkdirs() }

    fun createShotOutputFile(projectId: Long): File {
        val projectDir = File(rootDir, "project_$projectId").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        return File(projectDir, "SHOT_$stamp.jpg")
    }

    fun copyShotFile(sourceFile: File, targetProjectId: Long): File? {
        if (!sourceFile.exists()) return null
        val targetDir = File(rootDir, "project_$targetProjectId").apply { mkdirs() }
        val targetFile = File(targetDir, "SHOT_${UUID.randomUUID()}.jpg")
        return runCatching { sourceFile.copyTo(targetFile, overwrite = true) }.getOrNull()
    }

    fun deleteProjectDirectory(projectId: Long) {
        File(rootDir, "project_$projectId").deleteRecursively()
    }

    /**
     * Copie une image sélectionnée dans la galerie vers le stockage privé
     * et en extrait les métadonnées EXIF disponibles (ISO, vitesse, ouverture, focale, GPS).
     */
    fun importFromUriWithExif(
        context: Context,
        sourceUri: Uri,
        projectId: Long
    ): ImportedShotFile? {
        val destFile = createShotOutputFile(projectId)
        val copied = runCatching {
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
            }
            destFile.exists() && destFile.length() > 0L
        }.getOrDefault(false)

        if (!copied) {
            destFile.delete()
            return null
        }

        val metadata = extractExifMetadata(destFile)
        return ImportedShotFile(file = destFile, metadata = metadata)
    }

    private fun extractExifMetadata(file: File): ShotMetadata {
        return runCatching {
            val exif = ExifInterface(file.absolutePath)
            val iso = exif.getAttributeInt(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, -1)
                .takeIf { it > 0 }
            val exposureSec = exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, -1.0)
                .takeIf { it > 0.0 }
            val shutterNs = exposureSec?.let { (it * 1_000_000_000.0).toLong() }
            val aperture = exif.getAttributeDouble(ExifInterface.TAG_F_NUMBER, -1.0)
                .takeIf { it > 0.0 }?.toFloat()
            val focalMm = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, -1.0)
                .takeIf { it > 0.0 }?.toFloat()
            val focal35 = exif.getAttributeInt(ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, -1)
                .takeIf { it > 0 }?.toFloat()
            val latLong = exif.latLong
            val alt = exif.getAltitude(Double.NaN).takeIf { !it.isNaN() }

            val ev = LightAndExposureMeter.computeEv100FromCamera(aperture, shutterNs, iso)

            ShotMetadata(
                iso = iso,
                shutterSpeedNs = shutterNs,
                aperture = aperture,
                ev100 = ev,
                evSource = if (ev != null) EvSource.CAMERA.name else EvSource.NONE.name,
                focalLengthMm = focalMm,
                focalLength35mmEq = focal35,
                latitude = latLong?.getOrNull(0),
                longitude = latLong?.getOrNull(1),
                altitudeMeters = alt
            )
        }.getOrDefault(ShotMetadata())
    }
}
