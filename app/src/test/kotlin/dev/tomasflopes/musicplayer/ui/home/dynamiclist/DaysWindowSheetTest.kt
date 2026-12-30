package dev.tomasflopes.musicplayer.ui.home.dynamiclist

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DaysWindowSheetTest {
    @Test
    fun `Apply is off while the custom field is empty`() {
        assertFalse(canApplyDays(""))
        assertFalse(canApplyDays("  "))
        assertTrue(canApplyDays("12"))
    }
}
