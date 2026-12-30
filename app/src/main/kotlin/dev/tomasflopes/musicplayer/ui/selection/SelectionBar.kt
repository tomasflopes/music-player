package dev.tomasflopes.musicplayer.ui.selection

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.mixes.MixLimits
import dev.tomasflopes.musicplayer.ui.mixes.LocalNewMix
import dev.tomasflopes.musicplayer.ui.playlists.AddTarget
import dev.tomasflopes.musicplayer.ui.playlists.AddToPlaylistSheet
import dev.tomasflopes.musicplayer.ui.theme.Spacing

/**
 * Shown above a list while [selection] is active: how many are ticked, Close, and Add to playlist for the ticked
 * songs of [songs] (in list order). Back ends the selection first. Draws nothing when there is no selection.
 * "New mix" opens the mix editor with 1 to [MixLimits.MAX_SEEDS] ticked songs ([LocalNewMix]).
 * A screen that passes [onPlayNext] and [onAddToQueue] also gets those two buttons for the ticked songs (in list
 * order); the selection ends after either (ADR 0082). The other screens are unchanged.
 */
@Composable
fun SelectionBar(
    selection: SelectionState<SongId>,
    songs: List<Song>,
    modifier: Modifier = Modifier,
    onPlayNext: ((List<SongId>) -> Unit)? = null,
    onAddToQueue: ((List<SongId>) -> Unit)? = null,
) {
    if (!selection.active) return
    BackHandler { selection.clear() }
    var adding by remember { mutableStateOf(false) }
    Column(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = Spacing.xxs),
    ) {
        SelectionHeader(selection, songs, onPlayNext, onAddToQueue)
        SelectionActions(selection, songs) { adding = true }
    }
    if (adding) {
        AddToPlaylistSheet(
            target = AddTarget.Songs(selection.idsIn(songs)),
            onDismiss = { adding = false },
            onAdded = selection::clear,
        )
    }
}

/** How many are ticked, Close, and the queue buttons of the screens that have them. */
@Composable
private fun SelectionHeader(
    selection: SelectionState<SongId>,
    songs: List<Song>,
    onPlayNext: ((List<SongId>) -> Unit)?,
    onAddToQueue: ((List<SongId>) -> Unit)?,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = selection::clear) { Icon(Icons.Default.Close, contentDescription = "Clear selection") }
        Text(
            "${selection.count} selected",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        onPlayNext?.let { act ->
            IconButton(onClick = { selection.finish(songs, act) }) {
                Icon(Icons.Default.SkipNext, contentDescription = "Play next")
            }
        }
        onAddToQueue?.let { act ->
            IconButton(onClick = { selection.finish(songs, act) }) {
                Icon(Icons.Default.Add, contentDescription = "Add to queue")
            }
        }
    }
}

/** What to do with the ticked songs, on their own row so both labels fit; why "New mix" is off, when it is. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectionActions(
    selection: SelectionState<SongId>,
    songs: List<Song>,
    onAddToPlaylist: () -> Unit,
) {
    val openNewMix = LocalNewMix.current
    val ticked = selection.idsIn(songs).distinct()
    val tooMany = ticked.size > MixLimits.MAX_SEEDS
    val reason = "A mix takes up to ${MixLimits.MAX_SEEDS} songs"
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(
            onClick = {
                selection.clear()
                openNewMix(ticked)
            },
            enabled = ticked.isNotEmpty() && !tooMany,
            modifier = Modifier.semantics { if (tooMany) stateDescription = reason },
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null)
            Text("New mix", modifier = Modifier.padding(start = Spacing.xxs))
        }
        TextButton(onClick = onAddToPlaylist) {
            Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null)
            Text("Add to playlist", modifier = Modifier.padding(start = Spacing.xxs))
        }
    }
    if (tooMany) {
        Text(
            reason,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth().padding(end = Spacing.s, bottom = Spacing.xxs),
        )
    }
}

/** Hands the ticked songs of [songs] to [action], then ends the selection. */
private fun SelectionState<SongId>.finish(
    songs: List<Song>,
    action: (List<SongId>) -> Unit,
) {
    action(idsIn(songs))
    clear()
}
