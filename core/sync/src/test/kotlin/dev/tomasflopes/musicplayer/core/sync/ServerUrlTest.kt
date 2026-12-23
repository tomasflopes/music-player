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
                "HTTPS://mini" to "https://mini",
                "https://mini/" to "https://mini",
                "http://127.0.0.1:5000" to "http://127.0.0.1:5000",
                "http://localhost" to "http://localhost",
                "http://[::1]:5000" to "http://[::1]:5000",
            )
        cases.forEach { (input, expected) -> assertEquals(expected, ServerUrl.normalize(input), input) }
    }

    @Test
    fun `everything else is refused`() {
        val bad =
            listOf(
                "",
                "   ",
                "https://",
                "http://mini",
                "ftp://mini",
                "https://user@mini",
                "https://mini/path",
                "https://mini//",
                "https://mini?q=1",
                "https://mini#f",
                "https://mini:0",
                "https://mini:70000",
                "https://mini:abc",
                "https://mini:",
                "https://:8443",
                "ht tp://mini",
                "https://my mini",
            )
        bad.forEach { assertNull(ServerUrl.normalize(it), it) }
    }
}
