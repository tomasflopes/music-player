package dev.tomasflopes.musicplayer.ui.playlists

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.core.model.playlists.PlaylistId
import dev.tomasflopes.musicplayer.core.taste.suggest.SuggestionPlace
import dev.tomasflopes.musicplayer.ui.components.BackTitleRow
import dev.tomasflopes.musicplayer.ui.components.EmptyState
import dev.tomasflopes.musicplayer.ui.components.PickBox
import dev.tomasflopes.musicplayer.ui.components.SearchField
import dev.tomasflopes.musicplayer.ui.components.SongRow
import dev.tomasflopes.musicplayer.ui.components.pickedBackground
import dev.tomasflopes.musicplayer.ui.home.sections.songCountLabel
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * "Add songs" to [playlistId]: search the library, tick songs, add them all at once. Once the playlist holds 2 songs,
 * "Suggested for this playlist" tops the list while the search box is empty (design 7.13, ADR 0051).
 */
@Composable
fun SongPickerScreen(
    playlistId: PlaylistId,
    onBack: () -> Unit,
    viewModel: SongPickerViewModel = hiltViewModel(),
    suggestionsViewModel: PlaylistSuggestionsViewModel = hiltViewModel(),
) {
    LaunchedEffect(playlistId) {
        viewModel.open(playlistId)
        suggestionsViewModel.open(playlistId, SuggestionPlace.NEW_PLAYLIST_PICKER)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val suggested by suggestionsViewModel.songs.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    Column(Modifier.fillMaxSize()) {
        BackTitleRow(onBack, title = if (state.playlistName.isEmpty()) "Add songs" else "Add to ${state.playlistName}")
        SearchField(state.query, viewModel::onQueryChange, placeholder = "Search your songs")
        if (state.songs.isEmpty()) {
            EmptyState("No songs match.", Modifier.weight(1f))
        } else {
            LazyColumn(Modifier.weight(1f)) {
                if (state.query.isBlank()) {
                    suggestionsBlock(suggested, suggestionsViewModel::onAdd, suggestionsViewModel::onDismiss)
                }
                items(state.songs, key = { it.id.value }) { song ->
                    val inside = song.id in state.alreadyIn
                    val picked = song.id in state.selected
                    SongRow(
                        showsPlaying = false,
                        song = song,
                        onClick = { if (!inside) viewModel.onToggle(song.id) },
                        modifier = Modifier.pickedBackground(picked),
                        trailing = {
                            if (inside) {
                                Text("Added", style = MaterialTheme.typography.labelLarge)
                            } else {
                                PickBox(picked, onCheckedChange = { viewModel.onToggle(song.id) })
                            }
                        },
                    )
                }
            }
        }
        if (state.selected.isNotEmpty()) {
            Button(
                onClick = {
                    scope.launch {
                        viewModel.addSelected()?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(Spacing.s).heightIn(min = Spacing.xxl),
            ) {
                Text("Add ${songCountLabel(state.selected.size)}")
            }
        }
    }
}
