package dev.tomasflopes.musicplayer.ui.stats

import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

/** "November 2026" for a month, "2026" for a year. English whatever the phone's language: the screens are. */
fun periodLabel(
    period: StatsPeriod,
    locale: Locale = Locale.ENGLISH,
): String =
    when (period) {
        is StatsPeriod.Month -> "${period.value.month.getDisplayName(
            TextStyle.FULL_STANDALONE,
            locale,
        )} ${period.value.year}"
        is StatsPeriod.Year -> period.value.toString()
    }

/** [periodLabel] without the year for a month of [currentYear]. */
fun periodName(
    period: StatsPeriod,
    currentYear: Int,
): String =
    if (period is StatsPeriod.Month && period.value.year == currentYear) {
        monthName(period.value.month)
    } else {
        periodLabel(period)
    }

fun monthName(month: Month): String = month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.ENGLISH)
