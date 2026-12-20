package com.cineviewfinder.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.cineviewfinder.app.data.local.entity.ProjectEntity
import com.cineviewfinder.app.data.local.entity.ProjectWithStats
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {

    @Query(
        """
        SELECT p.*,
               COUNT(s.id) AS shotCount,
               (SELECT s2.imagePath FROM shots s2
                WHERE s2.projectId = p.id
                ORDER BY s2.orderIndex ASC
                LIMIT 1) AS firstShotPath
        FROM projects p
        LEFT JOIN shots s ON s.projectId = p.id
        GROUP BY p.id
        ORDER BY p.updatedAt DESC
        """
    )
    fun observeProjectsWithStats(): Flow<List<ProjectWithStats>>

    @Query("SELECT * FROM projects WHERE id = :projectId")
    fun observeProjectById(projectId: Long): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :projectId")
    suspend fun getProjectById(projectId: Long): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity): Long

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Query("UPDATE projects SET title = :title, updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun renameProject(projectId: Long, title: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE projects SET isLocked = :isLocked, updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun updateLockState(projectId: Long, isLocked: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE projects SET updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun touchProject(projectId: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: Long)
}
