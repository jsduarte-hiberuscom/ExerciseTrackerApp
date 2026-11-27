package com.exercisetracker.app.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.exercisetracker.app.data.cache.Clock
import com.exercisetracker.app.domain.model.ExerciseError
import com.exercisetracker.app.domain.usecase.GetExerciseDetailUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DetailViewModel @Inject constructor(
    private val getExerciseDetail: GetExerciseDetailUseCase,
    private val clock: Clock,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val exerciseId: String = savedStateHandle.get<String>(KEY_EXERCISE_ID).orEmpty().trim()

    private val retryRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    // Manual retries are ignored until this instant. Only read/written from Main
    // (viewModelScope / UI callbacks), so no synchronization is needed.
    private var retryBlockedUntil = 0L

    val uiState: StateFlow<DetailUiState> = retryRequests
        .onStart { emit(Unit) }
        // A retry cancels the in-flight request: a stale result never surfaces.
        .flatMapLatest { detailFlow() }
        // Lazily (never stopped): re-subscribing must not repeat the request.
        .stateIn(
            viewModelScope,
            SharingStarted.Lazily,
            // Blank id: start directly in NotFound, no Loading flicker.
            if (exerciseId.isEmpty()) DetailUiState.Error(DetailErrorType.NotFound) else DetailUiState.Loading,
        )

    fun onRetry() {
        if (uiState.value is DetailUiState.Loading) return
        if (clock.nowMillis() < retryBlockedUntil) return
        retryRequests.tryEmit(Unit)
    }

    private fun detailFlow(): Flow<DetailUiState> = flow {
        if (exerciseId.isEmpty()) {
            emit(DetailUiState.Error(DetailErrorType.NotFound))
            return@flow
        }
        emit(DetailUiState.Loading)
        val result = try {
            getExerciseDetail(exerciseId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
        result.fold(
            onSuccess = { emit(DetailUiState.Content(it)) },
            onFailure = {
                val type = (it as? ExerciseError)?.toErrorType() ?: DetailErrorType.Unknown
                if (type.retryable) {
                    val cooldown = if (type == DetailErrorType.RateLimited || type == DetailErrorType.Server) {
                        RETRY_COOLDOWN_MILLIS
                    } else {
                        MIN_RETRY_COOLDOWN_MILLIS
                    }
                    retryBlockedUntil = clock.nowMillis() + cooldown
                }
                emit(DetailUiState.Error(type))
            },
        )
    }

    private fun ExerciseError.toErrorType(): DetailErrorType = when (this) {
        is ExerciseError.Network -> DetailErrorType.Network
        is ExerciseError.Timeout -> DetailErrorType.Timeout
        is ExerciseError.Unauthorized -> DetailErrorType.Unauthorized
        is ExerciseError.Forbidden -> DetailErrorType.Forbidden
        is ExerciseError.RateLimited -> DetailErrorType.RateLimited
        is ExerciseError.NotFound -> DetailErrorType.NotFound
        is ExerciseError.Server -> DetailErrorType.Server
        is ExerciseError.Unknown -> DetailErrorType.Unknown
    }

    companion object {
        const val RETRY_COOLDOWN_MILLIS = 5_000L
        const val MIN_RETRY_COOLDOWN_MILLIS = 1_500L
        const val KEY_EXERCISE_ID = "exerciseId"
    }
}
