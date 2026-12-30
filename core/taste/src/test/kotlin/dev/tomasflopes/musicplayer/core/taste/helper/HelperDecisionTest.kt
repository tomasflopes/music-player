package dev.tomasflopes.musicplayer.core.taste.helper

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.log.StartedBy
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class HelperDecisionTest {
    private val decision = HelperDecision()

    private fun row(
        at: Long,
        listened: Long = 3_000,
        endedBy: EndedBy = EndedBy.SKIPPED,
    ) = PlayEvent(SongId(at), at, listened, 200_000, endedBy, PlaySource.SHUFFLE_ALL, StartedBy.NAV, true)

    private fun skips(
        count: Int,
        from: Long = 1_000_000,
        apart: Long = 4_000,
    ) = List(count) { row(from + it * apart) }

    private fun decide(
        rows: List<PlayEvent>,
        nowMs: Long = (rows.lastOrNull()?.startedAtEpochMs ?: 0) + 3_000,
        handledUntilMs: Long = Long.MIN_VALUE,
        closesToday: Int = 0,
    ) = decision.decide(rows, nowMs, handledUntilMs, closesToday)

    @Test
    fun `three quick skips in a row show the card`() = assertTrue(decide(skips(3)).show)

    @Test
    fun `two are not a burst, and an empty log is none`() {
        assertFalse(decide(skips(2)).show)
        assertFalse(decide(emptyList()).show)
    }

    @Test
    fun `slow skips are not a burst`() {
        assertFalse(decide(List(3) { row(1_000_000L + it * 40_000, listened = 30_000) }).show)
    }

    @Test
    fun `quick skips far apart are separate occasions`() = assertFalse(decide(skips(3, apart = 90_000)).show)

    @Test
    fun `a song that played on ends the run`() {
        val rows = skips(3) + row(1_020_000, listened = 200_000, endedBy = EndedBy.COMPLETED)

        assertFalse(decide(rows).show)
    }

    @Test
    fun `an old burst is over`() = assertFalse(decide(skips(3), nowMs = 2_000_000).show)

    @Test
    fun `a burst is offered once, however long it grows`() {
        val first = decide(skips(3))

        val fourth = decide(skips(4), handledUntilMs = first.handledUntilMs)
        val cut = decide(skips(6).drop(3), handledUntilMs = fourth.handledUntilMs)

        assertFalse(fourth.show)
        assertFalse(cut.copy(show = decide(skips(5).drop(2), handledUntilMs = fourth.handledUntilMs).show).show)
    }

    @Test
    fun `the next burst is offered again`() {
        val first = decide(skips(3))
        val rows = skips(3) + row(1_020_000, listened = 60_000) + skips(3, from = 1_100_000)

        assertTrue(decide(rows, handledUntilMs = first.handledUntilMs).show)
    }

    @Test
    fun `two closes today keep it away, one does not`() {
        assertTrue(decide(skips(3), closesToday = 1).show)
        assertFalse(decide(skips(3), closesToday = 2).show)
    }
}
