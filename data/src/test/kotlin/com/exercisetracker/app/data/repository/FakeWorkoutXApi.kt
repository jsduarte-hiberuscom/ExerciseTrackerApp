package com.exercisetracker.app.data.repository

import com.exercisetracker.app.data.remote.ExerciseDetailDto
import com.exercisetracker.app.data.remote.ExerciseDto
import com.exercisetracker.app.data.remote.SearchResponseDto
import com.exercisetracker.app.data.remote.WorkoutXApi

class FakeWorkoutXApi : WorkoutXApi {
    var searchResult: () -> List<ExerciseDto> = { emptyList() }
    var detailResult: (String) -> ExerciseDetailDto = { ExerciseDetailDto(id = it, name = "N") }
    val searchCalls = mutableListOf<String>()
    val detailCalls = mutableListOf<String>()

    override suspend fun searchByName(name: String): SearchResponseDto {
        searchCalls += name
        val items = searchResult()
        return SearchResponseDto(total = items.size, count = items.size, data = items)
    }

    override suspend fun getExercise(id: String): ExerciseDetailDto {
        detailCalls += id
        return detailResult(id)
    }
}
