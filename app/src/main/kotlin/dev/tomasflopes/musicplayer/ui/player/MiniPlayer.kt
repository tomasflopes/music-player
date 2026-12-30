package dev.tomasflopes.musicplayer.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.playback.PlaybackPosition
import dev.tomasflopes.musicplayer.playback.PlaybackState
import dev.tomasflopes.musicplayer.playback.queue.RepeatMode
import dev.tomasflopes.musicplayer.ui.art.quietOnTint
import dev.tomasflopes.musicplayer.ui.art.rememberCoverTint
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.theme.ArtSize
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import kotlinx.coroutines.flow.Flow

private val ProgressHeight = 2.dp
private val ProgressInset = 20.dp
private val SideMargin = 10.dp
private val MinHeight = 64.dp
private val PillShape = RoundedCornerShape(20.dp)
private const val PROGRESS_REST_ALPHA = 0.18f

/**
 * The floating pill above the tabs, in the song's tint; draws nothing while no song is loaded. Tapping it, outside
 * the buttons, calls [onOpen].
 */
@Composable
fun MiniPlayer(
    state: PlaybackState,
    position: Flow<PlaybackPosition>,
    onOpen: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val song = state.current ?: return
    Surface(
        onClick = onOpen,
        modifier = modifier.fillMaxWidth().padding(horizontal = SideMargin, vertical = Spacing.xxxs),
        shape = PillShape,
        color = rememberCoverTint(song),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Box(Modifier.heightIn(min = MinHeight), contentAlignment = Alignment.Center) {
            Row(
                modifier = Modifier.padding(start = Spacing.xs, end = Spacing.xxxs).padding(vertical = Spacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AlbumArt(song, ArtSize.mini, onTint = true)
                TrackText(song, Modifier.weight(1f).padding(horizontal = Spacing.xs))
                Controls(state, onPrevious, onPlayPause, onNext)
            }
            ProgressLine(position, Modifier.align(Alignment.BottomCenter).padding(horizontal = ProgressInset))
        }
    }
}

/** A thin line along the bottom of the pill showing how far the song has played; the only part a tick recomposes. */
@Composable
private fun ProgressLine(
    position: Flow<PlaybackPosition>,
    modifier: Modifier = Modifier,
) {
    val current by position.collectAsStateWithLifecycle(PlaybackPosition())
    val fraction =
        if (current.durationMs > 0) (current.positionMs.toFloat() / current.durationMs).coerceIn(0f, 1f) else 0f
    Box(
        modifier
            .fillMaxWidth()
            .height(ProgressHeight)
            .background(Color.White.copy(alpha = PROGRESS_REST_ALPHA)),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary),
        )
    }
}

@Composable
private fun TrackText(
    song: Song,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(
            text = song.title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = song.artistName,
            style = MaterialTheme.typography.bodySmall,
            color = quietOnTint(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Controls(
    state: PlaybackState,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
) {
    IconButton(onPrevious, enabled = state.hasPrevious) {
        Icon(Icons.Default.SkipPrevious, contentDescription = "Previous")
    }
    IconButton(onPlayPause) {
        if (state.isPlaying) {
            Icon(Icons.Default.Pause, contentDescription = "Pause")
        } else {
            Icon(Icons.Default.PlayArrow, contentDescription = "Play")
        }
    }
    IconButton(onNext, enabled = state.hasNext || state.repeatMode != RepeatMode.OFF) {
        Icon(Icons.Default.SkipNext, contentDescription = "Next")
    }
}
