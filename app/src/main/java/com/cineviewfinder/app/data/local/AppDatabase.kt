package com.cineviewfinder.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.cineviewfinder.app.data.local.dao.ProjectDao
import com.cineviewfinder.app.data.local.dao.ShotDao
import com.cineviewfinder.app.data.local.entity.ProjectEntity
import com.cineviewfinder.app.data.local.entity.ShotEntity

@Database(
    entities = [ProjectEntity::class, ShotEntity::class],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun shotDao(): ShotDao

    companion object {
        const val DATABASE_NAME = "cine_viewfinder.db"
    }
}
