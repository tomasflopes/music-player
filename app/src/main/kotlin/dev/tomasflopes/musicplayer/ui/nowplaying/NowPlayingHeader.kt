package dev.tomasflopes.musicplayer.ui.nowplaying

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.playback.PlaybackPosition
import dev.tomasflopes.musicplayer.playback.PlaybackState
import dev.tomasflopes.musicplayer.playback.queue.RepeatMode
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.components.subtitle
import dev.tomasflopes.musicplayer.ui.playlists.AddTarget
import dev.tomasflopes.musicplayer.ui.playlists.AddToPlaylistSheet
import dev.tomasflopes.musicplayer.ui.sound.SoundSheet
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import kotlinx.coroutines.flow.Flow

private val CoverShape = RoundedCornerShape(20.dp)
private val CoverShadow = 24.dp
private const val PAUSED_SCALE = 0.92f
private val PlayButtonSize = 76.dp
private val PlayIconSize = 40.dp
private val SkipIconSize = 32.dp
private val AddButtonSize = 48.dp
private const val QUIET_CONTAINER_ALPHA = 0.12f
private const val TITLE_LINES = 2

/** The large cover, the song's tags (a tap shows its sound), the seek bar, the transport and what else to do. */
@Composable
internal fun NowPlayingHeader(
    state: PlaybackState,
    position: Flow<PlaybackPosition>,
    song: Song,
    coverSide: Dp,
    actions: NowPlayingActions,
) {
    var showingSound by remember { mutableStateOf(false) }
    if (showingSound) SoundSheet(song.id, onDismiss = { showingSound = false })
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.l),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Cover(song, coverSide, state.isPlaying)
        Row(Modifier.padding(top = Spacing.s), verticalAlignment = Alignment.CenterVertically) {
            SongText(song, onShowSound = { showingSound = true }, Modifier.weight(1f))
            AddToPlaylistButton(song.id)
        }
        SeekBar(position, actions.onSeek, Modifier.padding(top = Spacing.xxs))
        TransportRow(state, actions)
        SteerControl(actions.onSteer)
        QuietActions(
            onStartRadio = { actions.onStartRadio(song.id) },
            onShowSound = { showingSound = true },
        )
    }
}

/** While paused the cover steps back a little. */
@Composable
private fun Cover(
    song: Song,
    side: Dp,
    playing: Boolean,
) {
    val scale by animateFloatAsState(if (playing) 1f else PAUSED_SCALE, spring(), label = "cover scale")
    AlbumArt(
        song = song,
        size = side,
        modifier =
            Modifier
                .padding(top = Spacing.xxs)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }.shadow(CoverShadow, CoverShape),
        onTint = true,
        shape = CoverShape,
    )
}

@Composable
private fun SongText(
    song: Song,
    onShowSound: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.clickable(onClickLabel = "Show sound", onClick = onShowSound).padding(end = Spacing.xs)) {
        Text(
            text = song.title,
            style = MaterialTheme.typography.headlineMedium,
            maxLines = TITLE_LINES,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = song.subtitle(),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** "+" (design 7.12): opens the add sheet for the playing song, so even in Shuffle all it is one tap away. */
@Composable
private fun AddToPlaylistButton(songId: SongId) {
    var open by remember { mutableStateOf(false) }
    FilledIconButton(
        onClick = { open = true },
        modifier = Modifier.size(AddButtonSize),
        colors =
            IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = QUIET_CONTAINER_ALPHA),
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
    ) {
        Icon(Icons.Default.Add, contentDescription = "Add to playlist")
    }
    if (open) AddToPlaylistSheet(AddTarget.Songs(listOf(songId)), onDismiss = { open = false })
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
            Icon(Icons.Default.SkipPrevious, contentDescription = "Previous", Modifier.size(SkipIconSize))
        }
        PlayPauseButton(state.isPlaying, actions.onPlayPause)
        IconButton(actions.onNext, enabled = state.hasNext || state.repeatMode != RepeatMode.OFF) {
            Icon(Icons.Default.SkipNext, contentDescription = "Next", Modifier.size(SkipIconSize))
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
    FilledIconButton(onClick, modifier = Modifier.size(PlayButtonSize), shape = CircleShape) {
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
