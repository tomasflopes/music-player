package dev.tomasflopes.musicplayer.ui.story

import dev.tomasflopes.musicplayer.core.taste.stats.PeriodStats
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import dev.tomasflopes.musicplayer.ui.stats.WrappedData
import dev.tomasflopes.musicplayer.ui.story.pages.MinutesPage
import dev.tomasflopes.musicplayer.ui.story.pages.OpeningPage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.YearMonth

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
}
