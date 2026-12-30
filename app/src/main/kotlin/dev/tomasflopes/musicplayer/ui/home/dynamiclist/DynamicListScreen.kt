package dev.tomasflopes.musicplayer.ui.home.dynamiclist

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.ui.components.ActionRow
import dev.tomasflopes.musicplayer.ui.components.ActionSheet
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.components.BackTitleRow
import dev.tomasflopes.musicplayer.ui.components.CompactRow
import dev.tomasflopes.musicplayer.ui.components.EmptyState
import dev.tomasflopes.musicplayer.ui.components.MarkedCover
import dev.tomasflopes.musicplayer.ui.components.PlayingBars
import dev.tomasflopes.musicplayer.ui.components.PlayingMark
import dev.tomasflopes.musicplayer.ui.components.SheetTitle
import dev.tomasflopes.musicplayer.ui.components.SongMenuButton
import dev.tomasflopes.musicplayer.ui.components.SongRow
import dev.tomasflopes.musicplayer.ui.playlists.SaveAsPlaylistButton
import dev.tomasflopes.musicplayer.ui.selection.SelectionBar
import dev.tomasflopes.musicplayer.ui.selection.SelectionState
import dev.tomasflopes.musicplayer.ui.theme.ArtSize
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import dev.tomasflopes.musicplayer.ui.theme.tabular

private val PlaceWidth = 24.dp
private val PlaceMaxSize = 13.sp
private val PlaceMinSize = 6.sp

/** One dynamic list: [listId] is the route argument; [onBack] pops it. */
@Composable
fun DynamicListScreen(
    listId: String,
    onBack: () -> Unit,
    viewModel: DynamicListViewModel = hiltViewModel(),
) {
    // Tied to the composition, not the view model: a saved back stack keeps the view model long after leaving.
    DisposableEffect(listId) {
        val hold = viewModel.hold(listId)
        onDispose { hold.close() }
    }
    LaunchedEffect(listId) { viewModel.open(listId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        when (val shown = state) {
            DynamicListUiState.Loading -> BackTitleRow(onBack)
            DynamicListUiState.NotFound -> {
                BackTitleRow(onBack)
                EmptyState("This list does not exist.")
            }
            is DynamicListUiState.Ready -> {
                val hasSongs = shown.songs.isNotEmpty()
                CompactRow(shown.title, shown.subtitle, onBack, viewModel::onShuffle, hasSongs) {
                    // The name dialog's state lives in SaveAsPlaylistButton, so it outlives the menu.
                    SaveAsPlaylistButton(shown.title, button = { onSave ->
                        ListMenuButton(shown.title, onSave, hasSongs)
                    }) {
                        saveList(it, shown.songs.map { song -> song.id }, shown.playSource)
                    }
                }
                ReadyContent(shown, viewModel)
            }
        }
    }
}

/** "More options", a sheet like the song menu's. Its one action needs songs, so the button does too. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListMenuButton(
    title: String,
    onSave: () -> Unit,
    enabled: Boolean,
) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }, enabled = enabled) {
        Icon(Icons.Default.MoreVert, contentDescription = "More options")
    }
    if (open) {
        ActionSheet({ open = false }, header = { SheetTitle(title) }) { choose ->
            ActionRow(Icons.Filled.LibraryAdd, "Save as playlist") { choose(onSave) }
        }
    }
}

@Composable
private fun ReadyContent(
    ready: DynamicListUiState.Ready,
    viewModel: DynamicListViewModel,
) {
    val selection = remember { SelectionState<SongId>() }
    SelectionBar(
        selection,
        ready.songs,
        onPlayNext = viewModel::onPlayNextSelected,
        onAddToQueue = viewModel::onAddToQueueSelected,
    )
    if (ready.songs.isEmpty()) {
        EmptyState(emptyText(ready.windowDays))
    } else {
        LazyColumn(Modifier.fillMaxSize()) {
            itemsIndexed(ready.songs, key = { _, song -> song.id.value }) { index, song ->
                SongRow(
                    song = song,
                    leading = { mark ->
                        if (ready.showsPlaces) Place(index + 1, mark)
                        MarkedCover(mark.takeUnless { ready.showsPlaces }, ArtSize.row) { AlbumArt(song, ArtSize.row) }
                    },
                    onClick = { selection.onTap(song.id) { viewModel.onSongClick(index) } },
                    onLongClick = { selection.onLongPress(song.id) },
                    selected = selection.isSelected(song.id),
                    trailing = {
                        SongMenuButton(
                            song = song,
                            onPlayNext = { viewModel.onPlayNext(song) },
                            onAddToQueue = { viewModel.onAddToQueue(song) },
                        )
                    },
                )
            }
        }
    }
}

/** A song's place in a ranked list; the digits shrink rather than outgrow their width at large text. */
@Composable
private fun Place(
    place: Int,
    mark: PlayingMark?,
) {
    if (mark != null) {
        Box(Modifier.padding(end = Spacing.xxs).width(PlaceWidth), contentAlignment = Alignment.Center) {
            PlayingBars(mark)
        }
        return
    }
    Text(
        text = place.toString(),
        style =
            MaterialTheme.typography.labelMedium
                .tabular()
                .copy(fontWeight = FontWeight.ExtraBold),
        color =
            if (place == 1) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        maxLines = 1,
        textAlign = TextAlign.Center,
        autoSize = TextAutoSize.StepBased(minFontSize = PlaceMinSize, maxFontSize = PlaceMaxSize),
        modifier = Modifier.padding(end = Spacing.xxs).width(PlaceWidth),
    )
}

private fun emptyText(windowDays: Int?): String =
    if (windowDays == null) "This list is empty." else "No songs added in the ${daysLabel(windowDays).lowercase()}."
