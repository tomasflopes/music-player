package dev.tomasflopes.musicplayer.ui.nowplaying

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledIconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.taste.steer.SteerAction
import dev.tomasflopes.musicplayer.playback.PlaybackPosition
import dev.tomasflopes.musicplayer.playback.PlaybackState
import dev.tomasflopes.musicplayer.playback.queue.RepeatMode
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.playlists.AddTarget
import dev.tomasflopes.musicplayer.ui.playlists.AddToPlaylistSheet
import dev.tomasflopes.musicplayer.ui.sound.SoundSheet
import dev.tomasflopes.musicplayer.ui.theme.ArtSize
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import kotlinx.coroutines.flow.Flow

private val PlayButtonSize = 72.dp
private val PlayIconSize = 40.dp

/** The large cover, the song's tags (a tap shows its sound), the seek bar and the transport row. */
@Composable
internal fun NowPlayingHeader(
    state: PlaybackState,
    position: Flow<PlaybackPosition>,
    song: Song,
    actions: NowPlayingActions,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.l),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AlbumArt(song, ArtSize.hero)
        Row(Modifier.padding(top = Spacing.l), verticalAlignment = Alignment.CenterVertically) {
            SongText(song, Modifier.weight(1f))
            AddToPlaylistButton(song.id)
        }
        SeekBar(position, actions.onSeek, Modifier.padding(top = Spacing.s))
        TransportRow(state, actions)
        SteerChips(actions.onSteer)
        StartRadioButton { actions.onStartRadio(song.id) }
    }
}

/** Calmer, More like this and Harder (ADR 0147): they change the songs still to come, in every context. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SteerChips(onSteer: (SteerAction) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.xxs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xxs, Alignment.CenterHorizontally),
    ) {
        SteerChip("Calmer", "Play calmer songs next") { onSteer(SteerAction.CALMER) }
        SteerChip("More like this", "Play songs like this one next") { onSteer(SteerAction.MORE_LIKE_THIS) }
        SteerChip("Harder", "Play harder songs next") { onSteer(SteerAction.HARDER) }
    }
}

@Composable
private fun SteerChip(
    label: String,
    clickLabel: String,
    onClick: () -> Unit,
) {
    AssistChip(
        onClick = onClick,
        label = { Text(label) },
        modifier = Modifier.semantics { onClick(label = clickLabel, action = null) },
    )
}

/** "Start radio" (ADR 0072): a radio seeded with the song playing now. */
@Composable
private fun StartRadioButton(onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.padding(top = Spacing.xxs)) {
        Icon(Icons.Default.Radio, contentDescription = null)
        Text("Start radio", modifier = Modifier.padding(start = Spacing.xxs))
    }
}

/** "+" (design 7.12): opens the add sheet for the playing song, so even in Shuffle all it is one tap away. */
@Composable
private fun AddToPlaylistButton(songId: SongId) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) {
        Icon(Icons.Default.Add, contentDescription = "Add to playlist", tint = MaterialTheme.colorScheme.primary)
    }
    if (open) AddToPlaylistSheet(AddTarget.Songs(listOf(songId)), onDismiss = { open = false })
}

@Composable
private fun SongText(
    song: Song,
    modifier: Modifier = Modifier,
) {
    var showingSound by remember { mutableStateOf(false) }
    if (showingSound) SoundSheet(song.id, onDismiss = { showingSound = false })
    Column(
        modifier.fillMaxWidth().clickable(onClickLabel = "Show sound") { showingSound = true },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = song.title,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = song.artistName,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        song.albumTitle?.takeIf { it.isNotBlank() }?.let { album ->
            Text(
                text = album,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Shuffle, previous, play / pause, next, repeat. Shuffle and repeat light up in the accent colour while on. */
@Composable
private fun TransportRow(
    state: PlaybackState,
    actions: NowPlayingActions,
) {
    val active = MaterialTheme.colorScheme.primary
    val idle = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = Spacing.xxs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(actions.onToggleShuffle) {
            Icon(
                imageVector = Icons.Default.Shuffle,
                contentDescription = if (state.shuffle) "Shuffle on" else "Shuffle off",
                tint = if (state.shuffle) active else idle,
            )
        }
        IconButton(actions.onPrevious, enabled = state.hasPrevious) {
            Icon(Icons.Default.SkipPrevious, contentDescription = "Previous")
        }
        PlayPauseButton(state.isPlaying, actions.onPlayPause)
        IconButton(actions.onNext, enabled = state.hasNext || state.repeatMode != RepeatMode.OFF) {
            Icon(Icons.Default.SkipNext, contentDescription = "Next")
        }
        IconButton(actions.onCycleRepeat) { RepeatIcon(state.repeatMode, active, idle) }
    }
}

@Composable
private fun PlayPauseButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    val (icon, description) = if (isPlaying) Icons.Default.Pause to "Pause" else Icons.Default.PlayArrow to "Play"
    FilledIconButton(onClick, modifier = Modifier.size(PlayButtonSize)) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(PlayIconSize))
    }
}

@Composable
private fun RepeatIcon(
    mode: RepeatMode,
    active: Color,
    idle: Color,
) {
    when (mode) {
        RepeatMode.OFF -> Icon(Icons.Default.Repeat, contentDescription = "Repeat off", tint = idle)
        RepeatMode.ALL -> Icon(Icons.Default.Repeat, contentDescription = "Repeat all", tint = active)
        RepeatMode.ONE -> Icon(Icons.Default.RepeatOne, contentDescription = "Repeat one", tint = active)
    }
}
