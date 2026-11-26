package com.exercisetracker.app.ui.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.exercisetracker.app.data.cache.Clock
import com.exercisetracker.app.domain.model.ExerciseError
import com.exercisetracker.app.domain.usecase.SearchExercisesUseCase
import com.exercisetracker.app.domain.usecase.SearchExercisesUseCase.Companion.MIN_QUERY_LENGTH
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchExercises: SearchExercisesUseCase,
    private val clock: Clock,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    // Backed by SavedStateHandle so the text survives process death.
    private val _query: MutableStateFlow<String> = savedStateHandle.getMutableStateFlow(KEY_QUERY, "")
    val query: StateFlow<String> = _query.asStateFlow()

    private val retryRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    // Manual retries are ignored until this instant (RateLimited / Server errors).
    private var retryBlockedUntil = 0L

    private data class Request(val query: String, val debounce: Boolean)

    val uiState: StateFlow<SearchUiState> = merge(
        _query.map { it.trim() }.distinctUntilChanged().map { Request(it, debounce = true) },
        retryRequests.map { Request(_query.value.trim(), debounce = false) },
    )
        // A new request cancels the in-flight one: stale results never surface.
        .flatMapLatest { request -> searchFlow(request) }
        // Lazily (never stopped): re-subscribing after a long background stay must not repeat the search.
        .stateIn(viewModelScope, SharingStarted.Lazily, SearchUiState.Initial)

    fun onQueryChange(value: String) {
        _query.value = value
    }

    fun onRetry() {
        if (clock.nowMillis() < retryBlockedUntil) return
        retryRequests.tryEmit(Unit)
    }

    private fun searchFlow(request: Request): Flow<SearchUiState> = flow {
        val query = request.query
        if (query.length < MIN_QUERY_LENGTH) {
            emit(SearchUiState.Initial)
            return@flow
        }
        // Loading right away so the previous query's results are not shown under the new text.
        emit(SearchUiState.Loading)
        if (request.debounce) delay(DEBOUNCE_MILLIS)
        searchExercises(query).fold(
            onSuccess = { emit(if (it.isEmpty()) SearchUiState.Empty else SearchUiState.Results(it)) },
            onFailure = {
                val type = (it as? ExerciseError)?.toErrorType() ?: SearchErrorType.Unknown
                if (type == SearchErrorType.RateLimited || type == SearchErrorType.Server) {
                    retryBlockedUntil = clock.nowMillis() + RETRY_COOLDOWN_MILLIS
                }
                emit(SearchUiState.Error(type))
            },
        )
    }

    private fun ExerciseError.toErrorType(): SearchErrorType = when (this) {
        is ExerciseError.Network -> SearchErrorType.Network
        is ExerciseError.Timeout -> SearchErrorType.Timeout
        is ExerciseError.Unauthorized -> SearchErrorType.Unauthorized
        is ExerciseError.Forbidden -> SearchErrorType.Forbidden
        is ExerciseError.RateLimited -> SearchErrorType.RateLimited
        is ExerciseError.Server -> SearchErrorType.Server
        is ExerciseError.Unknown -> SearchErrorType.Unknown
        // Searching never yields NotFound (only detail lookups do); shown as a generic error.
        is ExerciseError.NotFound -> SearchErrorType.Unknown
    }

    companion object {
        const val DEBOUNCE_MILLIS = 400L
        const val RETRY_COOLDOWN_MILLIS = 5_000L
        private const val KEY_QUERY = "query"
    }
}
