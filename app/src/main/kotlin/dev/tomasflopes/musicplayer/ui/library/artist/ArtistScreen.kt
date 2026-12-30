package dev.tomasflopes.musicplayer.ui.library.artist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.radio.RadioViewModel
import dev.tomasflopes.musicplayer.ui.components.ActionRow
import dev.tomasflopes.musicplayer.ui.components.ActionSheet
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.components.BackTitleRow
import dev.tomasflopes.musicplayer.ui.components.DetailPage
import dev.tomasflopes.musicplayer.ui.components.EmptyState
import dev.tomasflopes.musicplayer.ui.components.RoundButton
import dev.tomasflopes.musicplayer.ui.components.SectionHeader
import dev.tomasflopes.musicplayer.ui.components.SheetTitle
import dev.tomasflopes.musicplayer.ui.components.SongMenuButton
import dev.tomasflopes.musicplayer.ui.components.SongRow
import dev.tomasflopes.musicplayer.ui.library.albums.AlbumListItem
import dev.tomasflopes.musicplayer.ui.library.artist.photo.ChangePhotoSheet
import dev.tomasflopes.musicplayer.ui.playlists.AddTarget
import dev.tomasflopes.musicplayer.ui.playlists.AddToPlaylistSheet
import dev.tomasflopes.musicplayer.ui.playlists.SaveAsPlaylistButton
import dev.tomasflopes.musicplayer.ui.selection.SelectionBar
import dev.tomasflopes.musicplayer.ui.selection.SelectionState
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private val NameMax = 44.dp
private val NameMin = 26.dp
private val CoverWidth = 120.dp

/** One artist: [artistId] is the route argument; [onBack] pops it and [onOpenAlbum] opens one of the albums. */
@Composable
fun ArtistScreen(
    artistId: ArtistId,
    onBack: () -> Unit,
    onOpenAlbum: (AlbumId) -> Unit,
    viewModel: ArtistViewModel = hiltViewModel(),
    radio: RadioViewModel = hiltViewModel(),
) {
    LaunchedEffect(artistId) { viewModel.open(artistId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    when (val shown = state) {
        ArtistUiState.Loading -> Unit
        ArtistUiState.NotFound ->
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                BackTitleRow(onBack)
                EmptyState("This artist does not exist.")
            }
        is ArtistUiState.Ready -> ReadyContent(shown, viewModel, radio, onBack, onOpenAlbum)
    }
}

@Composable
private fun ReadyContent(
    ready: ArtistUiState.Ready,
    viewModel: ArtistViewModel,
    radio: RadioViewModel,
    onBack: () -> Unit,
    onOpenAlbum: (AlbumId) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val selection = remember { SelectionState<SongId>() }
    val (tint, picture) = rememberArtistHeader(ready.artist, ready.songs)
    val shuffle: @Composable () -> Unit = {
        RoundButton(
            Icons.Default.Shuffle,
            "Shuffle",
            viewModel::onShuffle,
            primary = true,
            enabled = ready.songs.isNotEmpty(),
        )
    }
    DetailPage(
        name = ready.artist.name,
        nameMax = NameMax,
        nameMin = NameMin,
        tint = tint,
        picture = picture,
        onBack = onBack,
        onMore = { menuOpen = true },
        mainButton = shuffle,
        buttons = shuffle,
        selecting = selection.active,
        selectionBar = { SelectionBar(selection, ready.songs + ready.featuredOn) },
    ) {
        items(ready.entries, key = { it.key }, contentType = { it::class }) { entry ->
            when (entry) {
                is ArtistEntry.Header -> SectionHeader(entry.section.title, verticalPadding = Spacing.xxxs)
                is ArtistEntry.Albums -> AlbumCovers(entry.items, onOpenAlbum)
                is ArtistEntry.Track ->
                    SongEntryRow(entry.song, viewModel, selection) { viewModel.onSongClick(entry.index) }
                is ArtistEntry.Featured ->
                    SongEntryRow(entry.song, viewModel, selection) { viewModel.onFeaturedClick(entry.index) }
            }
        }
    }
    // Outside the menu's condition: its dialogs must survive the sheet closing.
    ArtistMenu(ready, viewModel, radio, menuOpen, onDismiss = { menuOpen = false })
}

@Composable
private fun ArtistMenu(
    ready: ArtistUiState.Ready,
    viewModel: ArtistViewModel,
    radio: RadioViewModel,
    open: Boolean,
    onDismiss: () -> Unit,
) {
    var changingPhoto by rememberSaveable { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    if (changingPhoto) ChangePhotoSheet(ready.artist, onDismiss = { changingPhoto = false })
    if (adding) AddToPlaylistSheet(AddTarget.Artist(ready.artist.id), onDismiss = { adding = false })
    SaveAsPlaylistButton(
        ready.artist.name,
        button = { save ->
            if (open) {
                ActionSheet(onDismiss, header = { SheetTitle(ready.artist.name) }) { choose ->
                    ArtistAction.entries.forEach { action ->
                        val (icon, run) =
                            when (action) {
                                ArtistAction.PLAY_IN_ORDER -> Icons.Default.PlayArrow to viewModel::onPlay
                                ArtistAction.START_RADIO ->
                                    Icons.Default.Radio to { radio.startArtist(ready.artist.id) }
                                ArtistAction.ADD_TO_PLAYLIST ->
                                    Icons.AutoMirrored.Filled.PlaylistAdd to { adding = true }
                                ArtistAction.SAVE_AS_PLAYLIST -> Icons.Default.LibraryAdd to save
                                ArtistAction.CHANGE_PHOTO -> Icons.Default.Image to { changingPhoto = true }
                            }
                        ActionRow(icon, action.label, action.enabled(ready.songs.isNotEmpty())) { choose(run) }
                    }
                }
            }
        },
    ) {
        saveList(it, ready.songs.map { song -> song.id }, PlaySource.ARTIST)
    }
}

@Composable
private fun AlbumCovers(
    albums: List<AlbumListItem>,
    onOpenAlbum: (AlbumId) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = Spacing.s),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        items(albums, key = { it.album.id.value }) { item ->
            Column(Modifier.width(CoverWidth).clickable { onOpenAlbum(item.album.id) }) {
                AlbumArt(item.cover, CoverWidth, onTint = true, shape = MaterialTheme.shapes.medium)
                Text(
                    text = item.album.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = Spacing.xxxs),
                )
            }
        }
    }
}

@Composable
private fun SongEntryRow(
    song: Song,
    viewModel: ArtistViewModel,
    selection: SelectionState<SongId>,
    onClick: () -> Unit,
) {
    SongRow(
        song = song,
        onClick = { selection.onTap(song.id, onClick) },
        onLongClick = { selection.onLongPress(song.id) },
        selected = selection.isSelected(song.id),
        trailing = {
            SongMenuButton(
                songId = song.id,
                onPlayNext = { viewModel.onPlayNext(song) },
                onAddToQueue = { viewModel.onAddToQueue(song) },
            )
        },
    )
}
