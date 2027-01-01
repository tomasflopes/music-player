package dev.tomasflopes.musicplayer.ui.stats

import dev.tomasflopes.musicplayer.core.taste.stats.PeriodStats
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import java.text.NumberFormat
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

private const val MS_PER_MINUTE = 60_000L
private const val MINUTES_PER_HOUR = 60

fun numberText(value: Long): String = NumberFormat.getIntegerInstance(Locale.ENGLISH).format(value)

fun countText(
    count: Int,
    one: String,
): String = "${numberText(count.toLong())} $one" + if (count == 1) "" else "s"

fun durationShort(ms: Long): String {
    val minutes = ms / MS_PER_MINUTE
    val rest = "${minutes % MINUTES_PER_HOUR} min"
    return if (minutes < MINUTES_PER_HOUR) rest else "${numberText(minutes / MINUTES_PER_HOUR)} h $rest"
}

fun comparisonText(
    listenedMs: Long,
    previousMs: Long?,
    period: StatsPeriod,
): String? {
    if (previousMs == null) return null
    val before =
        when (val previous = period.previous()) {
            is StatsPeriod.Month -> monthName(previous.value.month)
            is StatsPeriod.Year -> previous.value.toString()
        }
    val difference = listenedMs / MS_PER_MINUTE - previousMs / MS_PER_MINUTE
    return when {
        difference > 0 -> "+${numberText(difference)} on $before"
        difference < 0 -> "-${numberText(-difference)} on $before"
        else -> "Same as $before"
    }
}

fun busiestBar(bars: List<Long>): Int? = bars.indices.maxByOrNull { bars[it] }?.takeIf { bars[it] > 0 }

fun busiestText(stats: PeriodStats): String? =
    when (stats.period) {
        is StatsPeriod.Month ->
            stats.longestDay?.date?.let {
                "Busiest on ${it.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${it.dayOfMonth}."
            }
        is StatsPeriod.Year -> busiestBar(stats.bars)?.let { "Busiest in ${monthName(Month.of(it + 1))}." }
    }

fun sinceText(period: StatsPeriod): String =
    when (val before = period.previous()) {
        is StatsPeriod.Month -> "since ${monthName(before.value.month)}"
        is StatsPeriod.Year -> "since ${before.value}"
    }

fun namesText(names: List<String>): String =
    if (names.size < 2) names.joinToString() else names.dropLast(1).joinToString() + " and " + names.last()

fun newSongsDescription(
    count: Int,
    artists: List<String>,
): String {
    val songs = countText(count, "new song") + "."
    return if (artists.isEmpty()) songs else "$songs Most by ${namesText(artists).removeSuffix(".")}."
}
