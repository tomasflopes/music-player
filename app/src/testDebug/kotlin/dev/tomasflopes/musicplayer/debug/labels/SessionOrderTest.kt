package dev.tomasflopes.musicplayer.debug.labels

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SessionOrderTest {
    private val songs = (1L..60L).toList()

    @Test
    fun `60 songs once, 10 of them again at least 15 items later`() {
        for (seed in 0L..200L) {
            val slots = SessionOrder.of(songs, seed)
            val repeats = slots.filter { it.repeat }

            assertEquals(70, slots.size)
            assertEquals(songs.toSet(), slots.filterNot { it.repeat }.map { it.songId }.toSet())
            assertEquals(10, repeats.map { it.songId }.toSet().size)
            for (repeat in repeats) {
                val first = slots.indexOfFirst { it.songId == repeat.songId && !it.repeat }
                assertTrue(slots.indexOf(repeat) - first >= 15, "seed $seed")
            }
        }
    }

    @Test
    fun `exactly 20 songs are kept aside and a repeat has the mark of its song`() {
        val slots = SessionOrder.of(songs, seed = 4)

        assertEquals(20, slots.count { it.test && !it.repeat })
        assertTrue(slots.groupBy { it.songId }.values.all { same -> same.map { it.test }.toSet().size == 1 })
    }

    @Test
    fun `the seed decides the order`() {
        assertEquals(SessionOrder.of(songs, 9), SessionOrder.of(songs, 9))
        assertNotEquals(SessionOrder.of(songs, 9), SessionOrder.of(songs, 10))
    }
}
