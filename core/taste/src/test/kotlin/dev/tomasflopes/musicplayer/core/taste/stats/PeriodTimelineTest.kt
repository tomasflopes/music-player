package dev.tomasflopes.musicplayer.core.taste.stats

import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.stats.ContractSong
import dev.tomasflopes.musicplayer.core.model.stats.InMemoryListeningAggregates
import dev.tomasflopes.musicplayer.core.model.stats.ListeningAggregatesContract.countedPlay
import dev.tomasflopes.musicplayer.core.taste.config.StatsConfig
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** Bars, longest day and comparison (ADR 0166). */
class PeriodTimelineTest {
    private val utc = ZoneId.of("UTC")
    private val lisbon = ZoneId.of("Europe/Lisbon")
    private val march = StatsPeriod.Month(YearMonth.of(2027, 3))

    private suspend fun stats(
        period: StatsPeriod,
        rows: List<PlayEvent>,
        zone: ZoneId = utc,
        now: String? = null,
    ) = StatsComputer(
        InMemoryListeningAggregates(listOf(ContractSong(1, 10, 100)), rows, countedPlay),
        zone,
        StatsConfig(),
        MostSkipped(TasteConfig(), StatsConfig()),
        ComebackArtist(StatsConfig()),
    ).compute(period, now?.let(::epoch) ?: Long.MAX_VALUE)

    private fun play(
        at: String,
        ms: Long = 60_000,
    ) = row(1, epoch(at), listenedMs = ms)

    @Test
    fun `bars have every day of the month, or every month of the year, and add up`() =
        runTest {
            listOf(2 to 28, 4 to 30, 3 to 31).forEach { (month, length) ->
                val period = StatsPeriod.Month(YearMonth.of(2027, month))
                val prefix = "2027-0$month"
                val stats = stats(period, listOf(play("$prefix-01T00:00:00Z"), play("$prefix-${length}T23:59:00Z")))

                assertEquals(length, stats.bars.size)
                assertEquals(60_000, stats.bars.first())
                assertEquals(60_000, stats.bars.last())
                assertEquals(stats.listenedMs, stats.bars.sum())
            }
            val rows = listOf(play("2027-01-01T00:00:00Z"), play("2027-12-31T23:00:00Z"))
            val year = stats(StatsPeriod.Year(2027), rows)
            assertEquals(12, year.bars.size)
            assertEquals(year.listenedMs, year.bars.sum())
        }

    @Test
    fun `both daylight saving days keep their plays in Lisbon`() =
        runTest {
            // 28 March 2027 lasts 23 hours and 31 October 2027 lasts 25.
            val springRows =
                listOf(play("2027-03-27T23:59:00Z"), play("2027-03-28T22:59:00Z"), play("2027-03-28T23:00:00Z"))
            val spring = stats(march, springRows, lisbon)
            assertEquals(listOf(60_000L, 60_000L, 60_000L), spring.bars.subList(26, 29))

            val october = StatsPeriod.Month(YearMonth.of(2027, 10))
            val autumnRows = listOf(play("2027-10-30T23:00:00Z"), play("2027-10-31T23:59:00Z"))
            val autumn = stats(october, autumnRows, lisbon)
            assertEquals(listOf(0L, 120_000L), autumn.bars.subList(29, 31))
        }

    @Test
    fun `the longest day is the earliest on a tie`() =
        runTest {
            val rows =
                listOf(
                    play("2027-03-20T10:00:00Z"),
                    play("2027-03-05T10:00:00Z"),
                    play("2027-03-01T10:00:00Z", 30_000),
                )

            assertEquals(DayListened(LocalDate.of(2027, 3, 5), 60_000), stats(march, rows).longestDay)
        }

    @Test
    fun `a running month is compared with the same stretch of the one before`() =
        runTest {
            val rows =
                listOf(
                    play("2027-10-01T00:00:00Z"),
                    play("2027-11-01T10:00:00Z", 40_000),
                    play("2027-11-10T14:59:00Z", 50_000),
                    play("2027-11-10T15:00:00Z"),
                    play("2027-12-01T10:00:00Z"),
                )
            val december = StatsPeriod.Month(YearMonth.of(2027, 12))

            assertEquals(90_000, stats(december, rows, now = "2027-12-10T15:00:00Z").previousListenedMs)
            assertEquals(150_000, stats(december, rows).previousListenedMs)
        }

    @Test
    fun `a day the month before does not have means all of it`() =
        runTest {
            val rows = listOf(play("2027-01-05T10:00:00Z"), play("2027-02-28T23:59:00Z"), play("2027-03-31T10:00:00Z"))

            assertEquals(60_000, stats(march, rows, now = "2027-03-31T12:00:00Z").previousListenedMs)
        }

    @Test
    fun `a running year is compared with the same date and time a year before`() =
        runTest {
            val rows =
                listOf(
                    play("2027-01-01T00:00:00Z"),
                    play("2027-02-28T23:59:00Z"),
                    play("2027-03-01T00:00:00Z"),
                    play("2028-01-02T10:00:00Z"),
                )
            val year = StatsPeriod.Year(2028)

            // 29 February becomes the end of 28 February.
            assertEquals(120_000, stats(year, rows, now = "2028-02-29T10:00:00Z").previousListenedMs)
            assertEquals(60_000, stats(year, rows, now = "2028-02-28T10:00:00Z").previousListenedMs)
            assertEquals(180_000, stats(year, rows).previousListenedMs)
        }

    @Test
    fun `no comparison when the log starts after the first day of the period before`() =
        runTest {
            val later = stats(march, listOf(play("2027-02-15T10:00:00Z"), play("2027-03-02T10:00:00Z")))
            assertNull(later.previousListenedMs)
            assertEquals(false, later.logStartsHere)
            assertEquals(LocalDate.of(2027, 3, 1), later.firstDay)

            val onTheFirst = stats(march, listOf(play("2027-02-01T23:00:00Z"), play("2027-03-02T10:00:00Z")))
            assertEquals(60_000, onTheFirst.previousListenedMs)

            val here = stats(march, listOf(play("2027-03-15T10:00:00Z")))
            assertNull(here.previousListenedMs)
            assertEquals(true, here.logStartsHere)
            assertEquals(LocalDate.of(2027, 3, 15), here.firstDay)
        }
}
