package dev.tomasflopes.musicplayer.core.analysis

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

/** Version 2 is invented: only version 1 exists. */
class ActiveVersionRuleTest {
    private val rule = ActiveVersionRule()

    private fun active(
        vararg coverage: Pair<Set<Int>, Int>,
        readable: Set<Int> = setOf(1, 2),
        library: Int = 100,
    ) = rule.active(readable, coverage.map { CoverageGroup(it.first, it.second) }, library)

    @Test
    fun `with only version 1 it is version 1`() {
        assertEquals(1, active(setOf(1) to 50, readable = setOf(1)))
        assertEquals(1, active(readable = setOf(1)))
    }

    @Test
    fun `version 2 takes over once at most 2 percent are left behind`() {
        assertEquals(1, active(setOf(1) to 100))
        assertEquals(1, active(setOf(1, 2) to 97, setOf(1) to 3))
        assertEquals(2, active(setOf(1, 2) to 98, setOf(1) to 2))
        assertEquals(2, active(setOf(1, 2) to 100))
    }

    @Test
    fun `a fresh install starts with the newest`() {
        assertEquals(2, active())
        assertEquals(2, active(library = 0))
    }

    @Test
    fun `songs without any profile don't block the switch and new ones don't undo it`() {
        assertEquals(2, active(setOf(1, 2) to 60, library = 100))
        assertEquals(2, active(setOf(2) to 98, library = 500))
    }

    @Test
    fun `version 2 alone covers a song as well`() {
        assertEquals(2, active(setOf(2) to 99, setOf(1) to 1))
    }

    @Test
    fun `a version this build can't read is ignored`() {
        assertEquals(1, active(setOf(1, 3) to 100, readable = setOf(1)))
        assertEquals(2, active(setOf(1, 2) to 100, setOf(3) to 40))
    }

    @Test
    fun `a switch is not undone by songs that only have the old version`() {
        val coverage = listOf(CoverageGroup(setOf(1), 30), CoverageGroup(setOf(2), 70))

        assertEquals(1, rule.active(setOf(1, 2), coverage, 100))
        assertEquals(2, rule.active(setOf(1, 2), coverage, 100, floor = 2))
    }

    @Test
    fun `the phone writes the newest readable version`() {
        assertThrows(IllegalArgumentException::class.java) { ProfilerVersions(setOf(1, 2), own = 1) }
    }
}
