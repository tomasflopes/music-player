package dev.tomasflopes.musicplayer.core.sync

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ConfirmationKeyTest {
    @Test
    fun `the same manifest in two folders gives two keys, each for its own folder`() {
        val a = ConfirmationKey.of("tree:A", "\"etag\"")
        val b = ConfirmationKey.of("tree:B", "\"etag\"")

        assertNotEquals(a, b)
        assertTrue(ConfirmationKey.isFor(a, "tree:A"))
        assertFalse(ConfirmationKey.isFor(a, "tree:B"))
        assertFalse(ConfirmationKey.isFor(a, null))
    }

    @Test
    fun `a folder whose uri starts like another's is not that folder`() {
        assertFalse(ConfirmationKey.isFor(ConfirmationKey.of("tree:Music2", "e"), "tree:Music"))
    }

    @Test
    fun `a key saved without a folder matches none`() {
        listOf("\"etag\"", "generated:12").forEach {
            assertFalse(ConfirmationKey.isFor(it, "tree:A"))
            assertFalse(ConfirmationKey.isFor(it, null))
        }
    }
}
