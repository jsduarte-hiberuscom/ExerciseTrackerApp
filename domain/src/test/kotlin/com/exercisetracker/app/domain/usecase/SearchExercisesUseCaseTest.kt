package com.exercisetracker.app.domain.usecase

import com.exercisetracker.app.domain.model.Exercise
import com.exercisetracker.app.domain.model.ExerciseError
import com.exercisetracker.app.domain.repository.ExerciseRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import kotlin.coroutines.cancellation.CancellationException

class SearchExercisesUseCaseTest {

    private val repository = mockk<ExerciseRepository>()
    private val useCase = SearchExercisesUseCase(repository)
    private val sample = Exercise("1", "Bench Press", "chest", "pectorals", "barbell")

    @Test
    fun `empty query returns empty list without calling repository`() = runTest {
        val result = useCase("")

        assertEquals(emptyList<Exercise>(), result.getOrThrow())
        coVerify(exactly = 0) { repository.search(any()) }
    }

    @Test
    fun `blank query returns empty list without calling repository`() = runTest {
        val result = useCase("    ")

        assertEquals(emptyList<Exercise>(), result.getOrThrow())
        coVerify(exactly = 0) { repository.search(any()) }
    }

    @Test
    fun `query shorter than 2 chars returns empty list without calling repository`() = runTest {
        val result = useCase(" a ")

        assertEquals(emptyList<Exercise>(), result.getOrThrow())
        coVerify(exactly = 0) { repository.search(any()) }
    }

    @Test
    fun `query is trimmed before reaching repository`() = runTest {
        coEvery { repository.search("bench") } returns Result.success(listOf(sample))

        val result = useCase("  bench  ")

        assertEquals(listOf(sample), result.getOrThrow())
        coVerify(exactly = 1) { repository.search("bench") }
    }

    @Test
    fun `query of exactly 2 chars calls repository`() = runTest {
        coEvery { repository.search("ab") } returns Result.success(emptyList())

        useCase("ab")

        coVerify(exactly = 1) { repository.search("ab") }
    }

    @Test
    fun `repository error is propagated`() = runTest {
        val error = ExerciseError.RateLimited()
        coEvery { repository.search(any()) } returns Result.failure(error)

        val result = useCase("bench")

        assertTrue(result.isFailure)
        assertSame(error, result.exceptionOrNull())
    }

    @Test
    fun `cancellation exception is not swallowed`() = runTest {
        coEvery { repository.search(any()) } throws CancellationException("cancelled")

        try {
            useCase("bench")
            fail("Expected CancellationException")
        } catch (e: CancellationException) {
            assertEquals("cancelled", e.message)
        }
    }
}
