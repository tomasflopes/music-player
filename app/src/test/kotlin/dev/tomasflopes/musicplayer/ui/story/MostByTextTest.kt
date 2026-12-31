package dev.tomasflopes.musicplayer.ui.story

import dev.tomasflopes.musicplayer.ui.story.pages.mostByText
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class MostByTextTest {
    @Test
    fun `names none, one, two or three artists`() {
        assertNull(mostByText(emptyList()))
        assertEquals("Most of them by Ana.", mostByText(listOf("Ana")))
        assertEquals("Most of them by Ana and Rui.", mostByText(listOf("Ana", "Rui")))
        assertEquals("Most of them by Ana, Rui and Zé.", mostByText(listOf("Ana", "Rui", "Zé")))
    }
}
