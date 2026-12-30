package dev.tomasflopes.musicplayer.ui.components

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PlayShuffleButtonsTest {
    @Test
    fun `two buttons sit side by side while the wider one fits in a half`() {
        assertEquals(true, fitsInEqualShares(listOf(100, 156), width = 320, gap = 8))
    }

    @Test
    fun `they stack when one label would wrap in its half, even if both widths add up to less than the row`() {
        assertEquals(false, fitsInEqualShares(listOf(100, 170), width = 320, gap = 8))
    }
}
