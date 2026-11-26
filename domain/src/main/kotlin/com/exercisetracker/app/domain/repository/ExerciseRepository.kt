package com.exercisetracker.app.domain.repository

import com.exercisetracker.app.domain.model.Exercise
import com.exercisetracker.app.domain.model.ExerciseDetail

interface ExerciseRepository {
    suspend fun search(query: String): Result<List<Exercise>>

    suspend fun getById(id: String): Result<ExerciseDetail>
}
