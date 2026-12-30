package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

/** Radii of the grooves as shares of the disc, the brighter ones first. */
private val BRIGHT = listOf(0.82f, 0.64f, 0.48f)
private val FAINT = listOf(0.94f, 0.76f, 0.70f, 0.58f, 0.54f)
private const val LABEL = 0.31f
private const val LABEL_RING = 0.22f
private const val HOLE = 0.04f
private const val THINNEST = 260
private const val BRIGHT_ALPHA = 0.8f
private const val FAINT_ALPHA = 0.35f
private const val RING_WIDTH = 0.027f

/** A record seen from above. With [ringed], the label has a dark ring and a spindle. */
fun DrawScope.record(
    center: Offset,
    radius: Float,
    disc: Color,
    groove: Color,
    label: Color,
    ringed: Boolean = true,
) {
    drawCircle(disc, radius, center)
    val line = Stroke(maxOf(1f, radius / THINNEST))
    BRIGHT.forEach { drawCircle(groove.copy(alpha = BRIGHT_ALPHA), radius * it, center, style = line) }
    FAINT.forEach { drawCircle(groove.copy(alpha = FAINT_ALPHA), radius * it, center, style = line) }
    drawCircle(label, radius * LABEL, center)
    if (ringed) drawCircle(disc, radius * LABEL_RING, center, style = Stroke(radius * RING_WIDTH))
    drawCircle(disc, radius * HOLE, center)
}
