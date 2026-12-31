package dev.tomasflopes.musicplayer.core.taste.stats

import dev.tomasflopes.musicplayer.core.model.stats.TimeRange
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

class PeriodCalendar(
    private val zone: ZoneId,
) {
    fun containing(
        kind: PeriodKind,
        atEpochMs: Long,
    ): StatsPeriod {
        val local = Instant.ofEpochMilli(atEpochMs).atZone(zone)
        return when (kind) {
            PeriodKind.MONTH -> StatsPeriod.Month(YearMonth.from(local))
            PeriodKind.YEAR -> StatsPeriod.Year(local.year)
        }
    }

    fun pastMonths(
        earliestPlayAtEpochMs: Long?,
        nowEpochMs: Long,
    ): List<StatsPeriod> {
        if (earliestPlayAtEpochMs == null) return emptyList()
        val first = YearMonth.from(Instant.ofEpochMilli(earliestPlayAtEpochMs).atZone(zone))
        val months = mutableListOf<StatsPeriod>()
        var month = YearMonth.from(Instant.ofEpochMilli(nowEpochMs).atZone(zone)).minusMonths(1)
        while (!month.isBefore(first)) {
            months += StatsPeriod.Month(month)
            month = month.minusMonths(1)
        }
        return months
    }

    fun years(
        earliestPlayAtEpochMs: Long?,
        nowEpochMs: Long,
    ): List<StatsPeriod> {
        if (earliestPlayAtEpochMs == null) return emptyList()
        val first = Instant.ofEpochMilli(earliestPlayAtEpochMs).atZone(zone).year
        val last = Instant.ofEpochMilli(nowEpochMs).atZone(zone).year
        return (last downTo first).map { StatsPeriod.Year(it) }
    }

    fun nextDayStart(atEpochMs: Long): Long =
        Instant
            .ofEpochMilli(atEpochMs)
            .atZone(zone)
            .toLocalDate()
            .plusDays(1)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()

    fun range(period: StatsPeriod): TimeRange = period.range(zone)

    fun isClosed(
        period: StatsPeriod,
        nowEpochMs: Long,
        graceMs: Long,
    ): Boolean = nowEpochMs >= period.range(zone).endEpochMs + graceMs
}
