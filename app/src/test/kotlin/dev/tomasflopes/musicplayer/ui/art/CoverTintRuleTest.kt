package dev.tomasflopes.musicplayer.ui.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import dev.tomasflopes.musicplayer.ui.theme.Palette
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CoverTintRuleTest {
    private fun pixels(colours: List<Color>) = IntArray(100) { colours[it % colours.size].toArgb() }

    @Test
    fun `a red cover gives a red tint and a blue one a blue tint`() {
        assertEquals(tintOfHue(0f), tintFromPixels(pixels(listOf(Color.Red))))
        assertEquals(tintOfHue(240f), tintFromPixels(pixels(listOf(Color.Blue))))
    }

    @Test
    fun `a cover half red and half blue takes one of them, always the same`() {
        assertEquals(tintOfHue(0f), tintFromPixels(pixels(listOf(Color.Red, Color.Blue))))
        assertEquals(tintOfHue(0f), tintFromPixels(pixels(listOf(Color.Blue, Color.Red))))
    }

    @Test
    fun `grey, black, white and barely coloured covers are grey`() {
        listOf(Color.Gray, Color.Black, Color.White).forEach {
            assertEquals(Palette.greyTint, tintFromPixels(pixels(listOf(it))))
        }
        val barely = IntArray(100) { if (it < 7) Color.Red.toArgb() else Color.Gray.toArgb() }
        assertEquals(Palette.greyTint, tintFromPixels(barely))
        assertEquals(Palette.greyTint, tintFromPixels(IntArray(0)))
    }

    @Test
    fun `hues on both sides of zero are neighbours`() {
        val tint = tintFromPixels(pixels(listOf(Color.hsv(350f, 1f, 1f), Color.hsv(10f, 1f, 1f))))

        assertTrue(tint.red > tint.blue && tint.red > tint.green)
        // Red as the mean of 350 and 10, not cyan.
        assertEquals(tint.green, tint.blue, 0.05f)
    }

    @Test
    fun `text and accent contrast hold for every hue`() {
        (0 until 360 step 15).forEach { hue ->
            val tint = tintOfHue(hue.toFloat())
            assertTrue(contrast(Palette.onSurface, tint) >= 9f, "text on $hue")
            assertTrue(contrast(Palette.orange, tint) >= 4.5f, "accent on $hue")
        }
    }
}
