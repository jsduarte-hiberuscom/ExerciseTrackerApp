package com.exercisetracker.app.ui.search

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.exercisetracker.app.R
import com.exercisetracker.app.domain.model.Exercise
import com.exercisetracker.app.ui.theme.ExerciseTrackerTheme

@Composable
fun SearchRoute(
    onExerciseClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SearchScreen(
        query = query,
        state = state,
        onQueryChange = viewModel::onQueryChange,
        onRetry = viewModel::onRetry,
        onExerciseClick = onExerciseClick,
        modifier = modifier,
    )
}

@Composable
fun SearchScreen(
    query: String,
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onRetry: () -> Unit,
    onExerciseClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
            label = { Text(stringResource(R.string.search_field_label)) },
            placeholder = { Text(stringResource(R.string.search_field_placeholder)) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Filled.Clear,
                            contentDescription = stringResource(R.string.search_clear),
                        )
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    keyboardController?.hide()
                    focusManager.clearFocus()
                },
            ),
        )
        when (state) {
            SearchUiState.Initial -> StatusMessage(stringResource(R.string.search_initial))
            SearchUiState.Loading -> LoadingIndicator()
            SearchUiState.Empty -> StatusMessage(stringResource(R.string.search_empty))
            is SearchUiState.Error -> ErrorContent(state.type, onRetry)
            is SearchUiState.Results -> ResultsList(state.exercises, onExerciseClick)
        }
    }
}

@Composable
private fun StatusMessage(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun LoadingIndicator() {
    val description = stringResource(R.string.search_loading)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = description
                liveRegion = LiveRegionMode.Polite
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
    }
}

@Composable
private fun ErrorContent(type: SearchErrorType, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StatusMessage(stringResource(type.messageRes()))
        if (type.retryable) {
            Button(
                onClick = onRetry,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.search_retry))
            }
        }
    }
}

private fun SearchErrorType.messageRes(): Int = when (this) {
    SearchErrorType.Network -> R.string.search_error_network
    SearchErrorType.Timeout -> R.string.search_error_timeout
    SearchErrorType.Unauthorized -> R.string.search_error_unauthorized
    SearchErrorType.Forbidden -> R.string.search_error_forbidden
    SearchErrorType.RateLimited -> R.string.search_error_rate_limited
    SearchErrorType.Server -> R.string.search_error_server
    SearchErrorType.Unknown -> R.string.search_error_unknown
}

@Composable
private fun ResultsList(exercises: List<Exercise>, onExerciseClick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = pluralStringResource(R.plurals.search_results_count, exercises.size, exercises.size),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            items(exercises, key = { it.id }) { exercise ->
                ExerciseItem(exercise, onClick = { onExerciseClick(exercise.id) })
            }
        }
    }
}

@Composable
private fun ExerciseItem(exercise: Exercise, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(text = exercise.name, style = MaterialTheme.typography.titleMedium)
            // The dataset leaves some fields empty (e.g. equipment): hide them instead of
            // showing a label with no value.
            if (exercise.bodyPart.isNotBlank()) {
                Text(
                    text = stringResource(R.string.search_item_body_part, exercise.bodyPart),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (exercise.target.isNotBlank()) {
                Text(
                    text = stringResource(R.string.search_item_target, exercise.target),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (exercise.equipment.isNotBlank()) {
                Text(
                    text = stringResource(R.string.search_item_equipment, exercise.equipment),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun PreviewSearch(query: String, state: SearchUiState) {
    ExerciseTrackerTheme {
        SearchScreen(
            query = query,
            state = state,
            onQueryChange = {},
            onRetry = {},
            onExerciseClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SearchScreenResultsPreview() = PreviewSearch(
    "press",
    SearchUiState.Results(listOf(Exercise("1", "Bench press", "chest", "pectorals", "barbell"))),
)

@Preview(showBackground = true)
@Composable
private fun SearchScreenInitialPreview() = PreviewSearch("", SearchUiState.Initial)

@Preview(showBackground = true)
@Composable
private fun SearchScreenLoadingPreview() = PreviewSearch("press", SearchUiState.Loading)

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SearchScreenEmptyDarkPreview() = PreviewSearch("zzz", SearchUiState.Empty)

@Preview(showBackground = true, fontScale = 2f)
@Composable
private fun SearchScreenErrorLargeFontPreview() =
    PreviewSearch("press", SearchUiState.Error(SearchErrorType.Network))
