package com.exercisetracker.app.data.remote

import retrofit2.http.GET
import retrofit2.http.Path

/**
 * WorkoutX v1. Paths are relative to the base URL (`https://api.workoutxapp.com/v1/`).
 * The API key is added by an OkHttp interceptor, never as a query parameter.
 */
interface WorkoutXApi {

    @GET("exercises/name/{name}")
    suspend fun searchByName(@Path("name") name: String): SearchResponseDto

    @GET("exercises/exercise/{id}")
    suspend fun getExercise(@Path("id") id: String): ExerciseDetailDto
}
