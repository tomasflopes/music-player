package dev.tomasflopes.musicplayer.ui.onboarding

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class FolderPromptScreenTest {
    @Test
    fun `the access line shows only when audio access was refused`() {
        assertEquals("Music Player can't see your songs without access to audio.", accessLine(refused = true))
        assertNull(accessLine(refused = false))
    }
}
