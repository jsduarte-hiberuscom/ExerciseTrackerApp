package com.exercisetracker.app.data.remote

import com.exercisetracker.app.domain.model.Exercise
import com.exercisetracker.app.domain.model.ExerciseDetail

/** Returns null when the item lacks an id or a name (it could not be shown or opened). */
fun ExerciseDto.toDomain(): Exercise? {
    val safeId = id?.takeIf { it.isNotBlank() } ?: return null
    val safeName = name?.takeIf { it.isNotBlank() } ?: return null
    return Exercise(
        id = safeId,
        name = safeName,
        bodyPart = bodyPart.orEmpty(),
        target = target.orEmpty(),
        equipment = equipment.orEmpty(),
    )
}

/** Drops invalid items and repeated ids (the API may repeat them; UI lists use the id as key). */
fun List<ExerciseDto>.toDomain(): List<Exercise> = mapNotNull { it.toDomain() }.distinctBy { it.id }

/** [requestedId] is the fallback when the response omits the id. */
fun ExerciseDetailDto.toDomain(requestedId: String): ExerciseDetail = ExerciseDetail(
    id = id?.takeIf { it.isNotBlank() } ?: requestedId,
    name = name.orEmpty(),
    bodyPart = bodyPart.orEmpty(),
    target = target.orEmpty(),
    equipment = equipment.orEmpty(),
    secondaryMuscles = secondaryMuscles.orEmpty().filter { it.isNotBlank() },
    instructions = instructions.orEmpty().filter { it.isNotBlank() },
    gifUrl = gifUrl.nullIfBlank(),
    difficulty = difficulty.nullIfBlank(),
    mechanic = mechanic.nullIfBlank(),
    force = force.nullIfBlank(),
    description = description.nullIfBlank(),
)

private fun String?.nullIfBlank(): String? = this?.takeIf { it.isNotBlank() }
