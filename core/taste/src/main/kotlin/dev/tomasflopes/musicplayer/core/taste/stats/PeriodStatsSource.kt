package dev.tomasflopes.musicplayer.core.taste.stats

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.ports.PlayHistoryReader
import dev.tomasflopes.musicplayer.core.model.stats.ListeningAggregates
import dev.tomasflopes.musicplayer.core.model.stats.SongPlays
import dev.tomasflopes.musicplayer.core.taste.config.StatsConfig
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import java.time.Clock
import java.util.concurrent.ConcurrentHashMap

/** The periods that can be shown, newest first, the current one first. */
data class Periods(
    val months: List<StatsPeriod>,
    val years: List<StatsPeriod>,
)

/**
 * The stats of a period, computed on demand off the main thread (ADR 0088, in the spirit of ADR 0023). A closed
 * period can never change, so it is computed once and kept in memory for the life of the process. The current
 * period, and one that ended less than [StatsConfig.closedAfterMs] ago, is computed again whenever the log changes.
 * Nothing is stored. If one period measures slow on the phone, the next step is a stats cache table.
 */
class PeriodStatsSource(
    private val computer: StatsComputer,
    private val history: PlayHistoryReader,
    private val aggregates: ListeningAggregates,
    private val calendar: PeriodCalendar,
    private val clock: Clock,
    private val config: StatsConfig,
    private val dispatcher: CoroutineDispatcher,
) {
    companion object {
        /** How many songs "Play your top songs" takes. */
        const val TOP_PLAYED = 50
    }

    private val closed = ConcurrentHashMap<StatsPeriod, PeriodStats>()

    fun currentMonth(): StatsPeriod.Month = calendar.containing(PeriodKind.MONTH, clock.millis()) as StatsPeriod.Month

    /** The months and years there are while [current] is the current month (ADR 0170). */
    suspend fun periods(current: StatsPeriod.Month): Periods {
        val atMs = calendar.range(current).startEpochMs
        val earliest = aggregates.earliestPlayAt()
        return Periods(
            months = listOf(current) + calendar.pastMonths(earliest, atMs),
            years = calendar.years(earliest, atMs).ifEmpty { listOf(StatsPeriod.Year(current.value.year)) },
        )
    }

    /** How long until the next local day starts. */
    fun millisToNextDay(): Long = calendar.nextDayStart(clock.millis()) - clock.millis()

    /** True once no row can still arrive for [period]. */
    fun isClosed(period: StatsPeriod): Boolean = calendar.isClosed(period, clock.millis(), config.closedAfterMs)

    /** The period's most played songs, best first, at most [limit]. */
    suspend fun topSongs(
        period: StatsPeriod,
        limit: Int = TOP_PLAYED,
    ): List<SongPlays> = aggregates.songPlays(calendar.range(period), limit)

    /** One artist's songs in the period, best first. */
    suspend fun artistSongs(
        period: StatsPeriod,
        artistId: ArtistId,
    ): List<SongPlays> = aggregates.artistSongPlays(calendar.range(period), artistId, ListeningAggregates.ALL)

    /** [periods] again whenever the log changes, so a first play shows up without a restart. */
    fun observePeriods(current: StatsPeriod.Month): Flow<Periods> =
        history
            .observeCount()
            .distinctUntilChanged()
            .map { periods(current) }
            .flowOn(dispatcher)

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(period: StatsPeriod): Flow<PeriodStats> =
        if (isClosed(period)) {
            flow {
                emit(closed[period] ?: computer.compute(period, clock.millis()).also { closed[period] = it })
            }.flowOn(dispatcher)
        } else {
            history
                .observeCount()
                .distinctUntilChanged()
                .mapLatest { computer.compute(period, clock.millis()) }
                .flowOn(dispatcher)
        }
}
