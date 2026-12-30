package dev.tomasflopes.musicplayer.ui.stats

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import dev.tomasflopes.musicplayer.core.taste.stats.ListeningClock

private const val HOUR_DEGREES = 360f / ListeningClock.HOURS
private const val GAP_DEGREES = 2f
private const val TOP = -90f
private const val QUIETEST = 0.25f
private const val LOUDEST = 0.6f

/**
 * The 24 wedges of a listening clock, midnight at the top, clockwise: each a faint track from [inner] to [outer]
 * with its plays filled from the inside, the peak hour in [peak]. Shared by the dashboard and the story.
 */
fun DrawScope.clockWedges(
    clock: ListeningClock,
    center: Offset,
    inner: Float,
    outer: Float,
    tone: Color,
    peak: Color,
    /** The faint full-length wedge behind each hour. */
    track: Boolean = true,
) {
    val most = clock.playsByHour.max()
    clock.playsByHour.forEachIndexed { hour, plays ->
        val start = TOP + hour * HOUR_DEGREES + GAP_DEGREES / 2
        if (track) wedge(center, inner, outer, start, tone.copy(alpha = 0.07f))
        if (plays > 0) {
            val share = plays.toFloat() / most
            val color =
                if (hour == clock.peakHour) peak else tone.copy(alpha = QUIETEST + (LOUDEST - QUIETEST) * share)
            wedge(center, inner, inner + (outer - inner) * share, start, color)
        }
    }
}

private fun DrawScope.wedge(
    center: Offset,
    inner: Float,
    outer: Float,
    start: Float,
    color: Color,
) {
    val sweep = HOUR_DEGREES - GAP_DEGREES
    val path =
        Path().apply {
            arcTo(Rect(center, outer), start, sweep, forceMoveTo = true)
            arcTo(Rect(center, inner), start + sweep, -sweep, forceMoveTo = false)
            close()
        }
    drawPath(path, color)
}
