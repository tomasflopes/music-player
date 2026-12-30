package dev.tomasflopes.musicplayer.core.taste.stats

import dev.tomasflopes.musicplayer.core.model.stats.TimeBucketListened
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Month
import java.time.MonthDay
import java.time.ZoneId

/** The local day with the most listening, and how much. */
data class DayListened(
    val date: LocalDate,
    val listenedMs: Long,
)

/** The listened time of one period laid over its local days (ADR 0166). */
object PeriodTimeline {
    private const val MONTHS = 12

    /** One value per day of a month, or per month of a year. */
    fun bars(
        period: StatsPeriod,
        days: Map<LocalDate, Long>,
    ): List<Long> =
        when (period) {
            is StatsPeriod.Month ->
                (1..period.value.lengthOfMonth()).map { days[period.value.atDay(it)] ?: 0L }
            is StatsPeriod.Year ->
                (1..MONTHS).map { month -> days.filterKeys { it.monthValue == month }.values.sum() }
        }

    /** A play belongs to the local day it started. */
    fun days(
        buckets: List<TimeBucketListened>,
        zone: ZoneId,
    ): Map<LocalDate, Long> =
        buckets
            .groupBy { Instant.ofEpochMilli(it.bucketStartEpochMs).atZone(zone).toLocalDate() }
            .mapValues { (_, day) -> day.sumOf { it.listenedMs } }

    /** The earliest day on a tie; null when nothing was listened. */
    fun longestDay(days: Map<LocalDate, Long>): DayListened? =
        days.entries
            .sortedBy { it.key }
            .maxByOrNull { it.value }
            ?.let { DayListened(it.key, it.value) }

    /**
     * Where the stretch of the period before ends, to match a period running at [now]: the same day number (or
     * date, for a year) and local time; the end of that month, or of 28 February, when there is no such day.
     */
    fun sameStretchEnd(
        period: StatsPeriod,
        now: LocalDateTime,
        zone: ZoneId,
    ): Long {
        val end =
            when (val before = period.previous()) {
                is StatsPeriod.Month ->
                    if (now.dayOfMonth > before.value.lengthOfMonth()) {
                        before.value
                            .plusMonths(1)
                            .atDay(1)
                            .atStartOfDay()
                    } else {
                        before.value.atDay(now.dayOfMonth).atTime(now.toLocalTime())
                    }
                is StatsPeriod.Year ->
                    if (MonthDay.from(now) == MonthDay.of(Month.FEBRUARY, 29)) {
                        LocalDate.of(before.value, Month.MARCH, 1).atStartOfDay()
                    } else {
                        now.withYear(before.value)
                    }
            }
        return end.atZone(zone).toInstant().toEpochMilli()
    }
}
