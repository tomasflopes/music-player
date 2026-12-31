package dev.tomasflopes.musicplayer.core.model.sound

import java.text.Normalizer
import java.util.Locale

class SongArtistKeys(
    val main: String,
    val featured: Set<String> = emptySet(),
) {
    fun includes(artistKey: String): Boolean = main == artistKey || artistKey in featured

    companion object {
        fun key(name: String): String = Normalizer.normalize(name, Normalizer.Form.NFC).trim().lowercase(Locale.ROOT)
    }
}
