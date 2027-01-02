package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import dev.tomasflopes.musicplayer.ui.theme.MixColours
import dev.tomasflopes.musicplayer.ui.theme.Palette

private const val FIELD = 200f

fun mixColours(id: Int): MixColours = Palette.mixes[id] ?: Palette.unknownMix

@Composable
fun MixArt(
    id: Int,
    modifier: Modifier = Modifier,
) {
    val colours = mixColours(id)
    val shapes = MixDrawings[id].orEmpty()
    Spacer(
        modifier.drawWithCache {
            val scale = maxOf(size.width, size.height) / FIELD
            val left = (size.width - FIELD * scale) / 2
            val top = (size.height - FIELD * scale) / 2
            val paths =
                shapes.filterIsInstance<Outline>().associateWith {
                    PathParser()
                        .parsePathString(
                            it.data,
                        ).toPath()
                }
            onDrawBehind {
                clipRect {
                    drawRect(colours.ground)
                    withTransform({
                        translate(left, top)
                        scale(scale, scale, Offset.Zero)
                    }) {
                        shapes.forEach { shape -> draw(shape, colours, paths[shape]) }
                    }
                }
            }
        },
    )
}

private fun DrawScope.draw(
    shape: MixShape,
    colours: MixColours,
    path: Path?,
) {
    val colour =
        when (shape.ink) {
            Ink.Ground -> colours.ground
            Ink.Mid -> colours.mid
            Ink.Light -> colours.light
        }
    val style =
        shape.stroke?.let {
            Stroke(
                width = it,
                cap = if (shape.round) StrokeCap.Round else StrokeCap.Butt,
                join = if (shape.round) StrokeJoin.Round else StrokeJoin.Miter,
            )
        } ?: Fill
    when (shape) {
        is Dot -> drawCircle(colour, shape.radius, Offset(shape.x, shape.y), shape.alpha, style)
        is Tile ->
            drawRoundRect(
                color = colour,
                topLeft = Offset(shape.x, shape.y),
                size = Size(shape.width, shape.height),
                cornerRadius = CornerRadius(shape.corner),
                alpha = shape.alpha,
                style = style,
            )
        is Outline -> path?.let { drawPath(it, colour, shape.alpha, style) }
    }
}
