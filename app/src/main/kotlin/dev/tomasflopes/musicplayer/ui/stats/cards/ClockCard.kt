package dev.tomasflopes.musicplayer.ui.stats.cards

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.core.taste.stats.ListeningClock
import dev.tomasflopes.musicplayer.ui.stats.StatsActions
import dev.tomasflopes.musicplayer.ui.stats.WrappedCard
import dev.tomasflopes.musicplayer.ui.stats.WrappedData
import dev.tomasflopes.musicplayer.ui.stats.clockWedges
import dev.tomasflopes.musicplayer.ui.stats.countText
import dev.tomasflopes.musicplayer.ui.theme.Palette
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import java.util.Locale
import javax.inject.Inject

/** "21:00": the hour as a clock reads it. */
internal fun hourText(hour: Int): String = "%02d:00".format(Locale.ENGLISH, hour)

private val ClockSize = 340.dp
private const val INNER = 0.34f

/** The label of each quarter and where it sits, as a direction from the centre. */
private val MARKS =
    listOf(
        "00" to Offset(0f, -1f),
        "06" to Offset(1f, 0f),
        "12" to Offset(0f, 1f),
        "18" to Offset(-1f, 0f),
    )

class ListeningClockCard
    @Inject
    constructor() : WrappedCard {
        override val id = "clock"
        override val order = 50

        override fun hasContent(data: WrappedData) = data.stats.clock.total > 0

        @Composable
        override fun Content(
            data: WrappedData,
            actions: StatsActions,
            modifier: Modifier,
        ) {
            val clock = data.stats.clock
            val peak = clock.peakHour ?: return
            val plays = countText(clock.playsByHour[peak], "play")
            Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                SectionTitle("When you listen", Modifier.fillMaxWidth())
                Box(
                    Modifier
                        .widthIn(max = ClockSize)
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clearAndSetSemantics {
                            contentDescription = "Listening clock. You listen most at ${hourText(peak)}, $plays."
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Face(clock)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(hourText(peak), style = MaterialTheme.typography.headlineSmall)
                        Text(plays, style = MaterialTheme.typography.bodySmall, color = quiet())
                    }
                }
            }
        }
    }

@Composable
private fun Face(clock: ListeningClock) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium.copy(color = quiet())
    val tone = Palette.bone
    val peak = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxSize()) {
        val labels = MARKS.map { (text, at) -> measurer.measure(text, style) to at }
        val room = labels.maxOf { maxOf(it.first.size.width, it.first.size.height) }.toFloat()
        val outer = size.minDimension / 2 - room - Spacing.xxxs.toPx()
        clockWedges(clock, center, size.minDimension / 2 * INNER, outer, tone, peak)
        labels.forEach { (label, at) ->
            val distance = size.minDimension / 2 - room / 2
            val middle = center + Offset(at.x * distance, at.y * distance)
            drawText(label, topLeft = middle - Offset(label.size.width / 2f, label.size.height / 2f))
        }
    }
}
