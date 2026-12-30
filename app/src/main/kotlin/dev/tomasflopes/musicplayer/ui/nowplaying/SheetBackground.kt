package dev.tomasflopes.musicplayer.ui.nowplaying

import androidx.compose.ui.graphics.Color

private const val DEEP_LIGHTNESS = 0.06f

/**
 * This tint at lightness 0.06 (HSL), same hue and saturation. Tints are darker than half, where scaling all channels
 * alike changes the lightness alone.
 */
internal fun Color.deepened(): Color {
    val lightness = (maxOf(red, green, blue) + minOf(red, green, blue)) / 2
    if (lightness <= DEEP_LIGHTNESS) return this
    val factor = DEEP_LIGHTNESS / lightness
    return Color(red * factor, green * factor, blue * factor)
}
