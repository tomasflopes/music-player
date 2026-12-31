package dev.tomasflopes.musicplayer.core.taste.stats

import dev.tomasflopes.musicplayer.core.model.stats.ListeningAggregates
import dev.tomasflopes.musicplayer.core.model.stats.TimeRange
import dev.tomasflopes.musicplayer.core.taste.config.StatsConfig
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Builds the [PeriodStats] of one period from the aggregate queries (ADR 0088). A period with no plays stops after
 * the first query, so an empty month costs one read. Rows are read for one rule only: most skipped.
 */
class StatsComputer(
    private val aggregates: ListeningAggregates,
    private val zone: ZoneId,
    private val config: StatsConfig,
    private val mostSkipped: MostSkipped,
    private val comebackArtist: ComebackArtist,
) {
    private companion object {
        const val NEW_ARTISTS = 3
    }

    /** [nowEpochMs] inside the period compares it with the same stretch of the one before; else with all of it. */
    suspend fun compute(
        period: StatsPeriod,
        nowEpochMs: Long = Long.MAX_VALUE,
    ): PeriodStats {
        val range = period.range(zone)
        val clock = ListeningClock.from(aggregates.playsPerBucket(range), zone)
        if (clock.total == 0) return PeriodStats.empty(period)
        val all = ListeningAggregates.ALL
        val artists = aggregates.artistPlays(range, config.topSize)
        val days = PeriodTimeline.days(aggregates.listenedPerBucket(range), zone)
        val logStart = aggregates.earliestPlayAt()?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
        val logStartsHere = logStart != null && logStart >= period.firstDay
        return PeriodStats(
            period = period,
            totalPlays = clock.total,
            topSongs = aggregates.songPlays(range, config.topSize),
            topArtists = artists,
            topAlbums = aggregates.albumPlays(range, config.topSize),
            listenedMs = aggregates.listenedMs(range),
            newDiscoveries =
                NewDiscoveries(
                    aggregates.firstPlayCount(range),
                    aggregates.firstPlayArtists(range, NEW_ARTISTS),
                ),
            mostSkipped = mostSkipped.of(aggregates.playsInOrder(range)),
            clock = clock,
            comeback =
                comebackArtist.of(
                    current = aggregates.artistPlays(range, all),
                    previous = aggregates.artistPlays(period.previous().range(zone), all),
                ),
            bars = PeriodTimeline.bars(period, days),
            longestDay = PeriodTimeline.longestDay(days),
            previousListenedMs = previousListenedMs(period, logStart, nowEpochMs),
            logStartsHere = logStartsHere,
            firstDay = if (logStartsHere) checkNotNull(logStart) else period.firstDay,
            topArtistSongs =
                artists
                    .firstOrNull()
                    ?.let { aggregates.artistSongPlays(range, it.artistId, all) }
                    .orEmpty(),
        )
    }

    /** Null when the log starts after the first day of the period before: half a month makes any rise huge. */
    private suspend fun previousListenedMs(
        period: StatsPeriod,
        logStart: LocalDate?,
        nowEpochMs: Long,
    ): Long? {
        val before = period.previous()
        if (logStart == null || logStart > before.firstDay) return null
        val whole = before.range(zone)
        val end =
            if (nowEpochMs >= period.range(zone).endEpochMs) {
                whole.endEpochMs
            } else {
                val now = Instant.ofEpochMilli(nowEpochMs).atZone(zone).toLocalDateTime()
                PeriodTimeline.sameStretchEnd(period, now, zone)
            }
        // At the very start of a period the stretch is empty, and a range must not be.
        return if (end > whole.startEpochMs) aggregates.listenedMs(TimeRange(whole.startEpochMs, end)) else 0L
    }
}
