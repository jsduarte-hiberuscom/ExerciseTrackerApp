package com.exercisetracker.app.data.remote

import retrofit2.http.GET

/**
 * Free Exercise DB (https://github.com/yuhonas/free-exercise-db): a static, key-less
 * dataset served from GitHub. There is no search endpoint: the whole catalog (~1 MB) is
 * downloaded once and searched locally.
 */
interface FreeExerciseDbApi {

    @GET("yuhonas/free-exercise-db/main/dist/exercises.json")
    suspend fun getAll(): List<FreeExerciseDto>
}
