package dev.tomasflopes.musicplayer.core.model.mixes

import dev.tomasflopes.musicplayer.core.model.DisplayFallbacks
import dev.tomasflopes.musicplayer.core.model.Song

object MixNameSuggestion {
    fun of(seeds: List<Song>): String {
        val artist = seeds.distinctBy { it.artistId }.singleOrNull()?.tagArtistName
        if (artist == null || artist == DisplayFallbacks.UNKNOWN_ARTIST) return ""
        return MixName.clean(artist).orEmpty()
    }
}
