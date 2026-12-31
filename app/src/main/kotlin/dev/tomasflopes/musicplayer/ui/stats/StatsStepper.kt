package dev.tomasflopes.musicplayer.ui.stats

import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import java.time.Month
import java.time.YearMonth

object StatsStepper {
    fun older(
        period: StatsPeriod,
        periods: List<StatsPeriod>,
    ): StatsPeriod? = periods.firstOrNull { it.key < period.key }

    fun newer(
        period: StatsPeriod,
        periods: List<StatsPeriod>,
    ): StatsPeriod? = periods.lastOrNull { it.key > period.key }

    fun monthOf(
        year: Int,
        current: YearMonth,
        bars: List<Long>?,
    ): StatsPeriod.Month {
        if (year == current.year) return StatsPeriod.Month(current)
        val last = bars?.indexOfLast { it > 0 }?.takeIf { it >= 0 }
        return StatsPeriod.Month(YearMonth.of(year, last?.plus(1) ?: Month.DECEMBER.value))
    }
}
