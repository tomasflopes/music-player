package dev.tomasflopes.musicplayer.ui.library.album

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.core.model.Album
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.ui.art.rememberCoverTint
import dev.tomasflopes.musicplayer.ui.components.ActionRow
import dev.tomasflopes.musicplayer.ui.components.ActionSheet
import dev.tomasflopes.musicplayer.ui.components.BackTitleRow
import dev.tomasflopes.musicplayer.ui.components.CoverFill
import dev.tomasflopes.musicplayer.ui.components.DetailPage
import dev.tomasflopes.musicplayer.ui.components.EmptyState
import dev.tomasflopes.musicplayer.ui.components.PlayingBars
import dev.tomasflopes.musicplayer.ui.components.PlayingMark
import dev.tomasflopes.musicplayer.ui.components.RoundButton
import dev.tomasflopes.musicplayer.ui.components.SectionHeader
import dev.tomasflopes.musicplayer.ui.components.SheetTitle
import dev.tomasflopes.musicplayer.ui.components.SongMenuButton
import dev.tomasflopes.musicplayer.ui.components.SongRow
import dev.tomasflopes.musicplayer.ui.components.songCountLabel
import dev.tomasflopes.musicplayer.ui.nowplaying.formatPlaybackTime
import dev.tomasflopes.musicplayer.ui.playlists.AddTarget
import dev.tomasflopes.musicplayer.ui.playlists.AddToPlaylistSheet
import dev.tomasflopes.musicplayer.ui.playlists.SaveAsPlaylistButton
import dev.tomasflopes.musicplayer.ui.selection.SelectionBar
import dev.tomasflopes.musicplayer.ui.selection.SelectionState
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import dev.tomasflopes.musicplayer.ui.theme.tabular

private val NameMax = 32.dp
private val NameMin = 22.dp
private val NumberWidth = 24.dp

/** One album: [albumId] is the route argument; [onBack] pops it. */
@Composable
fun AlbumScreen(
    albumId: AlbumId,
    onBack: () -> Unit,
    viewModel: AlbumViewModel = hiltViewModel(),
) {
    LaunchedEffect(albumId) { viewModel.open(albumId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    when (val shown = state) {
        AlbumUiState.Loading -> Unit
        AlbumUiState.NotFound ->
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                BackTitleRow(onBack)
                EmptyState("This album does not exist.")
            }
        is AlbumUiState.Ready -> ReadyContent(shown, viewModel, onBack)
    }
}

@Composable
private fun ReadyContent(
    ready: AlbumUiState.Ready,
    viewModel: AlbumViewModel,
    onBack: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val selection = remember { SelectionState<SongId>() }
    val play: @Composable () -> Unit = {
        RoundButton(
            Icons.Default.PlayArrow,
            "Play",
            viewModel::onPlay,
            primary = true,
            enabled = ready.songs.isNotEmpty(),
        )
    }
    // Without any cover, the first song's initials tile.
    val picture = ready.cover ?: ready.songs.firstOrNull()
    DetailPage(
        name = ready.album.title,
        nameMax = NameMax,
        nameMin = NameMin,
        tint = rememberCoverTint(picture),
        picture = { CoverFill(picture, it) },
        onBack = onBack,
        onMore = { menuOpen = true },
        mainButton = play,
        buttons = {
            RoundButton(Icons.Default.Shuffle, "Shuffle", viewModel::onShuffle, enabled = ready.songs.isNotEmpty())
            play()
        },
        selecting = selection.active,
        selectionBar = { SelectionBar(selection, ready.songs) },
        subtitle = { Subtitle(ready) },
    ) {
        items(ready.entries, key = { it.key }, contentType = { it::class }) { entry ->
            when (entry) {
                is AlbumEntry.DiscHeader -> SectionHeader("Disc ${entry.disc}")
                is AlbumEntry.Track ->
                    TrackRow(entry.song, ready.album, viewModel, selection) { viewModel.onTrackClick(entry.index) }
            }
        }
    }
    AlbumMenu(ready, menuOpen, onDismiss = { menuOpen = false })
}

/** Two texts, so that at large text the counts move to their own line instead of being cut. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Subtitle(ready: AlbumUiState.Ready) {
    FlowRow {
        Text(
            text = ready.album.albumArtist,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = " · ${songCountLabel(ready.songs.size)}, ${albumDurationText(ready.songs)}",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** The sheet, with what its entries open kept outside it so that it survives the sheet closing. */
@Composable
private fun AlbumMenu(
    ready: AlbumUiState.Ready,
    open: Boolean,
    onDismiss: () -> Unit,
) {
    var adding by remember { mutableStateOf(false) }
    if (adding) AddToPlaylistSheet(AddTarget.Album(ready.album.id), onDismiss = { adding = false })
    SaveAsPlaylistButton(
        ready.album.title,
        button = { save ->
            if (open) {
                val hasSongs = ready.songs.isNotEmpty()
                ActionSheet(onDismiss, header = { SheetTitle(ready.album.title) }) { choose ->
                    ActionRow(Icons.AutoMirrored.Filled.PlaylistAdd, "Add album to playlist", hasSongs) {
                        choose { adding = true }
                    }
                    ActionRow(Icons.Default.LibraryAdd, "Save as playlist", hasSongs) { choose(save) }
                }
            }
        },
    ) {
        saveList(it, ready.songs.map { song -> song.id }, PlaySource.ALBUM)
    }
}

@Composable
private fun TrackRow(
    song: Song,
    album: Album,
    viewModel: AlbumViewModel,
    selection: SelectionState<SongId>,
    onClick: () -> Unit,
) {
    SongRow(
        song = song,
        onClick = { selection.onTap(song.id, onClick) },
        onLongClick = { selection.onLongPress(song.id) },
        selected = selection.isSelected(song.id),
        trailing = {
            Text(
                text = formatPlaybackTime(song.durationMs),
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SongMenuButton(
                song = song,
                onPlayNext = { viewModel.onPlayNext(song) },
                onAddToQueue = { viewModel.onAddToQueue(song) },
            )
        },
        leading = { TrackNumber(song.trackNumber, it) },
        subtitle = trackArtist(song, album),
        verticalPadding = Spacing.xxxs,
    )
}

/** The tagged track number, blank when the file has none; the bars take its place for the loaded song. */
@Composable
private fun TrackNumber(
    number: Int?,
    mark: PlayingMark?,
) {
    Box(Modifier.widthIn(min = NumberWidth), contentAlignment = Alignment.Center) {
        if (mark != null) {
            PlayingBars(mark)
        } else {
            Text(
                text = number?.toString().orEmpty(),
                style = MaterialTheme.typography.bodyMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
