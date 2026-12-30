package dev.tomasflopes.musicplayer.ui.story.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.ui.stats.FitText
import dev.tomasflopes.musicplayer.ui.stats.WrappedData
import dev.tomasflopes.musicplayer.ui.stats.numberText
import dev.tomasflopes.musicplayer.ui.story.PageLayout
import dev.tomasflopes.musicplayer.ui.story.StoryActions
import dev.tomasflopes.musicplayer.ui.story.StoryData
import dev.tomasflopes.musicplayer.ui.story.StoryPage
import dev.tomasflopes.musicplayer.ui.story.durationSentence
import dev.tomasflopes.musicplayer.ui.story.record
import dev.tomasflopes.musicplayer.ui.theme.Palette
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import javax.inject.Inject

private val MinPicture = 200.dp
private const val CENTRE_X = 0.77f
private const val RADIUS = 0.92f
private val PULL = 20.dp

/** Closes the room the big number's line leaves under its digits. */
private fun Modifier.pulledUp(by: Dp) =
    layout { measurable, constraints ->
        val placed = measurable.measure(constraints)
        layout(placed.width, placed.height - by.roundToPx()) { placed.place(0, -by.roundToPx()) }
    }

class MinutesPage
    @Inject
    constructor() : StoryPage {
        override val id = "minutes"
        override val order = 20

        override fun hasContent(data: WrappedData) = data.stats.minutesListened > 0

        override fun onLight(data: WrappedData) = true

        @Composable
        override fun Content(
            data: StoryData,
            actions: StoryActions,
            safe: PaddingValues,
        ) {
            val stats = data.wrapped.stats
            Box(Modifier.fillMaxSize().background(Palette.orange)) {
                PageLayout(
                    safe,
                    MinPicture,
                    words = {
                        Text(
                            "You pressed play for",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Palette.onBone,
                        )
                        FitText(numberText(stats.minutesListened), max = 146.dp, min = 64.dp, color = Palette.onBone)
                        FitText(
                            if (stats.minutesListened == 1L) "minute" else "minutes",
                            max = 72.dp,
                            min = 40.dp,
                            color = Palette.onBone,
                            modifier = Modifier.pulledUp(PULL),
                        )
                        durationSentence(stats.listenedMs)?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.titleLarge,
                                color = Palette.onBone,
                                modifier = Modifier.padding(top = Spacing.s),
                            )
                        }
                    },
                    picture = {
                        Canvas(Modifier.fillMaxSize()) {
                            // Its centre sits just above the bottom edge, so it bleeds off the page.
                            val radius = minOf(size.width * RADIUS, size.height)
                            val centre = Offset(size.width * CENTRE_X, size.height)
                            record(centre, radius, Palette.onBone, Palette.orange, Palette.orange)
                        }
                    },
                )
            }
        }
    }
