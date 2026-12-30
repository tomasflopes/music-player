package dev.tomasflopes.musicplayer.ui.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import dev.tomasflopes.musicplayer.ui.theme.Palette
import kotlin.math.abs

/*
 * The dark colour a cover gives its surroundings (ADR 0160): the hue that carries most of its colour, at a fixed
 * saturation, dark enough for text and the orange to stay readable on it.
 */

private const val TURN = 360f
private const val BINS = 24
private const val BIN_WIDTH = TURN / BINS
private const val MIN_SATURATION = 0.18f
private const val MIN_VALUE = 0.12f
private const val MIN_COLOURFUL_SHARE = 0.08f
private const val SATURATION = 0.50f
private const val LIGHTNESS = 0.20f
private const val LIGHTNESS_STEP = 0.01f
private const val TEXT_CONTRAST = 9f
private const val ACCENT_CONTRAST = 4.5f
private const val CHANNEL_MAX = 255f
private const val HALF_TURN = TURN / 2
private const val HEXTANT = TURN / 6

internal fun tintFromPixels(pixels: IntArray): Color {
    val weights = FloatArray(BINS)
    val hues = FloatArray(pixels.size)
    val strengths = FloatArray(pixels.size)
    var counted = 0
    pixels.forEachIndexed { index, argb ->
        val red = (argb shr 16 and 0xFF) / CHANNEL_MAX
        val green = (argb shr 8 and 0xFF) / CHANNEL_MAX
        val blue = (argb and 0xFF) / CHANNEL_MAX
        val value = maxOf(red, green, blue)
        val chroma = value - minOf(red, green, blue)
        val saturation = if (value == 0f) 0f else chroma / value
        if (saturation >= MIN_SATURATION && value >= MIN_VALUE) {
            hues[index] = hueOf(red, green, blue, value, chroma)
            strengths[index] = saturation * value
            weights[binOf(hues[index])] += strengths[index]
            counted++
        }
    }
    if (counted == 0 || counted < pixels.size * MIN_COLOURFUL_SHARE) return Palette.greyTint

    val heaviest = weights.indices.maxBy { weights[it] }
    val centre = (heaviest + 0.5f) * BIN_WIDTH
    var sum = 0f
    var total = 0f
    pixels.indices.forEach { index ->
        // The offset from the centre is taken the short way round, so 350 and 10 degrees are neighbours.
        val offset = (hues[index] - centre + TURN + HALF_TURN) % TURN - HALF_TURN
        if (strengths[index] > 0f && abs(binDistance(binOf(hues[index]), heaviest)) <= 1) {
            sum += offset * strengths[index]
            total += strengths[index]
        }
    }
    return tintOfHue((centre + sum / total + TURN) % TURN)
}

/** The tint of [hue] degrees: lightness comes down until the text and accent contrasts hold. */
internal fun tintOfHue(hue: Float): Color {
    var lightness = LIGHTNESS
    var tint = Color.hsl(hue, SATURATION, lightness)
    while (lightness > 0f &&
        (contrast(Palette.onSurface, tint) < TEXT_CONTRAST || contrast(Palette.orange, tint) < ACCENT_CONTRAST)
    ) {
        lightness -= LIGHTNESS_STEP
        tint = Color.hsl(hue, SATURATION, lightness.coerceAtLeast(0f))
    }
    return tint
}

internal fun contrast(
    a: Color,
    b: Color,
): Float {
    val first = a.luminance() + 0.05f
    val second = b.luminance() + 0.05f
    return maxOf(first, second) / minOf(first, second)
}

private fun binOf(hue: Float): Int = (hue / BIN_WIDTH).toInt().coerceIn(0, BINS - 1)

private fun binDistance(
    a: Int,
    b: Int,
): Int = (a - b + BINS + BINS / 2) % BINS - BINS / 2

private fun hueOf(
    red: Float,
    green: Float,
    blue: Float,
    max: Float,
    chroma: Float,
): Float {
    val sector =
        when (max) {
            red -> ((green - blue) / chroma + 6f) % 6f
            green -> (blue - red) / chroma + 2f
            else -> (red - green) / chroma + 4f
        }
    return sector * HEXTANT
}
