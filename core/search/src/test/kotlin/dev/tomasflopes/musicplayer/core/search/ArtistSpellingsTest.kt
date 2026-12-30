package dev.tomasflopes.musicplayer.core.search

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ArtistSpellingsTest {
    private fun artist(
        id: Long,
        name: String,
        songs: Int = 1,
    ) = KnownArtist(id, name, songs)

    private fun merges(vararg artists: KnownArtist) = ArtistSpellings.merges(artists.toList())

    @Test
    fun more_songs_win_and_a_tie_goes_to_the_lowest_id() {
        assertEquals(mapOf(1L to 2L), merges(artist(1, "Sam The KId", 1), artist(2, "Sam The Kid", 96)))
        assertEquals(mapOf(2L to 1L), merges(artist(2, "DIllaz"), artist(1, "Dillaz")))
    }

    @Test
    fun accents_punctuation_and_spaces_and_three_spellings() {
        assertEquals(mapOf(1L to 2L), merges(artist(1, "Calculo"), artist(2, "Cálculo", 2)))
        assertEquals(mapOf(2L to 1L), merges(artist(1, "K.A.A.N.", 2), artist(2, "K.A.A.N")))
        assertEquals(
            mapOf(1L to 3L, 2L to 3L),
            merges(artist(1, "Jay-Z"), artist(2, "Jay Z"), artist(3, "JayZ", 5)),
        )
    }

    @Test
    fun different_keys_and_empty_keys_stay_apart() {
        assertEquals(
            emptyMap<Long, Long>(),
            merges(artist(1, "JAY"), artist(2, "Jay-Z"), artist(3, "!!!"), artist(4, "?")),
        )
        assertEquals(emptyMap<Long, Long>(), merges(artist(1, "A\$AP"), artist(2, "ASAP")))
    }

    @Test
    fun a_group_with_no_songs_in_the_library_is_left_alone() {
        assertEquals(emptyMap<Long, Long>(), merges(artist(1, "Jay-Z", 0), artist(2, "Jay Z", 0)))
    }
}
