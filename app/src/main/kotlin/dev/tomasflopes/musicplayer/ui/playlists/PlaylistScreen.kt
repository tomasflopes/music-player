package dev.tomasflopes.musicplayer.ui.playlists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.playlists.PlaylistId
import dev.tomasflopes.musicplayer.core.taste.suggest.SuggestionPlace
import dev.tomasflopes.musicplayer.ui.components.ActionRow
import dev.tomasflopes.musicplayer.ui.components.ActionSheet
import dev.tomasflopes.musicplayer.ui.components.BackTitleRow
import dev.tomasflopes.musicplayer.ui.components.CompactRow
import dev.tomasflopes.musicplayer.ui.components.EmptyState
import dev.tomasflopes.musicplayer.ui.components.SheetTitle
import dev.tomasflopes.musicplayer.ui.components.SongRow
import dev.tomasflopes.musicplayer.ui.components.SwipeToRemove
import dev.tomasflopes.musicplayer.ui.components.songCountLabel
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * One playlist: [playlistId] is the route argument; [onBack] pops it; [onAddSongs] opens the song picker;
 * [onDeleted] leaves the page once the playlist is deleted (ADR 0043).
 */
@Composable
fun PlaylistScreen(
    playlistId: PlaylistId,
    onBack: () -> Unit,
    onAddSongs: () -> Unit,
    onDeleted: () -> Unit,
    viewModel: PlaylistViewModel = hiltViewModel(),
    suggestionsViewModel: PlaylistSuggestionsViewModel = hiltViewModel(),
) {
    LaunchedEffect(playlistId) {
        viewModel.open(playlistId)
        suggestionsViewModel.open(playlistId, SuggestionPlace.PLAYLIST_PAGE)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        when (val shown = state) {
            PlaylistUiState.Loading -> BackTitleRow(onBack)
            PlaylistUiState.NotFound -> {
                BackTitleRow(onBack)
                EmptyState("This playlist does not exist.")
            }
            is PlaylistUiState.Ready -> {
                val hasSongs = shown.songs.isNotEmpty()
                CompactRow(shown.name, songCountLabel(shown.songs.size), onBack, viewModel::onShuffle, hasSongs) {
                    PlaylistMenu(shown, viewModel, onAddSongs, onDeleted)
                }
                if (hasSongs) {
                    SongList(shown.songs, viewModel, suggestionsViewModel, onAddSongs)
                } else {
                    NoSongs(onAddSongs)
                }
            }
        }
    }
}

private enum class Dialog { NONE, RENAME, DELETE }

@Composable
private fun PlaylistMenu(
    ready: PlaylistUiState.Ready,
    viewModel: PlaylistViewModel,
    onAddSongs: () -> Unit,
    onDeleted: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf(Dialog.NONE) }
    val scope = rememberCoroutineScope()
    IconButton(onClick = { open = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "More options") }
    if (open) {
        ActionSheet(onDismiss = { open = false }, header = { SheetTitle(ready.name) }) { choose ->
            PlaylistAction.entries.forEach { action ->
                val (icon, run) =
                    when (action) {
                        PlaylistAction.PLAY_IN_ORDER -> Icons.Default.PlayArrow to viewModel::onPlay
                        PlaylistAction.ADD_SONGS -> Icons.Default.Add to onAddSongs
                        PlaylistAction.RENAME -> Icons.Default.Edit to { dialog = Dialog.RENAME }
                        PlaylistAction.DELETE -> Icons.Default.Delete to { dialog = Dialog.DELETE }
                    }
                ActionRow(icon, action.label, action.enabled(ready.songs.isNotEmpty())) { choose(run) }
            }
        }
    }
    when (dialog) {
        Dialog.NONE -> Unit
        Dialog.RENAME ->
            PlaylistNameDialog(
                title = "Rename playlist",
                confirmLabel = "Rename",
                initial = ready.name,
                onConfirm = { scope.launch { if (viewModel.rename(it)) dialog = Dialog.NONE } },
                onDismiss = { dialog = Dialog.NONE },
            )
        Dialog.DELETE ->
            AlertDialog(
                onDismissRequest = { dialog = Dialog.NONE },
                title = { Text("Delete \"${ready.name}\"?") },
                text = { Text("Its songs stay in your library.") },
                confirmButton = {
                    TextButton(onClick = {
                        dialog = Dialog.NONE
                        viewModel.delete()
                        onDeleted()
                    }) { Text("Delete") }
                },
                dismissButton = { TextButton(onClick = { dialog = Dialog.NONE }) { Text("Cancel") } },
            )
    }
}

@Composable
private fun NoSongs(onAddSongs: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(Spacing.xl),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "No songs yet.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = onAddSongs, modifier = Modifier.padding(top = Spacing.s)) { Text("Add songs") }
    }
}

/** The list drags on a local copy and commits one move on drop; a new list from the database replaces the copy. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SongList(
    songs: List<Song>,
    viewModel: PlaylistViewModel,
    suggestionsViewModel: PlaylistSuggestionsViewModel,
    onAddSongs: () -> Unit,
) {
    val suggested by suggestionsViewModel.songs.collectAsStateWithLifecycle()
    var shown by remember(songs) { mutableStateOf(songs) }
    var dragged by remember { mutableStateOf<SongId?>(null) }
    val listState = rememberLazyListState()
    val reorder =
        rememberReorderableLazyListState(listState) { from, to ->
            val list = shown.toMutableList()
            val a = list.indexOfFirst { it.id.value == from.key }
            val b = list.indexOfFirst { it.id.value == to.key }
            if (a >= 0 && b >= 0) {
                list.add(b, list.removeAt(a))
                shown = list
            }
        }
    LazyColumn(Modifier.fillMaxSize(), state = listState) {
        items(shown.size, key = { shown[it].id.value }) { index ->
            val song = shown[index]
            ReorderableItem(reorder, key = song.id.value) {
                SwipeToRemove(onRemove = { viewModel.remove(song.id) }, resetKey = song.id) {
                    SongRow(
                        song,
                        onClick = { viewModel.onSongClick(songs.indexOfFirst { it.id == song.id }) },
                        trailing = {
                            Icon(
                                Icons.Filled.DragHandle,
                                contentDescription = "Drag to reorder",
                                modifier =
                                    Modifier
                                        .draggableHandle(
                                            onDragStarted = { dragged = song.id },
                                            onDragStopped = {
                                                val id = dragged
                                                val from = songs.indexOfFirst { it.id == id }
                                                val to = shown.indexOfFirst { it.id == id }
                                                if (from >= 0 && to >= 0 && from != to) viewModel.move(from, to)
                                                dragged = null
                                            },
                                        ).minimumInteractiveComponentSize(),
                            )
                        },
                    )
                }
            }
        }
        item(key = "add-songs") {
            TextButton(
                onClick = onAddSongs,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                modifier = Modifier.fillMaxWidth().heightIn(min = Spacing.xxl).padding(horizontal = Spacing.s),
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Text("Add songs", modifier = Modifier.padding(start = Spacing.xxs))
            }
        }
        suggestionsBlock(suggested, suggestionsViewModel::onAdd, suggestionsViewModel::onDismiss)
    }
}
