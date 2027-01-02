package dev.tomasflopes.musicplayer.ui.library.album

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import dev.tomasflopes.musicplayer.ui.components.CoverFill
import dev.tomasflopes.musicplayer.ui.components.DetailPage
import dev.tomasflopes.musicplayer.ui.components.NotFoundPage
import dev.tomasflopes.musicplayer.ui.components.PlayingBars
import dev.tomasflopes.musicplayer.ui.components.PlayingMark
import dev.tomasflopes.musicplayer.ui.components.RoundButton
import dev.tomasflopes.musicplayer.ui.components.SectionHeader
import dev.tomasflopes.musicplayer.ui.components.SelectableSongRow
import dev.tomasflopes.musicplayer.ui.components.SheetTitle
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
internal val NumberWidth = 24.sp
private val NoticeIcon = 16.dp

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
            NotFoundPage("This album does not exist.", onBack, Modifier.statusBarsPadding())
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
    val picture = ready.cover ?: ready.songs.firstOrNull()
    val missing = rememberMissingSection(ready, viewModel)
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
        underTitle = { ready.order?.let { OrderNotice(it) } },
    ) {
        items(ready.entries, key = { it.key }, contentType = { it::class }) { entry ->
            when (entry) {
                is AlbumEntry.DiscHeader -> SectionHeader("Disc ${entry.disc}")
                is AlbumEntry.Track ->
                    TrackRow(entry.song, ready.album, viewModel, selection) { viewModel.onTrackClick(entry.index) }
            }
        }
        missingSongs(missing)
    }
    AlbumMenu(ready, menuOpen, onDismiss = { menuOpen = false })
}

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

@Composable
private fun OrderNotice(notice: AlbumOrderNotice) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val text: String
    val icon: ImageVector?
    var tint = quiet
    when (notice) {
        AlbumOrderNotice.InOrder -> {
            text = "In album order"
            icon = Icons.Default.Check
            tint = MaterialTheme.colorScheme.primary
        }
        is AlbumOrderNotice.Partial -> {
            text = "${notice.numbered} of ${notice.total} songs in album order"
            icon = Icons.Default.Check
        }
        AlbumOrderNotice.NotFound -> {
            text = "Album order not found, sorted by file name"
            icon = Icons.Outlined.Info
        }
        AlbumOrderNotice.NotChecked -> {
            text = "Album order not checked yet"
            icon = Icons.Default.Schedule
        }
        AlbumOrderNotice.ByFileName -> {
            text = "Sorted by file name"
            icon = null
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        if (icon != null) Icon(icon, contentDescription = null, Modifier.size(NoticeIcon), tint)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun AlbumMenu(
    ready: AlbumUiState.Ready,
    open: Boolean,
    onDismiss: () -> Unit,
) {
    var adding by remember { mutableStateOf(false) }
    var changingCover by remember { mutableStateOf(false) }
    if (changingCover) {
        ChangeCoverSheet(ready.album, ready.cover ?: ready.songs.firstOrNull(), onDismiss = { changingCover = false })
    }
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
                    if (ready.canChangeCover) {
                        ActionRow(Icons.Default.Image, "Change cover", true) { choose { changingCover = true } }
                    }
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
    SelectableSongRow(
        song,
        selection,
        viewModel::onPlayNext,
        viewModel::onAddToQueue,
        leading = { TrackNumber(song.trackNumber, it) },
        subtitle = trackArtist(song, album),
        verticalPadding = Spacing.xxxs,
        beforeMenu = {
            Text(
                text = formatPlaybackTime(song.durationMs),
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        onPlay = onClick,
    )
}

@Composable
private fun TrackNumber(
    number: Int?,
    mark: PlayingMark?,
) {
    val width = with(LocalDensity.current) { NumberWidth.toDp() }
    Box(Modifier.widthIn(min = width), contentAlignment = Alignment.Center) {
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
