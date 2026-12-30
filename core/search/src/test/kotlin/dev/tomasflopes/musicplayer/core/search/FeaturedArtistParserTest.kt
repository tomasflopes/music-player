package dev.tomasflopes.musicplayer.core.search

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class FeaturedArtistParserTest {
    private val artists = index("Ed Sheeran", "Kendrick Lamar", "J. Cole", "21 Savage")

    @Test
    fun no_marker_returns_empty() {
        assertEquals(emptyList<String>(), FeaturedArtistParser.parse("HUMBLE.", artists))
        assertEquals(emptyList<String>(), FeaturedArtistParser.parse("Song feat", artists))
    }

    @Test
    fun matches_multi_word_longest_first() {
        assertEquals(
            listOf("Ed", "Kendrick Lamar"),
            FeaturedArtistParser.parse("Song feat. Ed Kendrick Lamar", artists),
        )
    }

    @Test
    fun accepts_feat_and_ft_case_insensitive() {
        assertEquals(listOf("J. Cole"), FeaturedArtistParser.parse("Song feat J. Cole", artists))
        assertEquals(listOf("21 Savage"), FeaturedArtistParser.parse("Song FT. 21 Savage", artists))
        assertEquals(listOf("Ed Sheeran"), FeaturedArtistParser.parse("Song ft Ed Sheeran", artists))
    }

    @Test
    fun keeps_unmatched_as_raw_text() {
        assertEquals(listOf("Mystery", "Artist"), FeaturedArtistParser.parse("Song feat. Mystery Artist", artists))
    }

    @Test
    fun marker_position() {
        assertEquals(5, FeaturedArtistParser.markerIndex("Song feat X"))
        assertEquals(null, FeaturedArtistParser.markerIndex("Song feat"))
    }

    @Test
    fun words_in_brackets_after_the_marker_are_raw() {
        assertEquals(
            listOf("Filipe Ret", "(Prod.", "Portugal", "no", "Beat)"),
            parse("Van Cleef ft. Filipe Ret (Prod. Portugal no Beat)", "Filipe Ret", "Beat"),
        )
        assertEquals(
            listOf("Naomi Wild", "(Sad", "Version)"),
            parse("s feat. Naomi Wild (Sad Version)", "Naomi Wild", "Sad"),
        )
        assertEquals(listOf("Uest)", "Remix"), parse("Song (feat. Uest) Remix"))
        assertEquals(listOf("Uest", "Remix"), parse("Song (feat. Uest) Remix", "Uest"))
        assertEquals(listOf("Uest", "[Prod.", "X]", "Sad"), parse("s ft Uest [Prod. X] Sad", "Uest", "X", "Sad"))
        assertEquals(listOf("(Sad", "Beat"), parse("s ft (Sad Beat", "Sad", "Beat"))
    }

    private fun index(vararg names: String) =
        ArtistNameIndex(names.mapIndexed { i, name -> KnownArtist(i + 1L, name, 1) })

    private fun parse(
        title: String,
        vararg names: String,
    ) = FeaturedArtistParser.parse(title, index(*names))

    @Test
    fun another_spacing_is_the_same_artist() {
        assertEquals(
            listOf("Quintasz", "Hazy NBD"),
            parse("Sincero feat. Quintasz Hazynbd", "Hazy NBD"),
        )
        assertEquals(listOf("DK 47"), parse("x ft DK47", "DK 47"))
        assertEquals(listOf("DK47"), parse("x ft DK 47", "DK47"))
    }

    @Test
    fun punctuation_and_accents_do_not_count() {
        assertEquals(listOf("J Cole", "x"), parse("s ft J. Cole, x", "J Cole"))
        assertEquals(listOf("Joao Tamura"), parse("s ft João Tamura", "Joao Tamura"))
        assertEquals(listOf("João Tamura"), parse("s ft Joao Tamura", "João Tamura"))
        assertEquals(listOf("Wu-Tang Clan"), parse("s ft Wu Tang Clan", "Wu-Tang Clan"))
    }

    @Test
    fun dollar_is_also_s() {
        assertEquals(listOf("A\$AP Rocky"), parse("s ft ASAP Rocky", "A\$AP Rocky"))
        assertEquals(listOf("A\$AP Rocky"), parse("s ft AAP Rocky", "A\$AP Rocky"))
    }

    @Test
    fun joining_words_do_not_glue_names() {
        assertEquals(
            listOf("Maudito,", "Uest", "&", "Joao Tamura"),
            parse("s ft Maudito, UEST. & João Tamura", "Uest", "Joao Tamura"),
        )
        assertEquals(listOf("Vk", "Mac", "e", "Mc", "Cabelinho"), parse("s ft Vk Mac e Mc Cabelinho", "Mace"))
        assertEquals(listOf("Vitor e Leo"), parse("s ft vitor e leo", "Vitor e Leo"))
        assertEquals(listOf("& Friends"), parse("s ft & Friends", "& Friends"))
    }

    @Test
    fun one_key_exact_spelling_then_most_songs_then_lowest_id() {
        val index =
            ArtistNameIndex(
                listOf(
                    KnownArtist(1, "Sam The KId", 1),
                    KnownArtist(2, "Sam The Kid", 96),
                    KnownArtist(3, "SamTheKid", 96),
                ),
            )
        assertEquals(listOf("Sam The KId"), FeaturedArtistParser.parse("s ft Sam The KId", index))
        assertEquals(listOf("Sam The Kid"), FeaturedArtistParser.parse("s ft sam the kid", index))
    }

    @Test
    fun longest_run_wins() {
        assertEquals(listOf("RealPunch"), parse("s ft Real Punch", "Real", "RealPunch"))
    }

    @Test
    fun songs_needed_empty_keys_main_artist_and_repeats() {
        val index = ArtistNameIndex(listOf(KnownArtist(1, "Gone", 0), KnownArtist(2, "!!!", 3)))
        assertEquals(listOf("Gone", "!!!"), FeaturedArtistParser.parse("s ft Gone !!!", index))
        assertEquals(null, index.id("Gone"))
        assertEquals(null, index.id("!!!"))
        val two = index("Hazy NBD", "A\$AP")
        assertEquals(listOf("A\$AP"), FeaturedArtistParser.parse("s ft Hazynbd ASAP A\$AP", two, "Hazy NBD"))
        assertEquals(emptyList<String>(), FeaturedArtistParser.parse("s ft ASAP", two, "A\$AP"))
    }
}
