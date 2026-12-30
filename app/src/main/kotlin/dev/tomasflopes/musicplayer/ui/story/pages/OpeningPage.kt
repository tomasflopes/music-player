package dev.tomasflopes.musicplayer.ui.story.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.components.FitText
import dev.tomasflopes.musicplayer.ui.components.record
import dev.tomasflopes.musicplayer.ui.stats.WrappedData
import dev.tomasflopes.musicplayer.ui.stats.monthName
import dev.tomasflopes.musicplayer.ui.story.PageLayout
import dev.tomasflopes.musicplayer.ui.story.StoryActions
import dev.tomasflopes.musicplayer.ui.story.StoryData
import dev.tomasflopes.musicplayer.ui.story.StoryPage
import dev.tomasflopes.musicplayer.ui.story.openingCovers
import dev.tomasflopes.musicplayer.ui.story.openingLine
import dev.tomasflopes.musicplayer.ui.theme.Palette
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import javax.inject.Inject

private val MinPicture = 260.dp
private val CoverShape = RoundedCornerShape(20.dp)

/** The picture is this many times as tall as its unit, so both fit whichever side is the shorter. */
private const val TALL = 1.25f

class OpeningPage
    @Inject
    constructor() : StoryPage {
        override val id = "opening"
        override val order = 10

        override fun hasContent(data: WrappedData) = true

        override fun onLight(data: WrappedData) = true

        @Composable
        override fun Content(
            data: StoryData,
            actions: StoryActions,
            safe: PaddingValues,
        ) {
            val stats = data.wrapped.stats
            val name =
                when (val period = stats.period) {
                    is StatsPeriod.Month -> monthName(period.value.month)
                    is StatsPeriod.Year -> period.key
                }
            Box(Modifier.fillMaxSize().background(Palette.bone)) {
                PageLayout(
                    safe,
                    MinPicture,
                    words = {
                        Text("Your", style = MaterialTheme.typography.headlineMedium, color = Palette.onBone)
                        FitText(name, max = 76.dp, min = 44.dp, color = Palette.onBone)
                        Text(
                            openingLine(stats.period, stats.firstDay),
                            style = MaterialTheme.typography.titleLarge,
                            color = Palette.onBone,
                            modifier = Modifier.padding(top = Spacing.xs),
                        )
                    },
                    picture = { Pile(openingCovers(data.top)) },
                )
                Text(
                    "Tap to start",
                    style = MaterialTheme.typography.labelLarge,
                    color = Palette.onBone,
                    modifier =
                        Modifier
                            .align(Alignment.BottomStart)
                            .padding(bottom = safe.calculateBottomPadding())
                            .padding(Spacing.l),
                )
            }
        }
    }

/** A record with up to three covers around it, the first in front; the lower left is left clear. */
@Composable
private fun Pile(covers: List<Song>) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val unit = min(maxWidth, maxHeight / TALL)
        // Against the right edge, so a small picture still leaves "Tap to start" clear.
        val left = maxWidth - unit

        @Composable
        fun cover(
            index: Int,
            side: Float,
            x: Float,
            up: Float,
            turn: Float,
        ) {
            val song = covers.getOrNull(index) ?: return
            AlbumArt(
                song,
                unit * side,
                Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = left + unit * x, y = -unit * up)
                    .rotate(turn)
                    .shadow(12.dp, CoverShape),
                shape = CoverShape,
            )
        }
        cover(2, side = 0.52f, x = -0.06f, up = 0.42f, turn = -10f)
        cover(1, side = 0.58f, x = 0.53f, up = 0.6f, turn = 9f)
        Canvas(
            Modifier
                .align(Alignment.BottomStart)
                .offset(x = left + unit * 0.1f, y = -unit * 0.18f)
                .size(unit * 0.72f),
        ) {
            record(center, size.minDimension / 2, Palette.onBone, Palette.bone, Color(0xFF332200), ringed = false)
        }
        cover(0, side = 0.68f, x = 0.38f, up = -0.02f, turn = 5f)
    }
}
