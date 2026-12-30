package dev.tomasflopes.musicplayer.ui.nowplaying

import androidx.compose.ui.unit.dp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CoverSizeTest {
    // Sheet heights are the screen's less the system bars.
    @Test
    fun `on a tall phone the cover takes the width less its margins`() {
        assertEquals(364.dp, coverSize(412.dp, 843.dp, fontScale = 1f))
    }

    @Test
    fun `on a small screen it shrinks until title, seek bar and transport fit`() {
        assertEquals(230.dp, coverSize(360.dp, 568.dp, fontScale = 1f))
    }

    @Test
    fun `large text shrinks it further`() {
        val small = coverSize(360.dp, 568.dp, fontScale = 1.5f)

        assertEquals(177.dp, small)
        assertTrue(coverSize(412.dp, 843.dp, fontScale = 1.5f) <= 364.dp)
    }

    @Test
    fun `it never takes more than 46 percent of the height`() {
        assertEquals(460.dp, coverSize(800.dp, 1_000.dp, fontScale = 1f))
    }
}
