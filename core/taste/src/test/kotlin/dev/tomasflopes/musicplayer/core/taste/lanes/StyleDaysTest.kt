package dev.tomasflopes.musicplayer.core.taste.lanes

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StyleDaysTest {
    private val eight = (11..18).toList()

    @Test
    fun `four a day, all eight over the two days of a cycle, whatever the input order`() {
        for (first in 20_000L..20_060L step 2) {
            val a = stylesOfDay(eight, first)
            val b = stylesOfDay(eight.reversed(), first + 1)
            assertEquals(4, a.size)
            assertEquals(eight, (a + b).sorted())
        }
    }

    @Test
    fun `the order changes from cycle to cycle`() {
        val days = (20_000L..20_060L step 2).map { stylesOfDay(eight, it).toSet() }

        assertTrue(days.toSet().size > 3)
    }

    @Test
    fun `an odd number gives the first day one more, four or fewer show daily`() {
        assertEquals(4, stylesOfDay(eight.take(7), 20_000).size)
        assertEquals(3, stylesOfDay(eight.take(7), 20_001).size)
        assertEquals(eight.take(4), stylesOfDay(eight.take(4), 20_000).sorted())
        assertEquals(eight.take(4), stylesOfDay(eight.take(4), 20_001).sorted())
        assertEquals(emptyList<Int>(), stylesOfDay(emptyList(), 20_000))
    }
}
