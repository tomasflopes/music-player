package dev.tomasflopes.musicplayer.ui.nowplaying

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min

private val SideMargin = 24.dp
private const val HEIGHT_SHARE = 0.46f

// What has to stay in sight with the cover: top row, seek bar, transport and gaps, and the text that grows with it.
private val FixedRows = 232.dp
private val ScaledRows = 106.dp
private val SmallestCover = 96.dp

/**
 * The cover's side on a sheet of this size: the width less its margins, at most 46 % of the height, and smaller
 * still when the title, seek bar and transport would not fit under it.
 */
internal fun coverSize(
    sheetWidth: Dp,
    sheetHeight: Dp,
    fontScale: Float,
): Dp {
    val room = sheetHeight - FixedRows - ScaledRows * fontScale
    return min(min(sheetWidth - SideMargin * 2, sheetHeight * HEIGHT_SHARE), room).coerceAtLeast(SmallestCover)
}
