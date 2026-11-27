package com.exercisetracker.app.data.remote

import com.exercisetracker.app.domain.model.ExerciseDetail

/**
 * Maps a dataset entry to the domain detail. Returns null when the entry lacks an id or a
 * name (it could not be shown or opened).
 *
 * The dataset has no body part, target or description: `bodyPart` carries the `category`
 * (strength, stretching...), `target` the primary muscles, `difficulty` the `level`, and
 * `gifUrl`/`description` stay null.
 */
fun FreeExerciseDto.toDomain(): ExerciseDetail? {
    val safeId = id?.takeIf { it.isNotBlank() } ?: return null
    val safeName = name?.takeIf { it.isNotBlank() } ?: return null
    return ExerciseDetail(
        id = safeId,
        name = safeName,
        bodyPart = category.orEmpty(),
        target = primaryMuscles.orEmpty().filter { it.isNotBlank() }.joinToString(", "),
        equipment = equipment.orEmpty(),
        secondaryMuscles = secondaryMuscles.orEmpty().filter { it.isNotBlank() },
        instructions = instructions.orEmpty().filter { it.isNotBlank() },
        gifUrl = null,
        difficulty = level.nullIfBlank(),
        mechanic = mechanic.nullIfBlank(),
        force = force.nullIfBlank(),
        description = null,
    )
}

/** Drops invalid entries and repeated ids (keeps the first occurrence). */
fun List<FreeExerciseDto>.toDomain(): List<ExerciseDetail> =
    mapNotNull { it.toDomain() }.distinctBy { it.id }

private fun String?.nullIfBlank(): String? = this?.takeIf { it.isNotBlank() }
