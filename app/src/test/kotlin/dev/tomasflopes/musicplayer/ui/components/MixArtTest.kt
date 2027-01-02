package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import dev.tomasflopes.musicplayer.ui.theme.Palette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MixArtTest {
    private val ids = (1..6) + (11..18)

    @Test
    fun everyMixHasADrawingAndColours() {
        assertEquals(ids.toSet(), MixDrawings.keys)
        assertEquals(ids.toSet(), Palette.mixes.keys)
    }

    @Test
    fun anUnknownMixIsAPlainGround() {
        assertNull(MixDrawings[7])
        assertEquals(Palette.unknownMix, mixColours(7))
    }

    @Test
    fun textOnEveryGroundIsReadable() {
        (Palette.mixes.values + Palette.unknownMix).forEach {
            assertTrue("$it", contrast(Color.White, it.ground) >= READABLE)
            assertTrue("$it", contrast(it.light, it.ground) >= READABLE)
        }
    }

    private fun contrast(
        a: Color,
        b: Color,
    ): Float {
        val (low, high) = listOf(a.luminance(), b.luminance()).sorted()
        return (high + FLARE) / (low + FLARE)
    }

    private companion object {
        const val READABLE = 4.5f
        const val FLARE = 0.05f
    }
}
