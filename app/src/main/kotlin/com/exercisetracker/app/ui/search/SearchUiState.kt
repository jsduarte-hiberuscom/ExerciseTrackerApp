package com.exercisetracker.app.ui.search

import com.exercisetracker.app.domain.model.Exercise

enum class SearchErrorType(val retryable: Boolean) {
    Network(retryable = true),
    Timeout(retryable = true),
    Unauthorized(retryable = false),
    Forbidden(retryable = false),
    RateLimited(retryable = true),
    Server(retryable = true),
    Unknown(retryable = true),
}

sealed interface SearchUiState {
    data object Initial : SearchUiState
    data object Loading : SearchUiState
    data class Results(val exercises: List<Exercise>) : SearchUiState
    data object Empty : SearchUiState
    data class Error(val type: SearchErrorType) : SearchUiState
}
