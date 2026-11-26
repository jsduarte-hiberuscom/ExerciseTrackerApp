package com.exercisetracker.app.data.remote

import kotlinx.serialization.Serializable

/** Search item. Every field is nullable/defaulted so API changes do not crash parsing. */
@Serializable
data class ExerciseDto(
    val id: String? = null,
    val name: String? = null,
    val bodyPart: String? = null,
    val target: String? = null,
    val equipment: String? = null,
)

@Serializable
data class ExerciseDetailDto(
    val id: String? = null,
    val name: String? = null,
    val bodyPart: String? = null,
    val target: String? = null,
    val equipment: String? = null,
    val secondaryMuscles: List<String>? = null,
    val instructions: List<String>? = null,
    val gifUrl: String? = null,
    val difficulty: String? = null,
    val mechanic: String? = null,
    val force: String? = null,
    val description: String? = null,
)
