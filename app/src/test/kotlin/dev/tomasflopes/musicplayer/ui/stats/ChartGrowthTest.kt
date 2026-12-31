package dev.tomasflopes.musicplayer.ui.stats

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ChartGrowthTest {
    @Test
    fun `grows once per opened period`() {
        val growth = ChartGrowth()
        growth.opened("2026-12")
        assertTrue(growth.claim("2026-12"))
        growth.opened("2026-12")
        assertFalse(growth.claim("2026-12"))
        growth.opened("2026-11")
        growth.opened("2026-12")
        assertTrue(growth.claim("2026-12"))
    }
}
