package dev.tomasflopes.musicplayer.ui.story

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.taste.stats.DayListened
import dev.tomasflopes.musicplayer.core.taste.stats.NewDiscoveries
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodStats
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import dev.tomasflopes.musicplayer.ui.stats.ComebackData
import dev.tomasflopes.musicplayer.ui.stats.RankedArtist
import dev.tomasflopes.musicplayer.ui.stats.WrappedData
import dev.tomasflopes.musicplayer.ui.story.pages.MinutesPage
import dev.tomasflopes.musicplayer.ui.story.pages.OpeningPage
import dev.tomasflopes.musicplayer.ui.story.pages.outerRadius
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.cos
import kotlin.math.sin

class StoryRulesTest {
    private val november = StatsPeriod.Month(YearMonth.of(2026, 11))

    private fun data(listenedMs: Long) =
        WrappedData(
            PeriodStats.empty(november).copy(totalPlays = 1, listenedMs = listenedMs),
            emptyList(),
            emptyList(),
            emptyList(),
            emptyList(),
            emptyList(),
            null,
        )

    @Test
    fun `a page without content is left out, and its segment with it`() {
        val pages = listOf(OpeningPage(), MinutesPage())

        assertEquals(2, pages.count { it.hasContent(data(60_000)) })
        assertEquals(listOf("opening"), pages.filter { it.hasContent(data(59_999)) }.map { it.id })
    }

    @Test
    fun `the left third goes back and the rest forward, never past an end`() {
        assertEquals(1, pageAfterTap(x = 99f, width = 300f, page = 2, count = 6))
        assertEquals(3, pageAfterTap(x = 100f, width = 300f, page = 2, count = 6))
        assertEquals(0, pageAfterTap(x = 0f, width = 300f, page = 0, count = 6))
        assertEquals(5, pageAfterTap(x = 299f, width = 300f, page = 5, count = 6))
    }

    @Test
    fun ordinals() {
        val days = listOf(1, 2, 3, 4, 11, 12, 13, 21, 22, 23, 31)
        val expected = listOf("1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "21st", "22nd", "23rd", "31st")

        assertEquals(expected, days.map(::ordinal))
    }

    @Test
    fun `the opening line starts at the period's first day, or the log's`() {
        val start = "Everything you played, "

        assertEquals(start + "from the 1st to the 30th.", openingLine(november, LocalDate.of(2026, 11, 1)))
        assertEquals(start + "from the 15th to the 30th.", openingLine(november, LocalDate.of(2026, 11, 15)))
        assertEquals(
            start + "from 1 January to 31 December.",
            openingLine(StatsPeriod.Year(2027), LocalDate.of(2027, 1, 1)),
        )
        assertEquals(
            start + "from 15 November to 31 December.",
            openingLine(StatsPeriod.Year(2026), LocalDate.of(2026, 11, 15)),
        )
    }

    @Test
    fun `the duration sentence`() {
        fun sentence(minutes: Long) = durationSentence(minutes * 60_000)

        assertNull(sentence(59))
        assertEquals("That is 1 hour of music.", sentence(60))
        assertEquals("That is 1 hour and 1 minute of music.", sentence(61))
        assertEquals("That is 18 hours and 22 minutes of music.", sentence(18 * 60 + 22))
        assertEquals("That is 47 hours and 59 minutes of music.", sentence(48 * 60 - 1))
        assertEquals("That is 2 days of music.", sentence(48 * 60))
        assertEquals("That is 4 days and 3 hours of music.", sentence(99 * 60 + 30))
        assertEquals("That is 3 days and 1 hour of music.", sentence(73 * 60))
    }

    @Test
    fun `the last page holds what the period has`() {
        val comeback = ComebackData(RankedArtist(ArtistId(1), "Artist", 16), previousPlays = 3)
        val found = data(0).let { it.copy(stats = it.stats.copy(newDiscoveries = NewDiscoveries(48, emptyList()))) }

        assertEquals(Closing.BOTH, closingOf(found.copy(comeback = comeback)))
        assertEquals(Closing.NEW_SONGS, closingOf(found))
        assertEquals(Closing.COMEBACK, closingOf(data(0).copy(comeback = comeback)))
        assertEquals(Closing.FAREWELL, closingOf(data(0)))
        assertEquals(Closing.FAREWELL, closingOf(found.copy(stats = found.stats.copy(logStartsHere = true))))
    }

    @Test
    fun `the clock's centre keeps to the side away from the peak`() {
        assertEquals(listOf(false, false, true, true), listOf(0, 11, 12, 23).map(::clockOnRight))
    }

    @Test
    fun `the peak wedge stays inside the page at every hour`() {
        val size = Size(360f, 300f)
        (0..23).forEach { hour ->
            val centre = Offset(if (clockOnRight(hour)) 313f else 47f, 150f)
            val radius = outerRadius(hour, centre, size, most = 300f, room = 20f)
            listOf(hour * 15.0, (hour + 1) * 15.0).map(Math::toRadians).forEach { angle ->
                val x = centre.x + radius * sin(angle).toFloat()
                val y = centre.y - radius * cos(angle).toFloat()
                assertTrue(x in 19.9f..340.1f && y in 19.9f..280.1f, "hour $hour at $x,$y")
            }
        }
    }

    @Test
    fun `the hour and the longest day in words`() {
        assertEquals("47 plays between 23:00 and 00:00.", hourSentence(47, 23))
        val day = DayListened(LocalDate.of(2026, 11, 14), 81 * 60_000L)
        assertEquals("Longest day: Saturday 14, 81 minutes.", longestDayText(november, day))
        assertEquals("Longest day: 14 November, 81 minutes.", longestDayText(StatsPeriod.Year(2026), day))
    }
}
