package com.exercisetracker.app.ui.search

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.exercisetracker.app.data.cache.Clock
import com.exercisetracker.app.domain.model.Exercise
import com.exercisetracker.app.domain.model.ExerciseDetail
import com.exercisetracker.app.domain.model.ExerciseError
import com.exercisetracker.app.domain.repository.ExerciseRepository
import com.exercisetracker.app.domain.usecase.SearchExercisesUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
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
class SearchViewModelTest {

    private class FakeRepository : ExerciseRepository {
        val calls = mutableListOf<String>()
        var handler: suspend (String) -> Result<List<Exercise>> = { Result.success(emptyList()) }

        override suspend fun search(query: String): Result<List<Exercise>> {
            calls += query
            return handler(query)
        }

        override suspend fun getById(id: String): Result<ExerciseDetail> =
            Result.failure(ExerciseError.NotFound())
    }

    private val repository = FakeRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private var nowMillis = 0L
    private val clock = Clock { nowMillis }

    private fun viewModel(handle: SavedStateHandle = SavedStateHandle()) =
        SearchViewModel(SearchExercisesUseCase(repository), clock, handle)

    private fun exercise(id: String, name: String = "Ex $id") =
        Exercise(id, name, "chest", "pectorals", "barbell")

    @Test
    fun `initial state is Initial and makes no call`() = runTest {
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(SearchUiState.Initial, awaitItem())
            advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(emptyList<String>(), repository.calls)
    }

    @Test
    fun `query shorter than minimum stays Initial without network call`() = runTest {
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(SearchUiState.Initial, awaitItem())
            vm.onQueryChange("a")
            advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(emptyList<String>(), repository.calls)
    }

    @Test
    fun `whitespace padded short query does not search`() = runTest {
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(SearchUiState.Initial, awaitItem())
            vm.onQueryChange(" a ")
            advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(emptyList<String>(), repository.calls)
    }

