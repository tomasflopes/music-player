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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.ui.components.AppSheet
import dev.tomasflopes.musicplayer.ui.components.SongHeader
import dev.tomasflopes.musicplayer.ui.theme.Palette
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private val BarHeight = 6.dp

/** The least of a bar that is filled, so that the lowest song still shows its place. */
private const val LEAST_FILL = 0.02f

/** "Sound": the tempo of [song], and where its loudness, brightness and bass stand in the library. */
@Composable
fun SoundSheet(
    song: Song,
    onDismiss: () -> Unit,
    viewModel: SoundViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(song.id) { viewModel.show(song.id) }
    AppSheet(onDismiss) {
        SongHeader(song)
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            SheetSection("Sound")
            // The view model outlives the sheet, so it can still hold the song shown before this one.
            state.details.takeIf { state.songId == song.id }?.let { SoundRows(it) }
        }
    }
}

@Composable
private fun SheetSection(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.semantics { heading() },
    )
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
    Column(Modifier.fillMaxWidth().spokenAs(row.spoken)) {
        Text(
            "Tempo",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row {
            Text(row.value, Modifier.alignByBaseline(), style = MaterialTheme.typography.displayMedium)
            row.unit?.let {
                Text(
                    it,
                    Modifier.alignByBaseline().padding(start = Spacing.xxs),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
        }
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
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(row.place.coerceAtLeast(LEAST_FILL))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(Palette.bone),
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
