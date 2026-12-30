package dev.tomasflopes.musicplayer.debug.labels

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LabelSessionTest {
    private val session = testSession()

    @Test
    fun `next needs both ratings`() {
        assertEquals(0, session.next().cursor)
        assertEquals(0, session.rateEnergy(2, 1).next().cursor)
        assertEquals(
            1,
            session
                .rateEnergy(2, 1)
                .rateMood(4, 2)
                .next()
                .cursor,
        )
    }

    @Test
    fun `back and correct`() {
        val answered = session.rateEnergy(2, 1).rateMood(4, 2).next()

        val corrected = answered.back().rateMood(1, 3)

        assertEquals(1, corrected.items[0].mood)
        assertEquals(2, corrected.items[0].energy)
        assertEquals(3, corrected.items[0].answeredAtMs)
        assertEquals(0, session.back().cursor)
    }

    @Test
    fun `skip moves on without ratings and a later rating takes it back`() {
        val skipped = session.rateEnergy(2, 1).skip(2)

        assertEquals(1, skipped.cursor)
        assertTrue(skipped.items[0].skipped && skipped.items[0].energy == null)
        assertTrue(
            !skipped
                .back()
                .rateEnergy(5, 3)
                .items[0]
                .skipped,
        )
    }

    @Test
    fun `a rating outside 1 to 5 is refused`() {
        assertThrows(IllegalArgumentException::class.java) { session.rateEnergy(6, 1) }
    }
}
