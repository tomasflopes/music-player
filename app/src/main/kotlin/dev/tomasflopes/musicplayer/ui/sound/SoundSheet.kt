package dev.tomasflopes.musicplayer.ui.sound

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private val BarHeight = 6.dp

/** The least of a bar that is filled, so that the lowest song still shows its place. */
private const val LEAST_FILL = 0.02f

/** "Sound": the tempo of [songId], and where its loudness, brightness and bass stand in the library. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundSheet(
    songId: SongId,
    onDismiss: () -> Unit,
    viewModel: SoundViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(songId) { viewModel.show(songId) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true)) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.l)
                    .padding(bottom = Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Text(
                text = "Sound",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            // The view model outlives the sheet, so it can still hold the song shown before this one.
            state.details.takeIf { state.songId == songId }?.let { SoundRows(it) }
        }
    }
}

@Composable
private fun SoundRows(details: SoundDetails) {
    when (details) {
        SoundDetails.NotAnalysed -> Text("Not analysed yet", style = MaterialTheme.typography.bodyLarge)
        is SoundDetails.Analysed -> {
            TempoLine(details.tempo)
            details.scales.forEach { ScaleLine(it) }
        }
    }
}

@Composable
private fun TempoLine(row: TempoRow) {
    Row(
        modifier = Modifier.fillMaxWidth().spokenAs(row.spoken),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("Tempo", style = MaterialTheme.typography.titleMedium)
        Text(row.value, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun ScaleLine(row: ScaleRow) {
    Column(
        modifier = Modifier.fillMaxWidth().spokenAs(row.spoken),
        verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
    ) {
        Text(row.label, style = MaterialTheme.typography.titleMedium)
        Box(
            Modifier
                .fillMaxWidth()
                .height(BarHeight)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.outlineVariant),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(row.place.coerceAtLeast(LEAST_FILL))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            ScaleEnd(row.low)
            ScaleEnd(row.high)
        }
    }
}

@Composable
private fun ScaleEnd(word: String) {
    Text(word, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** One focus stop that reads [sentence] instead of the parts of the row. */
private fun Modifier.spokenAs(sentence: String): Modifier = clearAndSetSemantics { contentDescription = sentence }
