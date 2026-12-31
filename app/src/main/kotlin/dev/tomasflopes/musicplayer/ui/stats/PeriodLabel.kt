package dev.tomasflopes.musicplayer.ui.stats

import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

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

internal fun periodName(period: StatsPeriod): String =
    when (period) {
        is StatsPeriod.Month -> monthName(period.value.month)
        is StatsPeriod.Year -> period.key
    }
