package com.exercisetracker.app.data.remote

import com.exercisetracker.app.domain.model.Exercise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExerciseMappersTest {

    @Test
    fun `search dto maps to domain with empty strings for missing fields`() {
        val dto = ExerciseDto(id = "1", name = "Bench Press", bodyPart = null)

        assertEquals(Exercise("1", "Bench Press", "", "", ""), dto.toDomain())
    }

    @Test
    fun `items without id or name are dropped`() {
        val list = listOf(
            ExerciseDto(id = null, name = "A"),
            ExerciseDto(id = "2", name = null),
            ExerciseDto(id = " ", name = "B"),
            ExerciseDto(id = "3", name = "Squat"),
        )

        assertEquals(listOf("3"), list.toDomain().map { it.id })
    }

    @Test
    fun `repeated ids are deduplicated keeping the first occurrence`() {
        val list = listOf(
            ExerciseDto(id = "1", name = "First"),
            ExerciseDto(id = "2", name = "Other"),
            ExerciseDto(id = "1", name = "Second"),
        )

        assertEquals(listOf("1" to "First", "2" to "Other"), list.toDomain().map { it.id to it.name })
    }

    @Test
    fun `detail maps all fields and normalizes blanks`() {
        val dto = ExerciseDetailDto(
            id = "7",
            name = "Squat",
            bodyPart = "legs",
            target = "quads",
            equipment = "barbell",
            secondaryMuscles = listOf("glutes", " "),
            instructions = listOf("Step 1", ""),
            gifUrl = "https://x/y.gif",
            difficulty = "",
            description = "desc",
        )

        val detail = dto.toDomain("7")

        assertEquals(listOf("glutes"), detail.secondaryMuscles)
        assertEquals(listOf("Step 1"), detail.instructions)
        assertEquals("https://x/y.gif", detail.gifUrl)
        assertNull(detail.difficulty)
        assertNull(detail.mechanic)
        assertEquals("desc", detail.description)
    }

    @Test
    fun `detail falls back to requested id and empty lists`() {
        val detail = ExerciseDetailDto(name = "Squat").toDomain("42")

        assertEquals("42", detail.id)
        assertEquals(emptyList<String>(), detail.secondaryMuscles)
        assertEquals(emptyList<String>(), detail.instructions)
    }
}
