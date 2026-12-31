package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import dev.tomasflopes.musicplayer.core.model.SongId
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.cos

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

val LocalMarksMove = compositionLocalOf { true }

private val BarsSize = 18.dp
private val BarHeights = listOf(0.6f, 1f, 0.45f)
private const val BAR_SHARE = 0.2f
private const val PAUSED_ALPHA = 0.6f
private const val SCRIM_ALPHA = 0.55f
private val BarCycles = listOf(820, 1180, 960)
private val BarStarts = listOf(0f, 0.35f, 0.7f)
private const val LOW_BAR = 0.3f
private const val SETTLE_MS = 200

internal fun barShare(
    bar: Int,
    millis: Long,
    moving: Float,
): Float {
    val turn = millis.toFloat() / BarCycles[bar] + BarStarts[bar]
    val wave = LOW_BAR + (1 - LOW_BAR) * (1 - cos(2 * PI.toFloat() * turn)) / 2
    return lerp(BarHeights[bar], wave, moving)
}

/** Three bars, moving while the song plays. */
@Composable
fun PlayingBars(
    mark: PlayingMark,
    modifier: Modifier = Modifier,
) {
    val color = MaterialTheme.colorScheme.primary
    val moves = mark == PlayingMark.PLAYING && LocalMarksMove.current
    val millis = remember { mutableLongStateOf(0) }
    val moving = remember { Animatable(0f) }
    LaunchedEffect(moves) {
        val scale = coroutineContext[MotionDurationScale]
        if (moves && scale?.scaleFactor != 0f) {
            launch { moving.animateTo(1f, tween(SETTLE_MS)) }
            val start = withInfiniteAnimationFrameMillis { it }
            while (scale?.scaleFactor != 0f) withInfiniteAnimationFrameMillis { millis.longValue = it - start }
            moving.snapTo(0f)
        } else {
            moving.animateTo(0f, tween(SETTLE_MS))
        }
    }
    Canvas(modifier.size(BarsSize).semantics { contentDescription = mark.spoken }) {
        val blend = moving.value
        val alpha = if (mark == PlayingMark.PAUSED) lerp(PAUSED_ALPHA, 1f, blend) else 1f
        val width = size.width * BAR_SHARE
        val gap = (size.width - width * BarHeights.size) / (BarHeights.size - 1)
        repeat(BarHeights.size) { index ->
            val height = size.height * barShare(index, millis.longValue, blend)
            drawRoundRect(
                color = color,
                topLeft = Offset(index * (width + gap), (size.height - height) * lerp(0.5f, 1f, blend)),
                size = Size(width, height),
                cornerRadius = CornerRadius(width / 2),
                alpha = alpha,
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
