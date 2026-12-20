package com.cineviewfinder.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.cineviewfinder.app.data.local.entity.ShotEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ShotDao {

    @Query("SELECT * FROM shots WHERE projectId = :projectId ORDER BY orderIndex ASC, id ASC")
    fun observeShotsForProject(projectId: Long): Flow<List<ShotEntity>>

    @Query("SELECT * FROM shots WHERE projectId = :projectId ORDER BY orderIndex ASC, id ASC")
    suspend fun getShotsForProject(projectId: Long): List<ShotEntity>

    @Query("SELECT * FROM shots WHERE id = :shotId")
    fun observeShotById(shotId: Long): Flow<ShotEntity?>

    @Query("SELECT * FROM shots WHERE id = :shotId")
    suspend fun getShotById(shotId: Long): ShotEntity?

    @Query("SELECT MAX(orderIndex) FROM shots WHERE projectId = :projectId")
    suspend fun getMaxOrderIndex(projectId: Long): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShot(shot: ShotEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShots(shots: List<ShotEntity>)

    @Update
    suspend fun updateShot(shot: ShotEntity)

    @Update
    suspend fun updateShots(shots: List<ShotEntity>)

    @Query("DELETE FROM shots WHERE id = :shotId")
    suspend fun deleteShotById(shotId: Long)

    /**
     * Transaction atomique garantissant la cohérence de l'ordre narratif après un Drag & Drop.
     */
    @Transaction
    suspend fun persistReorderedShots(shots: List<ShotEntity>) {
        updateShots(shots)
    }
}
