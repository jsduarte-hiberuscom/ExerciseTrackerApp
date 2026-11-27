package com.exercisetracker.app.data.repository

import com.exercisetracker.app.data.cache.Clock
import com.exercisetracker.app.data.remote.FreeExerciseDbApiFactory
import com.exercisetracker.app.domain.repository.ExerciseRepository

/**
 * Builds the production repository (Retrofit/OkHttp stay internal to the data module).
 * [enableLogging] must be true only in debug builds.
 */
fun createExerciseRepository(
    enableLogging: Boolean,
    clock: Clock,
    baseUrl: String = FreeExerciseDbApiFactory.BASE_URL,
): ExerciseRepository =
    ExerciseRepositoryImpl(FreeExerciseDbApiFactory.create(enableLogging, baseUrl), clock)
