package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.log.StartedBy
import dev.tomasflopes.musicplayer.core.taste.config.BurstRule
import dev.tomasflopes.musicplayer.core.taste.config.HeardConfig
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class HeardRuleTest {
    private val apart = 600_000L

    private fun row(
        song: Long,
        at: Long,
        listenedMs: Long,
        endedBy: EndedBy = EndedBy.SKIPPED,
        durationMs: Long = 200_000,
    ) = PlayEvent(SongId(song), at, listenedMs, durationMs, endedBy, PlaySource.ALBUM, StartedBy.NAV, false)

    private fun heard(
        vararg rows: PlayEvent,
        rule: HeardRule = HeardRule(),
    ) = rule.heard(rows.toList()).map { it.value }.toSet()

    @Test
    fun `30 seconds of listening is the line, however the play ended`() {
        EndedBy.entries.filter { it != EndedBy.COMPLETED }.forEach { ended ->
            assertEquals(emptySet<Long>(), heard(row(1, 0, 29_999, ended)))
            assertEquals(setOf(1L), heard(row(1, 0, 30_000, ended)))
        }
    }

    @Test
    fun `a completed play of a song shorter than that is enough`() {
        assertEquals(setOf(1L), heard(row(1, 0, 20_000, EndedBy.COMPLETED, durationMs = 20_000)))
        // The classifier also calls a play past 80 percent completed.
        assertEquals(setOf(1L), heard(row(1, 0, 18_000, durationMs = 20_000)))
    }

    @Test
    fun `a long song that ended with little listening is not heard by completing`() {
        assertEquals(emptySet<Long>(), heard(row(1, 0, 5_000, EndedBy.COMPLETED)))
    }

    @Test
    fun `a completed row with an unknown duration is enough`() {
        assertEquals(setOf(1L), heard(row(1, 0, 0, EndedBy.COMPLETED, durationMs = 0)))
    }

    @Test
    fun `a short song skipped once is not heard`() {
        assertEquals(emptySet<Long>(), heard(row(1, 0, 2_000, durationMs = 20_000)))
    }

    @Test
    fun `two separate skips are enough`() {
        assertEquals(setOf(1L), heard(row(1, 0, 2_000), row(1, apart, 20_000)))
    }

    @Test
    fun `a skip inside a burst does not add to a skip outside one`() {
        val burst = arrayOf(row(1, 0, 2_000), row(2, 2_000, 2_000), row(3, 4_000, 2_000))

        assertEquals(emptySet<Long>(), heard(*burst, row(1, apart, 2_000)))
    }

    @Test
    fun `a whole burst counts for nothing, even with the same song twice`() {
        val rows = (0L..5L).map { row(1 + it % 2, it * 2_000, 2_000) }

        assertEquals(emptySet<Long>(), heard(*rows.toTypedArray()))
    }

    @Test
    fun `the burst rule is the taste config's`() {
        val rule = HeardRule(tasteConfig = TasteConfig(burst = BurstRule(minSkips = 2)))

        assertEquals(emptySet<Long>(), heard(row(1, 0, 2_000), row(1, 2_000, 2_000), rule = rule))
    }

    // There is no "burst row over 30 s" case: a burst is made of skips under 15 s (SignalWeights.earlySkipMs).

    @Test
    fun `a short row that did not end by a skip is neither a skip nor heard`() {
        assertEquals(emptySet<Long>(), heard(row(1, 0, 2_000, EndedBy.STOPPED), row(1, apart, 2_000, EndedBy.STOPPED)))
        assertEquals(emptySet<Long>(), heard(row(1, 0, 2_000, EndedBy.STOPPED), row(1, apart, 2_000)))
    }

    @Test
    fun `an empty log has heard nothing`() {
        assertEquals(emptySet<Long>(), heard())
    }

    @Test
    fun `each song is judged on its own rows`() {
        val rows =
            arrayOf(
                row(1, 0, 45_000),
                row(2, apart, 2_000),
                row(3, 2 * apart, 2_000),
                row(4, 3 * apart, 2_000),
                row(3, 4 * apart, 2_000),
            )

        assertEquals(setOf(1L, 3L), heard(*rows))
    }

    @Test
    fun `only rows from the given moment count`() {
        val rows = listOf(row(1, 0, 45_000), row(2, 0, 2_000), row(2, apart, 2_000), row(3, apart, 45_000))

        assertEquals(setOf(SongId(3)), HeardRule().heard(rows, sinceEpochMs = apart))
    }

    @Test
    fun `the numbers come from the config`() {
        val rule = HeardRule(HeardConfig(minListenedMs = 10_000, minSkips = 3))

        assertEquals(setOf(1L), heard(row(1, 0, 10_000), rule = rule))
        assertEquals(emptySet<Long>(), heard(row(1, 0, 2_000), row(1, apart, 2_000), rule = rule))
    }

    @Test
    fun `the config refuses nonsense`() {
        assertThrows(IllegalArgumentException::class.java) { HeardConfig(minListenedMs = 0) }
        assertThrows(IllegalArgumentException::class.java) { HeardConfig(minSkips = 0) }
    }
}