    @Test
    fun `debounce waits 400 ms before searching`() = runTest {
        repository.handler = { Result.success(listOf(exercise("1"))) }
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(SearchUiState.Initial, awaitItem())
            vm.onQueryChange("pr")
            runCurrent()
            // Loading is shown immediately, but no network call until the debounce passes.
            assertEquals(SearchUiState.Loading, awaitItem())
            advanceTimeBy(SearchViewModel.DEBOUNCE_MILLIS - 1)
            runCurrent()
            expectNoEvents()
            assertEquals(emptyList<String>(), repository.calls)
            advanceTimeBy(1)
            runCurrent()
            assertEquals(SearchUiState.Results(listOf(exercise("1"))), awaitItem())
        }
        assertEquals(listOf("pr"), repository.calls)
    }

    @Test
    fun `two characters are enough to search`() = runTest {
        repository.handler = { Result.success(listOf(exercise("1"))) }
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(SearchUiState.Initial, awaitItem())
            vm.onQueryChange("ab")
            advanceUntilIdle()
            assertEquals(SearchUiState.Loading, awaitItem())
            assertEquals(SearchUiState.Results(listOf(exercise("1"))), awaitItem())
        }
        assertEquals(listOf("ab"), repository.calls)
    }

    @Test
    fun `previous results are replaced by Loading as soon as the text changes`() = runTest {
        repository.handler = { q -> Result.success(listOf(exercise(q))) }
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(SearchUiState.Initial, awaitItem())
            vm.onQueryChange("press")
            advanceUntilIdle()
            assertEquals(SearchUiState.Loading, awaitItem())
            assertEquals(SearchUiState.Results(listOf(exercise("press"))), awaitItem())
            vm.onQueryChange("bench")
            runCurrent()
            assertEquals(SearchUiState.Loading, awaitItem())
            assertEquals(listOf("press"), repository.calls)
            advanceUntilIdle()
            assertEquals(SearchUiState.Results(listOf(exercise("bench"))), awaitItem())
        }
    }

    @Test
    fun `query is restored from SavedStateHandle and searched`() = runTest {
        repository.handler = { Result.success(listOf(exercise("1"))) }
        val vm = viewModel(SavedStateHandle(mapOf("query" to "press")))
        assertEquals("press", vm.query.value)
        vm.uiState.test {
            assertEquals(SearchUiState.Initial, awaitItem())
            advanceUntilIdle()
            assertEquals(SearchUiState.Loading, awaitItem())
            assertEquals(SearchUiState.Results(listOf(exercise("1"))), awaitItem())
        }
        assertEquals(listOf("press"), repository.calls)
    }

    @Test
    fun `typed query is written to SavedStateHandle`() = runTest {
        val handle = SavedStateHandle()
        val vm = viewModel(handle)
        vm.onQueryChange("squat")
        assertEquals("squat", handle.get<String>("query"))
    }

    @Test
    fun `resubscribing after a long pause does not search again`() = runTest {
        repository.handler = { Result.success(listOf(exercise("1"))) }
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(SearchUiState.Initial, awaitItem())
            vm.onQueryChange("press")
            advanceUntilIdle()
            assertEquals(SearchUiState.Loading, awaitItem())
            awaitItem()
        }
        advanceTimeBy(60_000)
        vm.uiState.test {
            assertEquals(SearchUiState.Results(listOf(exercise("1"))), awaitItem())
            advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(listOf("press"), repository.calls)
    }

    @Test
    fun `rapid typing triggers a single search with the last query`() = runTest {
        repository.handler = { Result.success(listOf(exercise("1"))) }
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(SearchUiState.Initial, awaitItem())
            vm.onQueryChange("be")
            advanceTimeBy(100)
            vm.onQueryChange("ben")
            advanceTimeBy(100)
            vm.onQueryChange("benc")
            advanceUntilIdle()
            assertEquals(SearchUiState.Loading, awaitItem())
            assertEquals(SearchUiState.Results(listOf(exercise("1"))), awaitItem())
        }
        assertEquals(listOf("benc"), repository.calls)
    }

    @Test
    fun `same trimmed query does not search twice`() = runTest {
        repository.handler = { Result.success(listOf(exercise("1"))) }
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(SearchUiState.Initial, awaitItem())
            vm.onQueryChange("press")
            advanceUntilIdle()
            assertEquals(SearchUiState.Loading, awaitItem())
            awaitItem()
            vm.onQueryChange("press ")
            advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(listOf("press"), repository.calls)
    }

    @Test
    fun `stale slower search never overrides the newer result`() = runTest {
        repository.handler = { q ->
            if (q == "old") {
                delay(1_000)
                Result.success(listOf(exercise("old")))
            } else {
                delay(100)
                Result.success(listOf(exercise("new")))
            }
        }
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(SearchUiState.Initial, awaitItem())
            vm.onQueryChange("old")
            advanceTimeBy(SearchViewModel.DEBOUNCE_MILLIS + 1)
            runCurrent()
            assertEquals(SearchUiState.Loading, awaitItem())
            // Old request is in flight (needs 1000 ms); user types a new query.
            vm.onQueryChange("new")
            advanceUntilIdle()
            assertEquals(SearchUiState.Results(listOf(exercise("new"))), awaitItem())
            expectNoEvents()
        }
        assertEquals(listOf("old", "new"), repository.calls)
    }

    @Test
    fun `clearing the query while searching cancels it and returns to Initial`() = runTest {
        repository.handler = {
            delay(1_000)
            Result.success(listOf(exercise("1")))
        }
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(SearchUiState.Initial, awaitItem())
            vm.onQueryChange("press")
            advanceTimeBy(SearchViewModel.DEBOUNCE_MILLIS + 1)
            runCurrent()
            assertEquals(SearchUiState.Loading, awaitItem())
            vm.onQueryChange("")
            advanceUntilIdle()
            assertEquals(SearchUiState.Initial, awaitItem())
            expectNoEvents()
        }
    }

    @Test
    fun `empty list maps to Empty`() = runTest {
        repository.handler = { Result.success(emptyList()) }
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(SearchUiState.Initial, awaitItem())
            vm.onQueryChange("zzz")
            advanceUntilIdle()
            assertEquals(SearchUiState.Loading, awaitItem())
            assertEquals(SearchUiState.Empty, awaitItem())
        }
    }

    @Test
    fun `errors are mapped to distinct types including rate limit`() = runTest {
        val cases: List<Pair<ExerciseError, SearchErrorType>> = listOf(
            ExerciseError.Network() to SearchErrorType.Network,
            ExerciseError.Timeout() to SearchErrorType.Timeout,
            ExerciseError.Unauthorized() to SearchErrorType.Unauthorized,
            ExerciseError.Forbidden() to SearchErrorType.Forbidden,
            ExerciseError.RateLimited() to SearchErrorType.RateLimited,
            ExerciseError.Server() to SearchErrorType.Server,
            ExerciseError.Unknown() to SearchErrorType.Unknown,
            ExerciseError.NotFound() to SearchErrorType.Unknown,
        )
        for ((error, expected) in cases) {
            repository.handler = { Result.failure(error) }
            val vm = viewModel()
            vm.uiState.test {
                assertEquals(SearchUiState.Initial, awaitItem())
                vm.onQueryChange("press")
                advanceUntilIdle()
                assertEquals(SearchUiState.Loading, awaitItem())
                assertEquals(
                    "Failed case: ${error::class.simpleName} -> $expected",
                    SearchUiState.Error(expected),
                    awaitItem(),
                )
                cancelAndIgnoreRemainingEvents()
            }
        }
    }

    @Test
    fun `rate limited error does not retry automatically`() = runTest {
        repository.handler = { Result.failure(ExerciseError.RateLimited()) }
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(SearchUiState.Initial, awaitItem())
            vm.onQueryChange("press")
            advanceUntilIdle()
            assertEquals(SearchUiState.Loading, awaitItem())
            assertEquals(SearchUiState.Error(SearchErrorType.RateLimited), awaitItem())
            advanceTimeBy(60_000)
            expectNoEvents()
        }
        assertEquals(listOf("press"), repository.calls)
    }

    @Test
    fun `retry after error searches again and can succeed`() = runTest {
        var attempt = 0
        repository.handler = {
            if (attempt++ == 0) Result.failure(ExerciseError.Network())
            else Result.success(listOf(exercise("1")))
        }
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(SearchUiState.Initial, awaitItem())
            vm.onQueryChange("press")
            advanceUntilIdle()
            assertEquals(SearchUiState.Loading, awaitItem())
            assertEquals(SearchUiState.Error(SearchErrorType.Network), awaitItem())
            vm.onRetry()
            advanceUntilIdle()
            assertEquals(SearchUiState.Loading, awaitItem())
            assertEquals(SearchUiState.Results(listOf(exercise("1"))), awaitItem())
        }
        assertEquals(listOf("press", "press"), repository.calls)
    }

    @Test
    fun `retry is ignored during cooldown after RateLimited and allowed afterwards`() = runTest {
        repository.handler = { Result.failure(ExerciseError.RateLimited()) }
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(SearchUiState.Initial, awaitItem())
            vm.onQueryChange("press")
            advanceUntilIdle()
            assertEquals(SearchUiState.Loading, awaitItem())
            assertEquals(SearchUiState.Error(SearchErrorType.RateLimited), awaitItem())

            nowMillis += SearchViewModel.RETRY_COOLDOWN_MILLIS - 1
            vm.onRetry()
            advanceUntilIdle()
            expectNoEvents()
            assertEquals(listOf("press"), repository.calls)

            nowMillis += 1
            vm.onRetry()
            advanceUntilIdle()
            assertEquals(SearchUiState.Loading, awaitItem())
            assertEquals(SearchUiState.Error(SearchErrorType.RateLimited), awaitItem())
        }
        assertEquals(listOf("press", "press"), repository.calls)
    }

    @Test
    fun `retry is ignored during cooldown after Server error`() = runTest {
        repository.handler = { Result.failure(ExerciseError.Server()) }
        val vm = viewModel()
        vm.uiState.test {
            assertEquals(SearchUiState.Initial, awaitItem())
            vm.onQueryChange("press")
            advanceUntilIdle()
            assertEquals(SearchUiState.Loading, awaitItem())
            assertEquals(SearchUiState.Error(SearchErrorType.Server), awaitItem())
            vm.onRetry()
            advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(listOf("press"), repository.calls)
    }

    @Test
    fun `only transient errors offer retry`() {
        val retryable = SearchErrorType.entries.filter { it.retryable }.toSet()
        assertEquals(
            setOf(
                SearchErrorType.Network,
                SearchErrorType.Timeout,
                SearchErrorType.Server,
                SearchErrorType.Unknown,
                SearchErrorType.RateLimited,
            ),
            retryable,
        )
    }

    @Test
    fun `query state reflects typed text`() = runTest {
        val vm = viewModel()
        vm.onQueryChange("squat")
        assertEquals("squat", vm.query.value)
    }
}
