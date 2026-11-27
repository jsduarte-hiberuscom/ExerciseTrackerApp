package com.exercisetracker.app.data.repository

import com.exercisetracker.app.domain.model.Exercise
import com.exercisetracker.app.domain.model.ExerciseDetail

private val NON_ALPHANUMERIC = Regex("[^\\p{L}\\p{N}]+")

/** Lowercase, punctuation as spaces, collapsed: "Sit-Up" and "sit up" compare equal. */
internal fun normalizeForSearch(text: String): String =
    text.lowercase().replace(NON_ALPHANUMERIC, " ").trim()

/** The whole dataset in memory, indexed by id and searchable by name. */
internal class ExerciseCatalog(details: List<ExerciseDetail>) {

    private class Entry(val exercise: Exercise, val searchName: String)

    private val entries: List<Entry> = details.map {
        Entry(
            exercise = Exercise(
                id = it.id,
                name = it.name,
                bodyPart = it.bodyPart,
                target = it.target,
                equipment = it.equipment,
            ),
            searchName = normalizeForSearch(it.name),
        )
    }

    private val byId: Map<String, ExerciseDetail> = details.associateBy { it.id }

    fun find(id: String): ExerciseDetail? = byId[id]

    /**
     * Every word of the query must appear in the name. Names starting with the query come
     * first; the dataset order is kept inside each group.
     */
    fun search(query: String): List<Exercise> {
        val normalized = normalizeForSearch(query)
        if (normalized.isEmpty()) return emptyList()
        val tokens = normalized.split(' ')
        val (prefix, rest) = entries
            .filter { entry -> tokens.all { it in entry.searchName } }
            .partition { it.searchName.startsWith(normalized) }
        return (prefix + rest).map { it.exercise }
    }
}
