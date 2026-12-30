package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.core.model.SongId

/** All a song list knows of the player: which song is loaded and whether it plays (ADR 0173). */
data class PlayingSong(
    val id: SongId,
    val playing: Boolean,
)

/** How the row of the loaded song is marked, and what TalkBack says first. */
enum class PlayingMark(
    val spoken: String,
) {
    PLAYING("Playing"),
    PAUSED("Paused"),
}

internal fun PlayingSong?.markFor(song: SongId): PlayingMark? =
    this?.takeIf { it.id == song }?.let { if (it.playing) PlayingMark.PLAYING else PlayingMark.PAUSED }

/** A [State], so that only the rows whose mark changes read it again. */
val LocalPlayingSong = staticCompositionLocalOf<State<PlayingSong?>> { mutableStateOf(null) }

@Composable
fun playingMark(song: SongId): PlayingMark? {
    val current = LocalPlayingSong.current
    val mark by remember(current, song) { derivedStateOf { current.value.markFor(song) } }
    return mark
}

private val BarsSize = 18.dp
private val BarHeights = listOf(0.6f, 1f, 0.45f)
private const val BAR_SHARE = 0.2f
private const val PAUSED_ALPHA = 0.6f
private const val SCRIM_ALPHA = 0.55f

/** Three still bars. */
@Composable
fun PlayingBars(
    mark: PlayingMark,
    modifier: Modifier = Modifier,
) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(
        modifier
            .size(BarsSize)
            .alpha(if (mark == PlayingMark.PAUSED) PAUSED_ALPHA else 1f)
            .semantics { contentDescription = mark.spoken },
    ) {
        val width = size.width * BAR_SHARE
        val gap = (size.width - width * BarHeights.size) / (BarHeights.size - 1)
        BarHeights.forEachIndexed { index, share ->
            val height = size.height * share
            drawRoundRect(
                color = color,
                topLeft = Offset(index * (width + gap), (size.height - height) / 2),
                size = Size(width, height),
                cornerRadius = CornerRadius(width / 2),
            )
        }
    }
}

/** A [cover] of [size] with the bars on a dark layer over it while its song is loaded. */
@Composable
fun MarkedCover(
    mark: PlayingMark?,
    size: Dp,
    cover: @Composable () -> Unit,
) {
    Box(contentAlignment = Alignment.Center) {
        cover()
        if (mark != null) {
            Box(
                Modifier
                    .size(size)
                    .clip(coverShape(size))
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = SCRIM_ALPHA)),
                contentAlignment = Alignment.Center,
            ) { PlayingBars(mark) }
        }
    }
}
