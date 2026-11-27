package com.exercisetracker.app.data.repository

import com.exercisetracker.app.data.remote.FreeExerciseDbApi
import com.exercisetracker.app.data.remote.FreeExerciseDto

class FakeFreeExerciseDbApi : FreeExerciseDbApi {
    var result: suspend () -> List<FreeExerciseDto> = { emptyList() }
    var calls = 0
        private set

    override suspend fun getAll(): List<FreeExerciseDto> {
        calls++
        return result()
    }
}
