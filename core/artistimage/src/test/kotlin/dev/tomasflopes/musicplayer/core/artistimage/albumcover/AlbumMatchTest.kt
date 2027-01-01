package dev.tomasflopes.musicplayer.core.artistimage.albumcover

import dev.tomasflopes.musicplayer.core.artistimage.ArtistNameMatcher
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.search.TextNormalizer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

val normalizedMatcher =
    ArtistNameMatcher { a, b -> TextNormalizer.variants(a).any { it in TextNormalizer.variants(b) } }

fun coverless(
    id: Long = 1,
    title: String = "Greatest Hits",
    albumArtist: String = "Queen",
    songArtists: List<String> = emptyList(),
    cover: AlbumCover? = null,
) = CoverlessAlbum(AlbumId(id), title, albumArtist, songArtists, cover)

private fun hit(
    title: String,
    artist: String,
) = DeezerAlbumHit(title, artist, "cover of $artist $title", "preview")

class AlbumMatchTest {
    private val match = AlbumMatch(normalizedMatcher)

    private fun artistOfBest(
        album: CoverlessAlbum,
        vararg hits: DeezerAlbumHit,
    ) = match.best(hits.toList(), album)?.artist

    @Test
    fun `the artist may be the album artist or the artist of a song`() {
        val album = coverless(albumArtist = "Various", songArtists = listOf("Beyoncé"))

        assertEquals("Beyonce", artistOfBest(album, hit("Greatest Hits", "Beyonce")))
    }

    @Test
    fun `names that differ in spaces only are one artist`() {
        val album = coverless(title = "?", albumArtist = "XXX Tentacion")

        assertEquals(
            "XXXTENTACION",
            artistOfBest(coverless(albumArtist = "XXX Tentacion"), hit("Greatest Hits", "XXXTENTACION")),
        )
        assertEquals(
            "XXX Tentacion",
            match
                .best(
                    listOf(hit("17", "XXX Tentacion")),
                    album.copy(title = "17", albumArtist = "XXXTENTACION"),
                )?.artist,
        )
    }

    @Test
    fun `brackets are ignored on both sides`() {
        val album = coverless(title = "Abbey Road [Remaster]", albumArtist = "The Beatles")

        assertEquals("The Beatles", artistOfBest(album, hit("Abbey Road (Deluxe Edition)", "The Beatles")))
    }

    @Test
    fun `an exact title wins over one that needed the brackets removed`() {
        val hits = listOf(hit("Greatest Hits (Live)", "Queen"), hit("Greatest Hits", "Queen"))

        assertEquals("Greatest Hits", match.best(hits, coverless())?.title)
    }

    @Test
    fun `a right title by the wrong artist is no match`() {
        assertNull(match.best(listOf(hit("Greatest Hits", "ABBA")), coverless()))
    }

    @Test
    fun `Greatest Hits by two artists picks the right one`() {
        assertEquals("Queen", artistOfBest(coverless(), hit("Greatest Hits", "ABBA"), hit("Greatest Hits", "Queen")))
    }

    @Test
    fun `a title that is all brackets matches only itself`() {
        assertNull(match.best(listOf(hit("[two]", "Queen")), coverless(title = "(one)")))
    }
}
