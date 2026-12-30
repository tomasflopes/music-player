package dev.tomasflopes.musicplayer.debug.labels

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.time.measureTime

class SongPickerTest {
    private val picker = SongPicker()
    private val own = { id: Long -> PickSong("song $id", "artist $id") }

    @Test
    fun `picks 60 different songs, the same ones for the same seed`() {
        val space = randomSpace(500)

        val first = picker.pick(space, 60, seed = 7, songOf = own)

        assertEquals(60, first.toSet().size)
        assertEquals(first, picker.pick(space, 60, seed = 7, songOf = own))
    }

    @Test
    fun `copies of one song count once`() {
        val copies = { id: Long -> PickSong("song ${id % 100}", "artist $id") }

        val picked = picker.pick(randomSpace(500), 60, seed = 1, songOf = copies)

        assertEquals(60, picked.map { it % 100 }.toSet().size)
    }

    @Test
    fun `at most two songs of one main artist when there are enough artists`() {
        val shared = { id: Long -> PickSong("song $id", "artist ${id % 40}") }

        val picked = picker.pick(randomSpace(500), 60, seed = 1, songOf = shared)

        assertTrue(
            picked
                .groupingBy { it % 40 }
                .eachCount()
                .values
                .all { it <= 2 },
        )
    }

    @Test
    fun `too few artists still fill the list`() {
        val one = { id: Long -> PickSong("song $id", "one artist") }

        assertEquals(60, picker.pick(randomSpace(200), 60, seed = 1, songOf = one).toSet().size)
    }

    @Test
    fun `with fewer than 60 songs every known one is taken`() {
        val known = { id: Long -> if (id <= 12) own(id) else null }

        val picked = picker.pick(randomSpace(20), 60, seed = 1, songOf = known)

        assertEquals((1L..12L).toList(), picked)
    }

    @Test
    fun `14000 songs, for the report`() {
        val space = randomSpace(14_000)
        var picked = emptyList<Long>()

        val took = measureTime { picked = picker.pick(space, 60, seed = 1, songOf = own) }

        println("picked 60 of 14000 in $took")
        assertEquals(60, picked.toSet().size)
    }
}
