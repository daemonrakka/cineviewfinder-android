package com.cineviewfinder.app.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isLocked: Boolean = false,
    val coverImagePath: String? = null
)

/**
 * Projection SQL pour le tableau de bord des projets :
 * combine le projet, le nombre total de plans et la miniature du premier plan.
 */
data class ProjectWithStats(
    @Embedded
    val project: ProjectEntity,
    val shotCount: Int,
    val firstShotPath: String?
)
