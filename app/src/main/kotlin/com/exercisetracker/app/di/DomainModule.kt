package com.exercisetracker.app.di

import com.exercisetracker.app.domain.repository.ExerciseRepository
import com.exercisetracker.app.domain.usecase.GetExerciseDetailUseCase
import com.exercisetracker.app.domain.usecase.SearchExercisesUseCase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

// The domain module is pure JVM (no @Inject), so use cases are built here.
@Module
@InstallIn(SingletonComponent::class)
object DomainModule {

    @Provides
    fun provideSearchExercisesUseCase(repository: ExerciseRepository): SearchExercisesUseCase =
        SearchExercisesUseCase(repository)

    @Provides
    fun provideGetExerciseDetailUseCase(repository: ExerciseRepository): GetExerciseDetailUseCase =
        GetExerciseDetailUseCase(repository)
}
