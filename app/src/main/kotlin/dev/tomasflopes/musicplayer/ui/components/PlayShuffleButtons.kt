package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import dev.tomasflopes.musicplayer.ui.theme.Spacing

/**
 * Shuffle and Play in order for a list of songs (ADR 0048): Shuffle is the primary, filled button and comes first;
 * Play in order is the secondary one. Both are disabled while there is nothing to play.
 */
@Composable
fun PlayShuffleButtons(
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    HalvesOrStacked(modifier.fillMaxWidth().padding(horizontal = Spacing.s, vertical = Spacing.xxs)) {
        ShuffleButton(onShuffle, enabled = enabled)
        PlayInOrderButton(onPlay, enabled = enabled)
    }
}

/** Whether children this wide, each on one line, all fit in equal shares of [width] with [gap] between them. */
internal fun fitsInEqualShares(
    childWidths: List<Int>,
    width: Int,
    gap: Int,
): Boolean {
    if (childWidths.isEmpty()) return true
    val share = (width - gap * (childWidths.size - 1)) / childWidths.size
    return childWidths.all { it <= share }
}

/**
 * The children side by side in equal shares of the width, or one under the other, each as wide as the screen, when a
 * label would have to wrap in its share (large text).
 */
@Composable
private fun HalvesOrStacked(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier) { measurables, constraints ->
        val width = constraints.maxWidth
        val gap = Spacing.xxs.roundToPx()
        val natural = measurables.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val sideBySide = fitsInEqualShares(natural, width, gap)
        val childWidth = if (sideBySide) (width - gap * (measurables.size - 1)) / measurables.size else width
        val placeables = measurables.map { it.measure(Constraints(minWidth = childWidth, maxWidth = childWidth)) }
        val height =
            if (sideBySide) {
                placeables.maxOfOrNull { it.height } ?: 0
            } else {
                placeables.sumOf { it.height }
            }
        layout(width, height) {
            var offset = 0
            placeables.forEach {
                if (sideBySide) it.placeRelative(offset, 0) else it.placeRelative(0, offset)
                offset += if (sideBySide) childWidth + gap else it.height
            }
        }
    }
}

/** The primary action of a list: play it shuffled. */
@Composable
fun ShuffleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(onClick = onClick, enabled = enabled, modifier = modifier) {
        Icon(Icons.Default.Shuffle, contentDescription = null)
        Spacer(Modifier.width(Spacing.xxs))
        Text("Shuffle")
    }
}

/** The secondary action of a list: play it in its own order. */
@Composable
fun PlayInOrderButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    FilledTonalButton(onClick = onClick, enabled = enabled, modifier = modifier) {
        Icon(Icons.Default.PlayArrow, contentDescription = null)
        Spacer(Modifier.width(Spacing.xxs))
        Text("Play in order")
    }
}
