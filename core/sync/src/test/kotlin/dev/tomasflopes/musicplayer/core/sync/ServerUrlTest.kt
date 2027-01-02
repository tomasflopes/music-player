package dev.tomasflopes.musicplayer.core.sync

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ServerUrlTest {
    @Test
    fun `addresses are normalised`() {
        val cases =
            mapOf(
                "  name.tailnet.ts.net:8443/ " to "https://name.tailnet.ts.net:8443",
                "HTTPS://server" to "https://server",
                "https://server/" to "https://server",
                "http://127.0.0.1:5000" to "http://127.0.0.1:5000",
                "http://localhost" to "http://localhost",
                "http://[::1]:5000" to "http://[::1]:5000",
            )
        cases.forEach { (input, expected) -> assertEquals(expected, ServerUrl.normalize(input), input) }
    }

    @Test
    fun `a page is https without a path`() {
        assertEquals("https://example.com", ServerUrl.normalizePage("example.com/"))
        assertNull(ServerUrl.normalizePage("http://localhost"))
        assertNull(ServerUrl.normalizePage("https://example.com/add"))
    }

    @Test
    fun `everything else is refused`() {
        val bad =
            listOf(
                "",
                "   ",
                "https://",
                "http://server",
                "ftp://server",
                "https://user@server",
                "https://server/path",
                "https://server//",
                "https://server?q=1",
                "https://server#f",
                "https://server:0",
                "https://server:70000",
                "https://server:abc",
                "https://server:",
                "https://:8443",
                "ht tp://server",
                "https://my server",
            )
        bad.forEach { assertNull(ServerUrl.normalize(it), it) }
    }
}
