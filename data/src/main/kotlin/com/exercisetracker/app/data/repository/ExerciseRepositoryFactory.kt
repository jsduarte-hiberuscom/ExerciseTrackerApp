package com.exercisetracker.app.data.repository

import com.exercisetracker.app.data.cache.Clock
import com.exercisetracker.app.data.remote.WorkoutXApiFactory
import com.exercisetracker.app.domain.repository.ExerciseRepository

/**
 * Builds the production repository (Retrofit/OkHttp stay internal to the data module).
 * [enableLogging] must be true only in debug builds.
 */
fun createExerciseRepository(
    baseUrl: String,
    apiKey: String,
    enableLogging: Boolean,
    clock: Clock,
): ExerciseRepository =
    ExerciseRepositoryImpl(WorkoutXApiFactory.create(baseUrl, apiKey, enableLogging), clock)
