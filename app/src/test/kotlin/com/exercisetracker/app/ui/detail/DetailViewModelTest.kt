package com.exercisetracker.app.ui.detail

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.exercisetracker.app.data.cache.Clock
import com.exercisetracker.app.domain.model.Exercise
import com.exercisetracker.app.domain.model.ExerciseDetail
import com.exercisetracker.app.domain.model.ExerciseError
import com.exercisetracker.app.domain.repository.ExerciseRepository
import com.exercisetracker.app.domain.usecase.GetExerciseDetailUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DetailViewModelTest {

    private class FakeRepository : ExerciseRepository {
        val calls = mutableListOf<String>()
        var handler: suspend (String) -> Result<ExerciseDetail> = { Result.failure(ExerciseError.NotFound()) }

        override suspend fun search(query: String): Result<List<Exercise>> = Result.success(emptyList())

        override suspend fun getById(id: String): Result<ExerciseDetail> {
            calls += id
            return handler(id)
        }
    }

    private val repository = FakeRepository()
    private var nowMillis = 0L
    private val clock = Clock { nowMillis }

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(id: String? = "42"): DetailViewModel {
        val handle = if (id == null) SavedStateHandle() else SavedStateHandle(mapOf("exerciseId" to id))
        return DetailViewModel(GetExerciseDetailUseCase(repository), clock, handle)
    }

    private fun detail(id: String = "42", name: String = "Bench press") =
        ExerciseDetail(id, name, "chest", "pectorals", "barbell")

    @Test
    fun `loads detail once and emits Loading then Content`() = runTest {
        repository.handler = { Result.success(detail()) }
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(DetailUiState.Loading, awaitItem())
            advanceUntilIdle()
            assertEquals(DetailUiState.Content(detail()), awaitItem())
            expectNoEvents()
        }
        assertEquals(listOf("42"), repository.calls)
    }

    @Test
    fun `id is read from SavedStateHandle`() = runTest {
        repository.handler = { id -> Result.success(detail(id = id)) }
        val vm = viewModel("abc")
        vm.uiState.test {
            assertEquals(DetailUiState.Loading, awaitItem())
            advanceUntilIdle()
            assertEquals(DetailUiState.Content(detail(id = "abc")), awaitItem())
        }
        assertEquals(listOf("abc"), repository.calls)
    }

    @Test
    fun `missing id yields NotFound without calling the repository`() = runTest {
        val vm = viewModel(null)
        vm.uiState.test {
            // Initial value is already NotFound: no Loading flicker.
            assertEquals(DetailUiState.Error(DetailErrorType.NotFound), awaitItem())
            advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(emptyList<String>(), repository.calls)
    }

    @Test
    fun `blank id yields NotFound without calling the repository`() = runTest {
        val vm = viewModel("   ")
        assertEquals(DetailUiState.Error(DetailErrorType.NotFound), vm.uiState.value)
        vm.uiState.test {
            assertEquals(DetailUiState.Error(DetailErrorType.NotFound), awaitItem())
            advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(emptyList<String>(), repository.calls)
    }

    @Test
    fun `errors are mapped to distinct types`() = runTest {
        val cases: List<Pair<ExerciseError, DetailErrorType>> = listOf(
            ExerciseError.Network() to DetailErrorType.Network,
            ExerciseError.Timeout() to DetailErrorType.Timeout,
            ExerciseError.Unauthorized() to DetailErrorType.Unauthorized,
            ExerciseError.Forbidden() to DetailErrorType.Forbidden,
            ExerciseError.RateLimited() to DetailErrorType.RateLimited,
            ExerciseError.NotFound() to DetailErrorType.NotFound,
            ExerciseError.Server() to DetailErrorType.Server,
            ExerciseError.Unknown() to DetailErrorType.Unknown,
        )
        for ((error, expected) in cases) {
            repository.handler = { Result.failure(error) }
            val vm = viewModel()
            vm.uiState.test {
                assertEquals(DetailUiState.Loading, awaitItem())
                advanceUntilIdle()
                assertEquals(
                    "Failed case: ${error::class.simpleName} -> $expected",
                    DetailUiState.Error(expected),
                    awaitItem(),
                )
                cancelAndIgnoreRemainingEvents()
            }
        }
    }

    @Test
    fun `non domain failure maps to Unknown`() = runTest {
        repository.handler = { Result.failure(IllegalStateException("boom")) }
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(DetailUiState.Loading, awaitItem())
            advanceUntilIdle()
            assertEquals(DetailUiState.Error(DetailErrorType.Unknown), awaitItem())
        }
    }

    @Test
    fun `retry after error loads again and can succeed`() = runTest {
        var attempt = 0
        repository.handler = {
            if (attempt++ == 0) Result.failure(ExerciseError.Network()) else Result.success(detail())
        }
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(DetailUiState.Loading, awaitItem())
            advanceUntilIdle()
            assertEquals(DetailUiState.Error(DetailErrorType.Network), awaitItem())
            nowMillis += DetailViewModel.MIN_RETRY_COOLDOWN_MILLIS
            vm.onRetry()
            advanceUntilIdle()
            assertEquals(DetailUiState.Loading, awaitItem())
            assertEquals(DetailUiState.Content(detail()), awaitItem())
        }
        assertEquals(listOf("42", "42"), repository.calls)
    }

    @Test
    fun `retry is ignored during cooldown after RateLimited and allowed afterwards`() = runTest {
        repository.handler = { Result.failure(ExerciseError.RateLimited()) }
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(DetailUiState.Loading, awaitItem())
            advanceUntilIdle()
            assertEquals(DetailUiState.Error(DetailErrorType.RateLimited), awaitItem())

            nowMillis += DetailViewModel.RETRY_COOLDOWN_MILLIS - 1
            vm.onRetry()
            advanceUntilIdle()
            expectNoEvents()
            assertEquals(listOf("42"), repository.calls)

            nowMillis += 1
            vm.onRetry()
            advanceUntilIdle()
            assertEquals(DetailUiState.Loading, awaitItem())
            assertEquals(DetailUiState.Error(DetailErrorType.RateLimited), awaitItem())
        }
        assertEquals(listOf("42", "42"), repository.calls)
    }

    @Test
    fun `retry is ignored during cooldown after Server error`() = runTest {
        repository.handler = { Result.failure(ExerciseError.Server()) }
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(DetailUiState.Loading, awaitItem())
            advanceUntilIdle()
            assertEquals(DetailUiState.Error(DetailErrorType.Server), awaitItem())
            vm.onRetry()
            advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(listOf("42"), repository.calls)
    }

    @Test
    fun `retry while Loading is ignored`() = runTest {
        val first = CompletableDeferred<Result<ExerciseDetail>>()
        repository.handler = { first.await() }
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(DetailUiState.Loading, awaitItem())
            runCurrent()
            assertEquals(listOf("42"), repository.calls)

            nowMillis += 60_000
            vm.onRetry()
            runCurrent()
            // No second request: the in-flight one is untouched.
            assertEquals(listOf("42"), repository.calls)
            expectNoEvents()

            first.complete(Result.success(detail(name = "FIRST")))
            runCurrent()
            assertEquals(DetailUiState.Content(detail(name = "FIRST")), awaitItem())
            expectNoEvents()
        }
        assertEquals(listOf("42"), repository.calls)
    }

    @Test
    fun `id with special characters is passed through verbatim apart from trimming`() = runTest {
        val special = "a/b ?x=1&y#z%20ñ"
        repository.handler = { id -> Result.success(detail(id = id)) }
        val vm = viewModel("  $special  ")
        vm.uiState.test {
            assertEquals(DetailUiState.Loading, awaitItem())
            advanceUntilIdle()
            assertEquals(DetailUiState.Content(detail(id = special)), awaitItem())
        }
        assertEquals(listOf(special), repository.calls)
    }

    @Test
    fun `exception thrown by the use case maps to Unknown instead of crashing`() = runTest {
        repository.handler = { throw IllegalStateException("boom") }
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(DetailUiState.Loading, awaitItem())
            advanceUntilIdle()
            assertEquals(DetailUiState.Error(DetailErrorType.Unknown), awaitItem())
        }
    }

    @Test
    fun `NotFound is not retried automatically`() = runTest {
        repository.handler = { Result.failure(ExerciseError.NotFound()) }
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(DetailUiState.Loading, awaitItem())
            advanceUntilIdle()
            assertEquals(DetailUiState.Error(DetailErrorType.NotFound), awaitItem())
            advanceTimeBy(60_000)
            expectNoEvents()
        }
        assertEquals(listOf("42"), repository.calls)
    }

    @Test
    fun `transient errors impose a short retry cooldown`() = runTest {
        val cases = listOf(
            ExerciseError.Network() to DetailErrorType.Network,
            ExerciseError.Timeout() to DetailErrorType.Timeout,
            ExerciseError.Unknown() to DetailErrorType.Unknown,
        )
        for ((error, type) in cases) {
            repository.calls.clear()
            nowMillis = 0L
            repository.handler = { Result.failure(error) }
            val vm = viewModel()
            vm.uiState.test {
                assertEquals(DetailUiState.Loading, awaitItem())
                advanceUntilIdle()
                assertEquals(DetailUiState.Error(type), awaitItem())

                // Immediate retry is blocked.
                vm.onRetry()
                advanceUntilIdle()
                expectNoEvents()
                assertEquals(listOf("42"), repository.calls)

                nowMillis += DetailViewModel.MIN_RETRY_COOLDOWN_MILLIS - 1
                vm.onRetry()
                advanceUntilIdle()
                expectNoEvents()

                nowMillis += 1
                vm.onRetry()
                advanceUntilIdle()
                assertEquals(DetailUiState.Loading, awaitItem())
                assertEquals(DetailUiState.Error(type), awaitItem())
                assertEquals(listOf("42", "42"), repository.calls)
            }
        }
    }

    @Test
    fun `resubscribing after a pause does not reload`() = runTest {
        repository.handler = { Result.success(detail()) }
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(DetailUiState.Loading, awaitItem())
            advanceUntilIdle()
            awaitItem()
        }
        advanceTimeBy(60_000)
        vm.uiState.test {
            assertEquals(DetailUiState.Content(detail()), awaitItem())
            advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(listOf("42"), repository.calls)
    }

    @Test
    fun `only transient errors offer retry`() {
        val retryable = DetailErrorType.entries.filter { it.retryable }.toSet()
        assertEquals(
            setOf(
                DetailErrorType.Network,
                DetailErrorType.Timeout,
                DetailErrorType.RateLimited,
                DetailErrorType.Server,
                DetailErrorType.Unknown,
            ),
            retryable,
        )
    }
}
