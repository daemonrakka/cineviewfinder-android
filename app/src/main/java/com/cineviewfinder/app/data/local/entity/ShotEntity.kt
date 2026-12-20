package com.cineviewfinder.app.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.cineviewfinder.app.domain.model.CameraMovement
import com.cineviewfinder.app.domain.model.EvSource
import com.cineviewfinder.app.domain.model.ShotSize

@Entity(
    tableName = "shots",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"])]
)
data class ShotEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val projectId: Long,
    /** Position dans la timeline du storyboard (mise à jour lors du Drag & Drop). */
    val orderIndex: Int,
    /** Chemin absolu vers le fichier image stocké dans le stockage interne privé de l'application. */
    val imagePath: String,
    val capturedAt: Long = System.currentTimeMillis(),
    @Embedded(prefix = "meta_")
    val metadata: ShotMetadata = ShotMetadata(),
    @Embedded(prefix = "ann_")
    val annotation: ShotAnnotation = ShotAnnotation()
)

/**
 * Métadonnées techniques figées au déclenchement (et modifiables manuellement sur le plateau).
 */
data class ShotMetadata(
    val pitchDegrees: Float? = null,
    val rollDegrees: Float? = null,
    val azimuthDegrees: Float? = null,
    val lux: Float? = null,
    val ev100: Float? = null,
    val evSource: String = EvSource.NONE.name,
    val iso: Int? = null,
    val shutterSpeedNs: Long? = null,
    val aperture: Float? = null,
    val focalLengthMm: Float? = null,
    val focalLength35mmEq: Float? = null,
    val simulatedFocalMm: Int? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val altitudeMeters: Double? = null
)

/**
 * Annotations artistiques et techniques de tournage.
 */
data class ShotAnnotation(
    val sceneNumber: String = "1",
    val shotNumber: String = "01",
    val shotSize: String = ShotSize.PM.name,
    val cameraMovement: String = CameraMovement.FIXE.name,
    val directorNotes: String = "",
    val lightingNotes: String = "",
    val audioNotes: String = ""
)
