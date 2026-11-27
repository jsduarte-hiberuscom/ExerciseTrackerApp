package com.exercisetracker.app.data.remote

import kotlinx.serialization.Serializable

/**
 * One entry of Free Exercise DB `dist/exercises.json`. Every field is nullable/defaulted
 * so a change in the dataset does not break parsing (`force`, `mechanic` and `equipment`
 * are `null` for some exercises).
 */
@Serializable
data class FreeExerciseDto(
    val id: String? = null,
    val name: String? = null,
    val force: String? = null,
    val level: String? = null,
    val mechanic: String? = null,
    val equipment: String? = null,
    val primaryMuscles: List<String>? = null,
    val secondaryMuscles: List<String>? = null,
    val instructions: List<String>? = null,
    val category: String? = null,
    val images: List<String>? = null,
)
