package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.radio.RadioViewModel
import dev.tomasflopes.musicplayer.ui.playlists.AddTarget
import dev.tomasflopes.musicplayer.ui.playlists.AddToPlaylistSheet
import dev.tomasflopes.musicplayer.ui.sound.SoundSheet
import dev.tomasflopes.musicplayer.ui.theme.Spacing

internal val ActionHeight = 56.dp
private val CoverSize = 64.dp
private const val DISABLED_ALPHA = 0.38f

/**
 * The "more" button of a song row. It opens a bottom sheet with Play next, Add to queue, Add to playlist, Start
 * radio and Sound as large rows, easy to hit with a thumb. The caller binds the queue actions; adding to a playlist and
 * starting a radio (ADR 0072) and the sound of the song are the same everywhere, so the
 * button does these for [song] itself.
 */
@Composable
fun SongMenuButton(
    song: Song,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }, modifier = modifier) {
        Icon(Icons.Default.MoreVert, contentDescription = "Song actions")
    }
    SongMenu(song, open, onDismiss = { open = false }, onPlayNext = onPlayNext, onAddToQueue = onAddToQueue)
}

/** The sheet behind [SongMenuButton], for a row that opens it another way. Stays composed while [open] is false. */
@Composable
fun SongMenu(
    song: Song,
    open: Boolean,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
) {
    var addingToPlaylist by remember { mutableStateOf(false) }
    var showingSound by remember { mutableStateOf(false) }
    if (open) {
        val radio: RadioViewModel = hiltViewModel()
        SongActionsSheet(
            song = song,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = { addingToPlaylist = true },
            onStartRadio = { radio.start(song.id) },
            onShowSound = { showingSound = true },
            onDismiss = onDismiss,
        )
    }
    if (addingToPlaylist) {
        AddToPlaylistSheet(AddTarget.Songs(listOf(song.id)), onDismiss = { addingToPlaylist = false })
    }
    if (showingSound) {
        SoundSheet(song.id, onDismiss = { showingSound = false })
    }
}

@Composable
private fun SongActionsSheet(
    song: Song,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onStartRadio: () -> Unit,
    onShowSound: () -> Unit,
    onDismiss: () -> Unit,
) {
    ActionSheet(onDismiss, header = { SongHeader(song) }) { choose ->
        ActionRow(Icons.Default.SkipNext, "Play next") { choose(onPlayNext) }
        ActionRow(Icons.Default.Add, "Add to queue") { choose(onAddToQueue) }
        ActionRow(Icons.AutoMirrored.Filled.PlaylistAdd, "Add to playlist") { choose(onAddToPlaylist) }
        ActionRow(Icons.Default.Radio, "Start radio") { choose(onStartRadio) }
        ActionRow(Icons.Default.GraphicEq, "Sound") { choose(onShowSound) }
    }
}

@Composable
private fun SongHeader(song: Song) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.m, vertical = Spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AlbumArt(song, CoverSize)
        Column(Modifier.weight(1f).padding(start = Spacing.s)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artistName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun ActionRow(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = ActionHeight)
                .clickable(enabled = enabled, onClick = onClick)
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .padding(horizontal = Spacing.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(text = label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = Spacing.s))
    }
}
