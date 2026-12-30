package dev.tomasflopes.musicplayer.ui

import dev.tomasflopes.musicplayer.ui.components.breaksAWord
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WholeWordsTest {
    @Test
    fun `a line that ends inside a word breaks it`() {
        assertTrue(breaksAWord("Recently added", listOf(7, 14)))
    }

    @Test
    fun `lines that end between words do not`() {
        assertFalse(breaksAWord("Recently added", listOf(9, 14)))
        assertFalse(breaksAWord("Top-up", listOf(4, 6)))
    }
}
