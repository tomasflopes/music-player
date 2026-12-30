package dev.tomasflopes.musicplayer.core.model.mixes

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.DisplayFallbacks
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MixNameSuggestionTest {
    private fun song(
        id: Long,
        artistId: Long,
        artist: String,
    ) = Song(
        id = SongId(id),
        title = "Song $id",
        artistId = ArtistId(artistId),
        artistName = artist,
        albumId = null,
        albumTitle = null,
        albumArtist = null,
        trackNumber = null,
        discNumber = null,
        durationMs = 1_000,
        volumeName = "external_primary",
        path = "Music/$id.mp3",
        fileName = "$id.mp3",
        folderPath = "Music",
        dateAddedEpochSec = 0,
        contentUri = "content://$id",
        hasCover = false,
    )

    @Test
    fun `songs by one artist are named after it`() {
        assertEquals("Ada", MixNameSuggestion.of(listOf(song(1, 1, "Ada"), song(2, 1, "Ada"))))
    }

    @Test
    fun `two artists, an unknown artist or no song give no name`() {
        assertEquals("", MixNameSuggestion.of(listOf(song(1, 1, "Ada"), song(2, 2, "Bo"))))
        assertEquals("", MixNameSuggestion.of(listOf(song(1, 3, DisplayFallbacks.UNKNOWN_ARTIST))))
        assertEquals("", MixNameSuggestion.of(emptyList()))
    }
}
