package com.exercisetracker.app.domain.usecase

import com.exercisetracker.app.domain.model.Exercise
import com.exercisetracker.app.domain.repository.ExerciseRepository

class SearchExercisesUseCase(private val repository: ExerciseRepository) {

    suspend operator fun invoke(query: String): Result<List<Exercise>> {
        val trimmed = query.trim()
        if (trimmed.length < MIN_QUERY_LENGTH) return Result.success(emptyList())
        return repository.search(trimmed)
    }

    companion object {
        const val MIN_QUERY_LENGTH = 2
    }
}
