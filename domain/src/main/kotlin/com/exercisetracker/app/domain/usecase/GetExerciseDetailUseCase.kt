package com.exercisetracker.app.domain.usecase

import com.exercisetracker.app.domain.model.ExerciseDetail
import com.exercisetracker.app.domain.repository.ExerciseRepository

class GetExerciseDetailUseCase(private val repository: ExerciseRepository) {

    suspend operator fun invoke(id: String): Result<ExerciseDetail> = repository.getById(id)
}
