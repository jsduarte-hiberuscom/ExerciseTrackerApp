package com.exercisetracker.app.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExerciseMappersTest {

    @Test
    fun `maps every field of a full entry`() {
        val dto = FreeExerciseDto(
            id = "Barbell_Squat",
            name = "Barbell Squat",
            force = "push",
            level = "intermediate",
            mechanic = "compound",
            equipment = "barbell",
            primaryMuscles = listOf("quadriceps", "glutes"),
            secondaryMuscles = listOf("hamstrings", " "),
            instructions = listOf("Step 1", ""),
            category = "strength",
            images = listOf("Barbell_Squat/0.jpg"),
        )

        val detail = dto.toDomain()!!

        assertEquals("Barbell_Squat", detail.id)
        assertEquals("strength", detail.bodyPart)
        assertEquals("quadriceps, glutes", detail.target)
        assertEquals("barbell", detail.equipment)
        assertEquals(listOf("hamstrings"), detail.secondaryMuscles)
        assertEquals(listOf("Step 1"), detail.instructions)
        assertEquals("intermediate", detail.difficulty)
        assertEquals("compound", detail.mechanic)
        assertEquals("push", detail.force)
        assertNull(detail.gifUrl)
        assertNull(detail.description)
    }

    @Test
    fun `null optional fields become empty strings, empty lists or null`() {
        val detail = FreeExerciseDto(id = "1", name = "Stretch").toDomain()!!

        assertEquals("", detail.bodyPart)
        assertEquals("", detail.target)
        assertEquals("", detail.equipment)
        assertEquals(emptyList<String>(), detail.secondaryMuscles)
        assertEquals(emptyList<String>(), detail.instructions)
        assertNull(detail.difficulty)
        assertNull(detail.mechanic)
        assertNull(detail.force)
    }

    @Test
    fun `blank level, mechanic and force are normalized to null`() {
        val detail = FreeExerciseDto(id = "1", name = "A", level = " ", mechanic = "", force = "").toDomain()!!

        assertNull(detail.difficulty)
        assertNull(detail.mechanic)
        assertNull(detail.force)
    }

    @Test
    fun `entries without id or name are dropped`() {
        val list = listOf(
            FreeExerciseDto(id = null, name = "A"),
            FreeExerciseDto(id = "2", name = null),
            FreeExerciseDto(id = " ", name = "B"),
            FreeExerciseDto(id = "4", name = " "),
            FreeExerciseDto(id = "3", name = "Squat"),
        )

        assertEquals(listOf("3"), list.toDomain().map { it.id })
    }

    @Test
    fun `repeated ids are deduplicated keeping the first occurrence`() {
        val list = listOf(
            FreeExerciseDto(id = "1", name = "First"),
            FreeExerciseDto(id = "2", name = "Other"),
            FreeExerciseDto(id = "1", name = "Second"),
        )

        assertEquals(listOf("1" to "First", "2" to "Other"), list.toDomain().map { it.id to it.name })
    }
}
