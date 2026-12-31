package dev.tomasflopes.musicplayer.ui.art

import androidx.compose.ui.graphics.Color
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.ui.theme.Palette
import java.text.Normalizer

internal data class CoverTile(
    val color: Color,
    val initials: String,
)

internal fun Song.coverTile(): CoverTile = coverTile(albumTitle?.takeIf { it.isNotBlank() } ?: title)

internal fun coverTile(name: String): CoverTile =
    CoverTile(
        color = Palette.coverTiles[name.hashCode().mod(Palette.coverTiles.size)],
        initials = initials(name),
    )

private val Spaces = Regex("\\s+")
private const val MAX_INITIALS = 2

private fun initials(name: String): String =
    Normalizer
        .normalize(name, Normalizer.Form.NFC)
        .split(Spaces)
        .mapNotNull { word -> word.firstOrNull { it.isLetterOrDigit() } }
        .take(MAX_INITIALS)
        .joinToString("") { it.uppercaseChar().toString() }
