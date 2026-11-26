package com.exercisetracker.app.ui.detail

import com.exercisetracker.app.domain.model.ExerciseDetail

enum class DetailErrorType(val retryable: Boolean) {
    Network(retryable = true),
    Timeout(retryable = true),
    Unauthorized(retryable = false),
    Forbidden(retryable = false),
    RateLimited(retryable = true),
    NotFound(retryable = false),
    Server(retryable = true),
    Unknown(retryable = true),
}

sealed interface DetailUiState {
    data object Loading : DetailUiState
    data class Content(val detail: ExerciseDetail) : DetailUiState
    data class Error(val type: DetailErrorType) : DetailUiState
}
