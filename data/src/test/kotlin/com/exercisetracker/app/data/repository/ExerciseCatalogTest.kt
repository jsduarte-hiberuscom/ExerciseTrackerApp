package com.exercisetracker.app.data.repository

import com.exercisetracker.app.domain.model.ExerciseDetail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExerciseCatalogTest {

    private fun detail(id: String, name: String) =
        ExerciseDetail(id = id, name = name, bodyPart = "strength", target = "chest", equipment = "barbell")

    private val catalog = ExerciseCatalog(
        listOf(
            detail("1", "Incline Bench Press"),
            detail("2", "Bench Press"),
            detail("3", "3/4 Sit-Up"),
            detail("4", "Barbell Squat"),
            detail("5", "Benchmark Row"),
        ),
    )

    private fun names(query: String) = catalog.search(query).map { it.name }

    @Test
    fun `matches by partial name ignoring case`() {
        assertEquals(listOf("Barbell Squat"), names("SQUAT"))
    }

    @Test
    fun `every word of the query must match, in any order`() {
        assertEquals(listOf("Incline Bench Press", "Bench Press"), names("press bench"))
    }

    @Test
    fun `names starting with the query come first, dataset order kept inside groups`() {
        assertEquals(
            listOf("Bench Press", "Benchmark Row", "Incline Bench Press"),
            names("bench"),
        )
    }

    @Test
    fun `punctuation is ignored so sit up matches Sit-Up`() {
        assertEquals(listOf("3/4 Sit-Up"), names("sit up"))
        assertEquals(listOf("3/4 Sit-Up"), names("sit-up"))
    }

    @Test
    fun `no match and punctuation-only queries return empty`() {
        assertEquals(emptyList<String>(), names("zzzz"))
        assertEquals(emptyList<String>(), names("--"))
    }

    @Test
    fun `search results carry the summary fields`() {
        val first = catalog.search("squat").single()

        assertEquals("4", first.id)
        assertEquals("strength", first.bodyPart)
        assertEquals("chest", first.target)
        assertEquals("barbell", first.equipment)
    }

    @Test
    fun `find returns the detail by exact id`() {
        assertEquals("Bench Press", catalog.find("2")?.name)
        assertNull(catalog.find("99"))
    }
}
