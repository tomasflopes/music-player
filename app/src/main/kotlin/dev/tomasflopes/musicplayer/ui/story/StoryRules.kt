package dev.tomasflopes.musicplayer.ui.story

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import dev.tomasflopes.musicplayer.ui.stats.RankedSong
import dev.tomasflopes.musicplayer.ui.stats.monthName
import java.time.LocalDate

private const val COVERS = 3
private const val THIRD = 3
private const val TEEN_FIRST = 11
private const val TEEN_LAST = 13
private const val TEN = 10
private const val HUNDRED = 100

/** Where a tap at [x] of [width] goes: the left third back, the rest forward, never past either end. */
fun pageAfterTap(
    x: Float,
    width: Float,
    page: Int,
    count: Int,
): Int = (page + if (x < width / THIRD) -1 else 1).coerceIn(0, maxOf(0, count - 1))

fun ordinal(day: Int): String {
    val suffix =
        when {
            day % HUNDRED in TEEN_FIRST..TEEN_LAST -> "th"
            day % TEN == 1 -> "st"
            day % TEN == 2 -> "nd"
            day % TEN == THIRD -> "rd"
            else -> "th"
        }
    return "$day$suffix"
}

/** The opening page's sentence; [firstDay] is the period's first day, or the log's when it began there. */
fun openingLine(
    period: StatsPeriod,
    firstDay: LocalDate,
): String {
    val span =
        when (period) {
            is StatsPeriod.Month ->
                "from the ${ordinal(firstDay.dayOfMonth)} to the ${ordinal(period.value.lengthOfMonth())}"
            is StatsPeriod.Year -> "from ${firstDay.dayOfMonth} ${monthName(firstDay.month)} to 31 December"
        }
    return "Everything you played, $span."
}

private const val MS_PER_MINUTE = 60_000L
private const val MINUTES_PER_HOUR = 60
private const val HOURS_PER_DAY = 24
private const val HOURS_TO_COUNT_DAYS = 48

private fun unit(
    count: Long,
    name: String,
) = "$count $name" + if (count == 1L) "" else "s"

/** "That is 18 hours and 22 minutes of music.", days from 48 hours on; null under an hour. */
fun durationSentence(ms: Long): String? {
    val minutes = ms / MS_PER_MINUTE
    val hours = minutes / MINUTES_PER_HOUR
    if (hours == 0L) return null
    val (large, small) =
        if (hours >= HOURS_TO_COUNT_DAYS) {
            unit(hours / HOURS_PER_DAY, "day") to (hours % HOURS_PER_DAY).let { it to unit(it, "hour") }
        } else {
            unit(hours, "hour") to (minutes % MINUTES_PER_HOUR).let { it to unit(it, "minute") }
        }
    val rest = if (small.first == 0L) "" else " and ${small.second}"
    return "That is $large$rest of music."
}

/** The covers of the opening page: the best three songs with different covers. */
fun openingCovers(ranked: List<RankedSong>): List<Song> =
    ranked
        .map { it.song }
        .filter { it.hasCover }
        .distinctBy { it.albumId ?: it.id }
        .take(COVERS)
