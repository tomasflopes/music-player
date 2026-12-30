package dev.tomasflopes.musicplayer.ui.theme

import androidx.compose.ui.graphics.Color

/** The colours the Material scheme has no role for. */
object Palette {
    val bone = Color(0xFFEDE6DC)
    val onBone = Color(0xFF1A0F00)

    val orange = Color(0xFFFF8A00)
    val onSurface = Color(0xFFEDEDED)

    /** The tint of a cover with hardly any colour. */
    val greyTint = Color(0xFF22211F)

    /** Backgrounds of the tiles that stand in for a missing cover. */
    val coverTiles =
        listOf(
            Color(0xFF4A1F33),
            Color(0xFF0F2C40),
            Color(0xFF12392C),
            Color(0xFF4A1015),
            Color(0xFF1A2260),
            Color(0xFF33312D),
            Color(0xFF4A2414),
            Color(0xFF2E1A48),
        )
}
