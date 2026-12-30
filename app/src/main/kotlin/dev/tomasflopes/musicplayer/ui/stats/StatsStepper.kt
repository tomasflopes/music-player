package dev.tomasflopes.musicplayer.ui.stats

import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import java.time.Month
import java.time.YearMonth

/** Where the Stats header can go. Periods are newest first and all of one kind. */
object StatsStepper {
    fun older(
        period: StatsPeriod,
        periods: List<StatsPeriod>,
    ): StatsPeriod? = periods.firstOrNull { it.key < period.key }

    fun newer(
        period: StatsPeriod,
        periods: List<StatsPeriod>,
    ): StatsPeriod? = periods.lastOrNull { it.key > period.key }

    /**
     * The month to show when leaving [year]: the current one for the current year, else that year's last month
     * with data, read from the year's [bars] (null while they are not loaded).
     */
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
