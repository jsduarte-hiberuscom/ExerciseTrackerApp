package com.exercisetracker.app.domain.usecase

import com.exercisetracker.app.domain.model.ExerciseDetail
import com.exercisetracker.app.domain.model.ExerciseError
import com.exercisetracker.app.domain.repository.ExerciseRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Test
import kotlin.coroutines.cancellation.CancellationException

class GetExerciseDetailUseCaseTest {

    private val repository = mockk<ExerciseRepository>()
    private val useCase = GetExerciseDetailUseCase(repository)
    private val detail = ExerciseDetail("1", "Bench Press", "chest", "pectorals", "barbell")

    @Test
    fun `success is propagated`() = runTest {
        coEvery { repository.getById("1") } returns Result.success(detail)

        val result = useCase("1")

        assertEquals(detail, result.getOrThrow())
        coVerify(exactly = 1) { repository.getById("1") }
    }

    @Test
    fun `error is propagated`() = runTest {
        val error = ExerciseError.NotFound()
        coEvery { repository.getById(any()) } returns Result.failure(error)

        val result = useCase("404")

        assertSame(error, result.exceptionOrNull())
    }

    @Test
    fun `cancellation exception is not swallowed`() = runTest {
        coEvery { repository.getById(any()) } throws CancellationException("cancelled")

        try {
            useCase("1")
            fail("Expected CancellationException")
        } catch (e: CancellationException) {
            assertEquals("cancelled", e.message)
        }
    }
}
