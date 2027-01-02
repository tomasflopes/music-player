package dev.tomasflopes.musicplayer.ui.theme

import androidx.compose.ui.graphics.Color

data class MixColours(
    val ground: Color,
    val mid: Color,
    val light: Color,
)

object Palette {
    val bone = Color(0xFFEDE6DC)
    val onBone = Color(0xFF1A0F00)

    val orange = Color(0xFFFF8A00)
    val onSurface = Color(0xFFEDEDED)

    val greyTint = Color(0xFF22211F)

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

    val unknownMix = MixColours(greyTint, greyTint, onSurface)

    val mixes =
        mapOf(
            1 to MixColours(Color(0xFF35130E), Color(0xFF8A2E1B), Color(0xFFF4A582)),
            2 to MixColours(Color(0xFF29280F), Color(0xFF77711F), Color(0xFFE8E08C)),
            3 to MixColours(Color(0xFF1D1533), Color(0xFF4B3887), Color(0xFFC0B0F5)),
            4 to MixColours(Color(0xFF0B2231), Color(0xFF1C566F), Color(0xFFA0D5E8)),
            5 to MixColours(Color(0xFF282420), Color(0xFF675C51), Color(0xFFEFE3D2)),
            6 to MixColours(Color(0xFF2C1A07), Color(0xFF7C4B11), Color(0xFFF6C27A)),
            11 to MixColours(Color(0xFF320F1B), Color(0xFF8A223E), Color(0xFFF5A6B9)),
            12 to MixColours(Color(0xFF37190F), Color(0xFF8F4627), Color(0xFFF6BC9B)),
            13 to MixColours(Color(0xFF1E2B17), Color(0xFF527038), Color(0xFFCFE6AD)),
            14 to MixColours(Color(0xFF2F1032), Color(0xFF7A3082), Color(0xFFEDB0F2)),
            15 to MixColours(Color(0xFF1F1D1A), Color(0xFF575048), Color(0xFFE4DACB)),
            16 to MixColours(Color(0xFF0F1536), Color(0xFF2C3C8A), Color(0xFFB0BFFB)),
            17 to MixColours(Color(0xFF0B2B24), Color(0xFF1B765B), Color(0xFFA3E8CB)),
            18 to MixColours(Color(0xFF0E2B30), Color(0xFF1D6F7B), Color(0xFFA7E3EB)),
        )
}
