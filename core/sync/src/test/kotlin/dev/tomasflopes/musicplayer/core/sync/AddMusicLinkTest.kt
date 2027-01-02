package dev.tomasflopes.musicplayer.core.sync

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.net.URLDecoder

class AddMusicLinkTest {
    private val page = "https://example.com"

    private fun added(text: String): String {
        val url = checkNotNull(AddMusicLink.of(page, text))
        assertEquals("$page/?add=", url.substringBefore("=") + "=")
        return URLDecoder.decode(url.substringAfter("?add="), "UTF-8")
    }

    @Test
    fun `a link, accents and reserved characters arrive whole`() {
        val text = "Cançäo & #1\nhttps://example.org/watch?v=a+b&t=2#x"

        assertEquals(text, added(text))
        assertEquals("$page/?add=a%20b%26%23%0A%2B", AddMusicLink.of(page, "a b&#\n+"))
    }

    @Test
    fun `long text is cut to 500 characters`() {
        assertEquals("a".repeat(500), added("a".repeat(1000)))
    }

    @Test
    fun `the cut does not split a character in two`() {
        assertEquals("a".repeat(499), added("a".repeat(499) + "\uD83C\uDFB5"))
    }

    @Test
    fun `empty text opens an empty box`() {
        assertEquals("$page/?add=", AddMusicLink.of(page, ""))
    }

    @Test
    fun `a wanted song brings its artist, title, album and length`() {
        val song = WantedSong("A & B", "C", "D #1", 61)

        assertEquals(
            "$page/?add=A%20%26%20B%20-%20C&artist=A%20%26%20B&title=C&album=D%20%231&seconds=61",
            AddMusicLink.of(page, song),
        )
        assertNull(AddMusicLink.of(null, song))
    }

    @Test
    fun `without an address there is nothing to open`() {
        assertNull(AddMusicLink.of(null, "x"))
        assertNull(AddMusicLink.of("", "x"))
    }
}
