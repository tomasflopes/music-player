package dev.tomasflopes.musicplayer.ui.stats

import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodStats
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import dev.tomasflopes.musicplayer.fakes.testSong
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.YearMonth

class StatsRulesTest {
    private fun month(
        year: Int,
        month: Int,
    ) = StatsPeriod.Month(YearMonth.of(year, month))

    @Test
    fun `the stepper stops at the first period with data and at the current one`() {
        val periods = listOf(month(2027, 1), month(2026, 12), month(2026, 11))

        assertEquals(month(2026, 12), StatsStepper.older(month(2027, 1), periods))
        assertNull(StatsStepper.newer(month(2027, 1), periods))
        assertEquals(month(2026, 12), StatsStepper.newer(month(2026, 11), periods))
        assertNull(StatsStepper.older(month(2026, 11), periods))
    }

    @Test
    fun `names are English and carry the year only when it is not this one`() {
        assertEquals("December", periodName(month(2026, 12), 2026))
        assertEquals("December 2026", periodName(month(2026, 12), 2027))
        assertEquals("2026", periodName(StatsPeriod.Year(2026), 2026))
    }

    @Test
    fun `numbers and durations`() {
        assertEquals("1,284", numberText(1284))
        assertEquals("24 min", durationShort(24 * 60_000L))
        assertEquals("21 h 24 min", durationShort((21 * 60 + 24) * 60_000L))
        assertEquals("1 play", countText(1, "play"))
        assertEquals("7 skips", countText(7, "skip"))
    }

    @Test
    fun `the comparison names the period before`() {
        val minute = 60_000L
        assertEquals("+182 on November", comparisonText(282 * minute, 100 * minute, month(2026, 12)))
        assertEquals("-40 on November", comparisonText(60 * minute, 100 * minute, month(2026, 12)))
        assertEquals("Same as November", comparisonText(100 * minute + 1, 100 * minute, month(2026, 12)))
        assertEquals("+1 on 2026", comparisonText(minute, 0, StatsPeriod.Year(2027)))
        assertNull(comparisonText(minute, null, month(2026, 12)))
    }

    @Test
    fun `since names the period before`() {
        assertEquals("since November", sinceText(month(2026, 12)))
        assertEquals("since December", sinceText(month(2027, 1)))
        assertEquals("since 2026", sinceText(StatsPeriod.Year(2027)))
    }

    @Test
    fun `a year is busiest in a month`() {
        val year = PeriodStats.empty(StatsPeriod.Year(2027)).copy(bars = listOf(0L, 0, 5, 5, 0, 0, 0, 0, 0, 0, 0, 0))

        assertEquals("Busiest in March.", busiestText(year))
    }

    private fun ranked(
        id: Long,
        count: Int,
        album: Long?,
        cover: Boolean = true,
    ) = RankedSong(testSong(id).copy(albumId = album?.let(::AlbumId), hasCover = cover), count)

    @Test
    fun `an artist's picture is from the album with the most plays`() {
        val songs = listOf(ranked(1, 5, 1), ranked(2, 3, 2), ranked(3, 3, 2))

        assertEquals(2L, artistCoverSong(songs)?.id?.value)
    }

    @Test
    fun `a tie goes to the higher-ranked song, and a song without album stands alone`() {
        assertEquals(1L, artistCoverSong(listOf(ranked(1, 4, null), ranked(2, 2, 7), ranked(3, 2, 7)))?.id?.value)
    }

    @Test
    fun `without a cover the next album gives it, and with none the first song`() {
        assertEquals(2L, artistCoverSong(listOf(ranked(1, 5, 1, cover = false), ranked(2, 1, 2)))?.id?.value)
        assertEquals(1L, artistCoverSong(listOf(ranked(1, 5, 1, false), ranked(2, 1, 2, false)))?.id?.value)
        assertNull(artistCoverSong(emptyList()))
    }
}
