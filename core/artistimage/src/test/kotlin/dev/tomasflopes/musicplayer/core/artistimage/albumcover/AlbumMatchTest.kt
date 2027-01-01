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
    private val match = AlbumMatch(normalizedMatcher, TextNormalizer::variants)

    private fun artistOfBest(
        album: CoverlessAlbum,
        vararg hits: DeezerAlbumHit,
    ) = match.best(hits.toList(), album.artists, album.title)?.artist

    private fun bestTitle(
        tagged: String,
        vararg titles: String,
    ) = match.best(titles.map { hit(it, "Queen") }, listOf("Queen"), tagged)?.title

    @Test
    fun `titles that differ in spaces only are one title`() {
        assertEquals("PHREAK SHOW", bestTitle("Phreakshow", "PHREAK SHOW"))
        assertEquals("1 Week Later", bestTitle("1WeekLater", "1 Week Later"))
    }

    @Test
    fun `one typing mistake in a long title is forgiven`() {
        assertEquals("Cria Actividade", bestTitle("Cria Atividade", "Cria Actividade"))
        assertEquals("Sweet Action", bestTitle("Sweat Action", "Sweet Action"))
        assertEquals("Dipsomania", bestTitle("Dispomania", "Dipsomania"))
        assertEquals("ANTI\$\$OCIAL", bestTitle("Anti Social", "ANTI\$\$OCIAL"))
        assertEquals("Cria Atividad", bestTitle("Cria Atividade", "Cria Atividad"))
    }

    @Test
    fun `near titles that are other albums stay misses`() {
        assertNull(bestTitle("Sagrada Família Vol. 1", "Sagrada Família Vol. 2"))
        assertNull(bestTitle("The Party Never Ends", "The Party Never Ends 2.0"))
        assertNull(bestTitle("More Than Music", "More Than Music 3"))
        assertNull(bestTitle("Filho das Ruas I", "Filho das Ruas II"))
        assertNull(bestTitle("Greatest Hits V", "Greatest Hits VI"))
        assertNull(bestTitle("Lost Tapes Side A", "Lost Tapes Side B"))
        assertNull(bestTitle("Pablo", "Pablito"))
        assertNull(bestTitle("Sweats", "Sweets"))
        assertNull(bestTitle("Cria Atividade", "Cria Actividades"))
        assertNull(match.best(listOf(hit("ANTI\$\$OCIAL", "Lon3r Johny")), listOf("Plutonio"), "Anti Social"))
    }

    @Test
    fun `the better kind of title wins over the order of the hits`() {
        val titles = arrayOf("Sweet Action", "SweatAction", "Sweat Action (Live)", "Sweat Action")

        assertEquals("Sweat Action", bestTitle("Sweat Action", *titles))
        assertEquals("Sweat Action (Live)", bestTitle("Sweat Action", *titles.copyOfRange(0, 3)))
        assertEquals("SweatAction", bestTitle("Sweat Action", *titles.copyOfRange(0, 2)))
    }

    @Test
    fun `an artist under another name counts with an exact title only`() {
        fun renamed(title: String) =
            match.best(listOf(hit(title, "mgk").copy(renamed = true)), listOf("Machine Gun Kelly"), "Hotel Diablo")

        assertEquals("hotel diablo!", renamed("hotel diablo!")?.title)
        assertNull(renamed("Hotel Diablo (Deluxe)"))
        assertNull(renamed("HotelDiablo"))
        assertNull(renamed("Hotel Diabolo"))
    }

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
            artistOfBest(album.copy(title = "17", albumArtist = "XXXTENTACION"), hit("17", "XXX Tentacion")),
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

        assertEquals("Greatest Hits", match.best(hits, listOf("Queen"), "Greatest Hits")?.title)
    }

    @Test
    fun `a right title by the wrong artist is no match`() {
        assertNull(artistOfBest(coverless(), hit("Greatest Hits", "ABBA")))
    }

    @Test
    fun `Greatest Hits by two artists picks the right one`() {
        assertEquals("Queen", artistOfBest(coverless(), hit("Greatest Hits", "ABBA"), hit("Greatest Hits", "Queen")))
    }

    @Test
    fun `a title that is all brackets matches only itself`() {
        assertNull(bestTitle("(one)", "[two]"))
    }
}
