package com.cineviewfinder.app.data.repository

import android.content.Context
import android.net.Uri
import com.cineviewfinder.app.data.local.dao.ProjectDao
import com.cineviewfinder.app.data.local.dao.ShotDao
import com.cineviewfinder.app.data.local.entity.ProjectEntity
import com.cineviewfinder.app.data.local.entity.ProjectWithStats
import com.cineviewfinder.app.data.local.entity.ShotAnnotation
import com.cineviewfinder.app.data.local.entity.ShotEntity
import com.cineviewfinder.app.data.local.entity.ShotMetadata
import com.cineviewfinder.app.util.security.ProjectSecurityManager
import com.cineviewfinder.app.util.storage.ShotFileStorage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

interface StoryboardRepository {
    fun observeProjectsWithStats(): Flow<List<ProjectWithStats>>
    fun observeProjectById(projectId: Long): Flow<ProjectEntity?>
    fun observeShotsForProject(projectId: Long): Flow<List<ShotEntity>>
    fun observeShotById(shotId: Long): Flow<ShotEntity?>

    suspend fun createProject(title: String, description: String, password: String?): Long
    suspend fun renameProject(projectId: Long, newTitle: String)
    suspend fun updateProjectPassword(projectId: Long, newPassword: String?)
    suspend fun verifyProjectPassword(projectId: Long, candidate: String): Boolean
    suspend fun duplicateProject(projectId: Long): Long?
    suspend fun deleteProject(projectId: Long)

    suspend fun addShot(projectId: Long, imageFile: File, metadata: ShotMetadata): Long
    suspend fun importShotFromGallery(projectId: Long, sourceUri: Uri): Long?
    suspend fun updateShot(shot: ShotEntity)
    suspend fun deleteShot(shotId: Long)
    suspend fun reorderShots(projectId: Long, orderedShots: List<ShotEntity>, autoRenumber: Boolean)
}

@Singleton
class StoryboardRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val projectDao: ProjectDao,
    private val shotDao: ShotDao,
    private val securityManager: ProjectSecurityManager,
    private val fileStorage: ShotFileStorage
) : StoryboardRepository {

    override fun observeProjectsWithStats(): Flow<List<ProjectWithStats>> =
        projectDao.observeProjectsWithStats()

    override fun observeProjectById(projectId: Long): Flow<ProjectEntity?> =
        projectDao.observeProjectById(projectId)

    override fun observeShotsForProject(projectId: Long): Flow<List<ShotEntity>> =
        shotDao.observeShotsForProject(projectId)

    override fun observeShotById(shotId: Long): Flow<ShotEntity?> =
        shotDao.observeShotById(shotId)

    override suspend fun createProject(
        title: String,
        description: String,
        password: String?
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val shouldLock = !password.isNullOrBlank()
        val projectId = projectDao.insertProject(
            ProjectEntity(
                title = title.trim(),
                description = description.trim(),
                createdAt = now,
                updatedAt = now,
                isLocked = shouldLock
            )
        )
        if (!password.isNullOrBlank()) {
            securityManager.setProjectPassword(projectId, password)
        }
        projectId
    }

    override suspend fun renameProject(projectId: Long, newTitle: String) =
        withContext(Dispatchers.IO) {
            projectDao.renameProject(projectId, newTitle.trim())
        }

    override suspend fun updateProjectPassword(projectId: Long, newPassword: String?) =
        withContext(Dispatchers.IO) {
            if (newPassword.isNullOrBlank()) {
                securityManager.removeProjectPassword(projectId)
                projectDao.updateLockState(projectId, isLocked = false)
            } else {
                securityManager.setProjectPassword(projectId, newPassword)
                projectDao.updateLockState(projectId, isLocked = true)
            }
        }

    override suspend fun verifyProjectPassword(projectId: Long, candidate: String): Boolean =
        withContext(Dispatchers.IO) {
            securityManager.verifyProjectPassword(projectId, candidate)
        }

    override suspend fun duplicateProject(projectId: Long): Long? = withContext(Dispatchers.IO) {
        val sourceProject = projectDao.getProjectById(projectId) ?: return@withContext null
        val sourceShots = shotDao.getShotsForProject(projectId)
        val now = System.currentTimeMillis()

        // Le projet dupliqué est créé non verrouillé par défaut pour que l'utilisateur puisse y accéder directement
        val newProjectId = projectDao.insertProject(
            sourceProject.copy(
                id = 0L,
                title = "${sourceProject.title} (Copie)",
                createdAt = now,
                updatedAt = now,
                isLocked = false,
                coverImagePath = null
            )
        )

        val copiedShots = sourceShots.map { shot ->
            val copiedFile = fileStorage.copyShotFile(File(shot.imagePath), newProjectId)
            shot.copy(
                id = 0L,
                projectId = newProjectId,
                imagePath = copiedFile?.absolutePath ?: shot.imagePath
            )
        }

        if (copiedShots.isNotEmpty()) {
            shotDao.insertShots(copiedShots)
        }
        newProjectId
    }

    override suspend fun deleteProject(projectId: Long) = withContext(Dispatchers.IO) {
        // Nettoyage complet : base Room (CASCADE supprime les plans), fichiers privés et hash du mot de passe
        fileStorage.deleteProjectDirectory(projectId)
        securityManager.removeProjectPassword(projectId)
        projectDao.deleteProjectById(projectId)
    }

    override suspend fun addShot(
        projectId: Long,
        imageFile: File,
        metadata: ShotMetadata
    ): Long = withContext(Dispatchers.IO) {
        val nextIndex = (shotDao.getMaxOrderIndex(projectId) ?: -1) + 1
        val formattedShotNumber = String.format("%02d", nextIndex + 1)
        val shotId = shotDao.insertShot(
            ShotEntity(
                projectId = projectId,
                orderIndex = nextIndex,
                imagePath = imageFile.absolutePath,
                capturedAt = System.currentTimeMillis(),
                metadata = metadata,
                annotation = ShotAnnotation(
                    sceneNumber = "1",
                    shotNumber = formattedShotNumber
                )
            )
        )
        projectDao.touchProject(projectId)
        shotId
    }

    override suspend fun importShotFromGallery(projectId: Long, sourceUri: Uri): Long? =
        withContext(Dispatchers.IO) {
            val imported = fileStorage.importFromUriWithExif(context, sourceUri, projectId)
                ?: return@withContext null
            addShot(projectId, imported.file, imported.metadata)
        }

    override suspend fun updateShot(shot: ShotEntity) = withContext(Dispatchers.IO) {
        shotDao.updateShot(shot)
        projectDao.touchProject(shot.projectId)
    }

    override suspend fun deleteShot(shotId: Long) = withContext(Dispatchers.IO) {
        val existing = shotDao.getShotById(shotId) ?: return@withContext
        shotDao.deleteShotById(shotId)
        File(existing.imagePath).delete()
        projectDao.touchProject(existing.projectId)
    }

    override suspend fun reorderShots(
        projectId: Long,
        orderedShots: List<ShotEntity>,
        autoRenumber: Boolean
    ) = withContext(Dispatchers.IO) {
        val updated = orderedShots.mapIndexed { index, shot ->
            shot.copy(
                orderIndex = index,
                annotation = if (autoRenumber) {
                    shot.annotation.copy(shotNumber = String.format("%02d", index + 1))
                } else {
                    shot.annotation
                }
            )
        }
        shotDao.persistReorderedShots(updated)
        projectDao.touchProject(projectId)
    }
}
