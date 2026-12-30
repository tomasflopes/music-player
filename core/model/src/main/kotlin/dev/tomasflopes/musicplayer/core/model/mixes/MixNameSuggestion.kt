package dev.tomasflopes.musicplayer.core.model.mixes

import dev.tomasflopes.musicplayer.core.model.DisplayFallbacks
import dev.tomasflopes.musicplayer.core.model.Song

/** A name for a new mix made from [Song]s, only when it is obvious: all of them are by one known main artist. */
object MixNameSuggestion {
    fun of(seeds: List<Song>): String {
        val artist = seeds.distinctBy { it.artistId }.singleOrNull()?.tagArtistName
        if (artist == null || artist == DisplayFallbacks.UNKNOWN_ARTIST) return ""
        return MixName.clean(artist).orEmpty()
    }
}
