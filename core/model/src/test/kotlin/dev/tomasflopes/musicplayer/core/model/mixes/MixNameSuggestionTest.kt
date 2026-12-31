package dev.tomasflopes.musicplayer.core.model.mixes

import dev.tomasflopes.musicplayer.core.model.DisplayFallbacks
import dev.tomasflopes.musicplayer.core.model.testSong
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MixNameSuggestionTest {
    private fun song(
        id: Long,
        artistId: Long,
        artist: String,
    ) = testSong(id, artistId = artistId, artistName = artist).copy(
        contentUri = "content://$id",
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
