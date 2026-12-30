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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.core.taste.stats.ListeningClock
import dev.tomasflopes.musicplayer.ui.components.FitText
import dev.tomasflopes.musicplayer.ui.stats.WrappedData
import dev.tomasflopes.musicplayer.ui.stats.cards.hourText
import dev.tomasflopes.musicplayer.ui.stats.clockWedges
import dev.tomasflopes.musicplayer.ui.story.PageLayout
import dev.tomasflopes.musicplayer.ui.story.StoryActions
import dev.tomasflopes.musicplayer.ui.story.StoryData
import dev.tomasflopes.musicplayer.ui.story.StoryPage
import dev.tomasflopes.musicplayer.ui.story.clockOnRight
import dev.tomasflopes.musicplayer.ui.story.hourSentence
import dev.tomasflopes.musicplayer.ui.story.longestDayText
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import javax.inject.Inject
import kotlin.math.cos
import kotlin.math.sin

private val MinClock = 320.dp
private val Room = 28.dp
private const val CENTRE = 0.87f
private const val MIDDLE = 0.5f
private const val LEAN = 0.18f
private const val HALF = 0.5f
private const val RADIUS = 0.84f
private const val HOLE = 0.23f
private const val QUARTER = 90f
private const val HOURS_PER_QUARTER = 6
private const val LAST_HOUR = 23
private const val HOUR = 360f / ListeningClock.HOURS

class HourPage
    @Inject
    constructor() : StoryPage {
        override val id = "hour"
        override val order = 50

        override fun hasContent(data: WrappedData) = data.stats.clock.total > 0

        @Composable
        override fun Content(
            data: StoryData,
            actions: StoryActions,
            safe: PaddingValues,
        ) {
            val stats = data.wrapped.stats
            val peak = stats.clock.peakHour ?: return
            val colour = MaterialTheme.colorScheme.onPrimaryContainer
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primaryContainer)) {
                PageLayout(
                    safe,
                    MinClock,
                    words = {
                        Text("Your hour was", style = MaterialTheme.typography.headlineMedium, color = colour)
                        FitText(hourText(peak), max = 128.dp, min = 72.dp, color = colour)
                        Text(
                            hourSentence(stats.clock.playsByHour[peak], peak),
                            style = MaterialTheme.typography.titleLarge,
                            color = colour,
                        )
                        stats.longestDay?.let {
                            Text(
                                longestDayText(stats.period, it),
                                style = MaterialTheme.typography.bodyLarge,
                                color = colour,
                                modifier = Modifier.padding(top = Spacing.l),
                            )
                        }
                    },
                    picture = { Clock(stats.clock, peak) },
                )
            }
        }
    }

/** A clock bigger than the page: its far side bleeds off, the peak wedge never does. */
@Composable
private fun Clock(
    clock: ListeningClock,
    peak: Int,
) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onPrimaryContainer)
    val tone = MaterialTheme.colorScheme.onPrimaryContainer
    val accent = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxSize()) {
        // Away from where the peak points, so its wedge has the longer run.
        val lean = -direction((peak + HALF) * HOUR).y
        val centre =
            Offset(
                size.width * if (clockOnRight(peak)) CENTRE else 1 - CENTRE,
                size.height * (MIDDLE + LEAN * lean),
            )
        val outer = outerRadius(peak, centre, size, size.width * RADIUS, Room.toPx())
        clockWedges(clock, centre, outer * HOLE, outer, tone, accent, track = false)
        val most = clock.playsByHour.max()
        listOf("00", "06", "12", "18").forEachIndexed { quarter, text ->
            val label = measurer.measure(text, style)
            val half = Offset(label.size.width / 2f, label.size.height / 2f)
            val to = direction(quarter * QUARTER)
            // Just past the wedges, pulled in from an edge only while it stays clear of the two beside it.
            val edge =
                if (to.x ==
                    0f
                ) {
                    minOf(centre.y, size.height - centre.y)
                } else {
                    reach(to.x, centre.x, size.width, 0f)
                }
            val distance = minOf(outer + Room.toPx() / 2, edge - maxOf(half.x, half.y))
            val hour = quarter * HOURS_PER_QUARTER
            val beside = maxOf(clock.playsByHour[hour], clock.playsByHour[(hour + LAST_HOUR) % ListeningClock.HOURS])
            val tip = outer * HOLE + outer * (1 - HOLE) * beside / most
            if (distance - maxOf(half.x, half.y) > tip) drawText(label, topLeft = centre + to * distance - half)
        }
    }
}

/** [degrees] clockwise from the top. */
private fun direction(degrees: Float): Offset {
    val angle = Math.toRadians(degrees.toDouble())
    return Offset(sin(angle).toFloat(), -cos(angle).toFloat())
}

/** The largest radius, up to [most], at which the outer corners of the [peak] wedge stay [room] inside [size]. */
internal fun outerRadius(
    peak: Int,
    centre: Offset,
    size: Size,
    most: Float,
    room: Float,
): Float =
    listOf(peak * HOUR, (peak + 1) * HOUR).fold(most) { radius, degrees ->
        val to = direction(degrees)
        val across = reach(to.x, centre.x, size.width, room)
        val down = reach(to.y, centre.y, size.height, room)
        minOf(radius, across, down)
    }

/** How far one can go from [from] along [step] (one axis of a direction) before leaving the room. */
private fun reach(
    step: Float,
    from: Float,
    length: Float,
    room: Float,
): Float =
    when {
        step > FLAT -> (length - room - from) / step
        step < -FLAT -> (from - room) / -step
        else -> Float.MAX_VALUE
    }

private const val FLAT = 0.001f
