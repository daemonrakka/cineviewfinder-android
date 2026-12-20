package com.cineviewfinder.app.di

import android.content.Context
import android.hardware.SensorManager
import androidx.room.Room
import com.cineviewfinder.app.data.local.AppDatabase
import com.cineviewfinder.app.data.local.dao.ProjectDao
import com.cineviewfinder.app.data.local.dao.ShotDao
import com.cineviewfinder.app.data.repository.StoryboardRepository
import com.cineviewfinder.app.data.repository.StoryboardRepositoryImpl
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            AppDatabase.DATABASE_NAME
        ).build()

    @Provides
    fun provideProjectDao(database: AppDatabase): ProjectDao = database.projectDao()

    @Provides
    fun provideShotDao(database: AppDatabase): ShotDao = database.shotDao()

    @Provides
    @Singleton
    fun provideSensorManager(@ApplicationContext context: Context): SensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    @Provides
    @Singleton
    fun provideFusedLocationClient(@ApplicationContext context: Context): FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindStoryboardRepository(
        impl: StoryboardRepositoryImpl
    ): StoryboardRepository
}
