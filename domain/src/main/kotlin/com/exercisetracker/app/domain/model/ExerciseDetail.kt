package com.exercisetracker.app.domain.model

data class ExerciseDetail(
    val id: String,
    val name: String,
    val bodyPart: String,
    val target: String,
    val equipment: String,
    val secondaryMuscles: List<String> = emptyList(),
    val instructions: List<String> = emptyList(),
    val gifUrl: String? = null,
    val difficulty: String? = null,
    val mechanic: String? = null,
    val force: String? = null,
    val description: String? = null,
)
