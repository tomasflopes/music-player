package dev.tomasflopes.musicplayer.ui.stats.cards

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodStats
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import dev.tomasflopes.musicplayer.ui.components.FitText
import dev.tomasflopes.musicplayer.ui.stats.LocalChartGrowth
import dev.tomasflopes.musicplayer.ui.stats.StatsActions
import dev.tomasflopes.musicplayer.ui.stats.WrappedCard
import dev.tomasflopes.musicplayer.ui.stats.WrappedData
import dev.tomasflopes.musicplayer.ui.stats.busiestBar
import dev.tomasflopes.musicplayer.ui.stats.busiestText
import dev.tomasflopes.musicplayer.ui.stats.comparisonText
import dev.tomasflopes.musicplayer.ui.stats.countText
import dev.tomasflopes.musicplayer.ui.stats.durationShort
import dev.tomasflopes.musicplayer.ui.stats.numberText
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject

private const val MS_PER_MINUTE = 60_000L
private const val GROW_MS = 400
private val BarArea = 132.dp
private val BarCorner = 3.dp
private val MONTH_LETTERS = Month.entries.map { it.getDisplayName(TextStyle.NARROW, Locale.ENGLISH) }
private val DAY_MARKS = listOf(1, 10, 20)

class MinutesListenedCard
    @Inject
    constructor() : WrappedCard {
        override val id = "minutes"
        override val order = 10

        override fun hasContent(data: WrappedData) = data.stats.minutesListened > 0

        @OptIn(ExperimentalLayoutApi::class)
        @Composable
        override fun Content(
            data: WrappedData,
            actions: StatsActions,
            modifier: Modifier,
        ) {
            val stats = data.stats
            val growth = LocalChartGrowth.current
            val period = stats.period.key
            val grown = remember(period) { Animatable(if (growth.hasGrown(period)) 1f else 0f) }
            LaunchedEffect(grown) {
                if (growth.claim(period)) grown.animateTo(1f, tween(GROW_MS)) else grown.snapTo(1f)
            }
            Column(modifier.fillMaxWidth()) {
                FitText(numberText(stats.minutesListened), max = 100.dp, min = 56.dp)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "minutes listened",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.alignByBaseline(),
                    )
                    Comparison(data, Modifier.alignByBaseline())
                }
                Bars(stats, { grown.value }, Modifier.padding(top = Spacing.m))
                Text(
                    text =
                        listOfNotNull(
                            "${durationShort(stats.listenedMs)} over ${countText(stats.totalPlays, "play")}.",
                            busiestText(stats),
                        ).joinToString(" "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = quiet(),
                    modifier = Modifier.padding(top = Spacing.xxs),
                )
            }
        }
    }

@Composable
private fun Comparison(
    data: WrappedData,
    modifier: Modifier,
) {
    val stats = data.stats
    val text = comparisonText(stats.listenedMs, stats.previousListenedMs, stats.period) ?: return
    val rose = stats.listenedMs / MS_PER_MINUTE > (stats.previousListenedMs ?: 0) / MS_PER_MINUTE
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color =
            if (data.running && rose) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        modifier =
            modifier.then(
                if (data.running) Modifier.semantics { contentDescription = "$text, same days" } else Modifier,
            ),
    )
}

/** One bar per day of the month, or month of the year; the longest in orange with its minutes over it. */
@Composable
private fun Bars(
    stats: PeriodStats,
    grown: () -> Float,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val peakStyle = MaterialTheme.typography.labelLarge.copy(color = MaterialTheme.colorScheme.primary)
    val axisStyle = MaterialTheme.typography.labelMedium.copy(color = quiet())
    val peakColor = MaterialTheme.colorScheme.primary
    val barColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
    val bars = stats.bars
    val busiest = busiestBar(bars)
    val peakText = busiest?.let { "${numberText(bars[it] / MS_PER_MINUTE)} min" }.orEmpty()
    val peak = measurer.measure(peakText, peakStyle)
    val labels =
        if (stats.period is StatsPeriod.Year) {
            MONTH_LETTERS.mapIndexed { index, letter -> index to letter }
        } else {
            (DAY_MARKS + bars.size).map { it - 1 to it.toString() }
        }.map { (index, text) -> index to measurer.measure(text, axisStyle) }
    val height =
        with(LocalDensity.current) {
            (peak.size.height + (labels.maxOfOrNull { it.second.size.height } ?: 0)).toDp()
        } + BarArea + Spacing.xxs * 2
    val description =
        "Listening chart. ${durationShort(stats.listenedMs)} in total. ${busiestText(stats).orEmpty()}"
    Canvas(modifier.fillMaxWidth().height(height).semantics { contentDescription = description }) {
        val slot = size.width / bars.size
        val width = slot * if (stats.period is StatsPeriod.Year) 0.6f else 0.72f
        val bottom = peak.size.height + Spacing.xxs.toPx() + BarArea.toPx()
        val most = bars.maxOrNull()?.takeIf { it > 0 } ?: return@Canvas
        bars.forEachIndexed { index, ms ->
            if (ms > 0) {
                val tall = maxOf(BarCorner.toPx(), BarArea.toPx() * ms / most) * grown()
                drawRoundRect(
                    color = if (index == busiest) peakColor else barColor,
                    topLeft = Offset(index * slot + (slot - width) / 2, bottom - tall),
                    size = Size(width, tall),
                    cornerRadius = CornerRadius(BarCorner.toPx()),
                )
            }
        }

        // Centred on its bar, kept inside the edges on the first and last one.
        fun under(
            index: Int,
            textWidth: Int,
        ) = ((index + 0.5f) * slot - textWidth / 2f).coerceIn(0f, maxOf(0f, size.width - textWidth))
        busiest?.let { drawText(peak, topLeft = Offset(under(it, peak.size.width), 0f)) }
        labels.forEach { (index, label) ->
            drawText(label, topLeft = Offset(under(index, label.size.width), bottom + Spacing.xxs.toPx()))
        }
    }
}
