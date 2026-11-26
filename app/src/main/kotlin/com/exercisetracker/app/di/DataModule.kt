package com.exercisetracker.app.di

import com.exercisetracker.app.BuildConfig
import com.exercisetracker.app.data.cache.Clock
import com.exercisetracker.app.data.cache.MonotonicClock
import com.exercisetracker.app.data.repository.createExerciseRepository
import com.exercisetracker.app.domain.repository.ExerciseRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun provideClock(): Clock = MonotonicClock

    // Singleton: the in-memory cache lives inside the repository.
    @Provides
    @Singleton
    fun provideExerciseRepository(clock: Clock): ExerciseRepository = createExerciseRepository(
        baseUrl = BuildConfig.WORKOUTX_BASE_URL,
        apiKey = BuildConfig.WORKOUTX_API_KEY,
        enableLogging = BuildConfig.DEBUG,
        clock = clock,
    )
}
