package com.exercisetracker.app.ui.detail

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.exercisetracker.app.R
import com.exercisetracker.app.domain.model.ExerciseDetail
import com.exercisetracker.app.ui.theme.ExerciseTrackerTheme

@Composable
fun DetailRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    DetailScreen(
        state = state,
        onBack = onBack,
        onRetry = viewModel::onRetry,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    state: DetailUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Scaffold consumes the system insets itself: no extra safeDrawingPadding here.
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    val title = (state as? DetailUiState.Content)?.detail?.name
                        ?: stringResource(R.string.detail_title_fallback)
                    // The single screen heading: carries the full name even when truncated.
                    Text(
                        text = title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.detail_back),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            when (state) {
                DetailUiState.Loading -> LoadingIndicator()
                is DetailUiState.Content -> DetailContent(state.detail)
                is DetailUiState.Error -> ErrorContent(state.type, onRetry)
            }
        }
    }
}

@Composable
private fun LoadingIndicator() {
    val description = stringResource(R.string.detail_loading)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                liveRegion = LiveRegionMode.Polite
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator()
    }
}

@Composable
private fun ErrorContent(type: DetailErrorType, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(type.messageRes()),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (type.retryable) {
            Button(
                onClick = onRetry,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.detail_retry))
            }
        }
    }
}

private fun DetailErrorType.messageRes(): Int = when (this) {
    DetailErrorType.Network -> R.string.detail_error_network
    DetailErrorType.Timeout -> R.string.detail_error_timeout
    DetailErrorType.Unauthorized -> R.string.detail_error_unauthorized
    DetailErrorType.Forbidden -> R.string.detail_error_forbidden
    DetailErrorType.RateLimited -> R.string.detail_error_rate_limited
    DetailErrorType.NotFound -> R.string.detail_error_not_found
    DetailErrorType.Server -> R.string.detail_error_server
    DetailErrorType.Unknown -> R.string.detail_error_unknown
}

@Composable
private fun DetailContent(detail: ExerciseDetail) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = detail.name,
            style = MaterialTheme.typography.headlineSmall,
            // Visual headline only: the name is already the top bar heading, so hide it
            // from accessibility services to avoid a duplicated heading/announcement.
            modifier = Modifier.clearAndSetSemantics { },
        )
        LabeledValue(R.string.detail_body_part, detail.bodyPart)
        LabeledValue(R.string.detail_target, detail.target)
        LabeledValue(R.string.detail_equipment, detail.equipment)
        LabeledValue(
            R.string.detail_secondary_muscles,
            detail.secondaryMuscles.filter { it.isNotBlank() }.joinToString(", "),
        )
        LabeledValue(R.string.detail_difficulty, detail.difficulty)
        LabeledValue(R.string.detail_mechanic, detail.mechanic)
        LabeledValue(R.string.detail_force, detail.force)
        val description = detail.description
        if (!description.isNullOrBlank()) {
            Heading(R.string.detail_description_heading)
            Text(text = description, style = MaterialTheme.typography.bodyLarge)
        }
        val steps = detail.instructions.filter { it.isNotBlank() }
        if (steps.isNotEmpty()) {
            Heading(R.string.detail_instructions_heading)
            steps.forEachIndexed { index, step ->
                Text(
                    text = stringResource(R.string.detail_instruction_step, index + 1, step),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

@Composable
private fun Heading(@StringRes textRes: Int) {
    Text(
        text = stringResource(textRes),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier
            .padding(top = 8.dp)
            .semantics { heading() },
    )
}

/** One label-value pair in a single [Text]; hidden when the value is null or blank. */
@Composable
private fun LabeledValue(@StringRes labelRes: Int, value: String?) {
    if (value.isNullOrBlank()) return
    Text(
        text = stringResource(labelRes, value),
        style = MaterialTheme.typography.bodyLarge,
    )
}

private val previewDetail = ExerciseDetail(
    id = "1",
    name = "Bench press",
    bodyPart = "chest",
    target = "pectorals",
    equipment = "barbell",
    secondaryMuscles = listOf("triceps", "shoulders"),
    instructions = listOf("Lie on the bench.", "Lower the bar to your chest.", "Press it back up."),
    difficulty = "intermediate",
    mechanic = "compound",
    force = "push",
    description = "A classic compound chest exercise.",
)

@Composable
private fun PreviewDetail(state: DetailUiState) {
    ExerciseTrackerTheme {
        DetailScreen(state = state, onBack = {}, onRetry = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun DetailScreenContentPreview() = PreviewDetail(DetailUiState.Content(previewDetail))

@Preview(showBackground = true)
@Composable
private fun DetailScreenLoadingPreview() = PreviewDetail(DetailUiState.Loading)

@Preview(showBackground = true)
@Composable
private fun DetailScreenErrorPreview() = PreviewDetail(DetailUiState.Error(DetailErrorType.Network))

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DetailScreenContentDarkPreview() = PreviewDetail(DetailUiState.Content(previewDetail))

@Preview(showBackground = true, fontScale = 2f)
@Composable
private fun DetailScreenContentLargeFontPreview() = PreviewDetail(DetailUiState.Content(previewDetail))

@Preview(showBackground = true, fontScale = 2f)
@Composable
private fun DetailScreenNotFoundLargeFontPreview() =
    PreviewDetail(DetailUiState.Error(DetailErrorType.NotFound))
