package dev.tomasflopes.musicplayer.core.artistimage.albumcover

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DeezerAlbumParserTest {
    private fun item(cover: String) = """{"title":"17","artist":{"name":"X"},"cover_medium":"m","cover_xl":"$cover"}"""

    @Test
    fun `takes the largest picture and skips the empty one`() {
        val body = """{"data":[${item("https://c/images/cover//1000.jpg")},${item("https://c/xl.jpg")}]}"""

        assertEquals(
            DeezerAnswer.Hits(listOf(DeezerAlbumHit("17", "X", "https://c/xl.jpg", "m"))),
            DeezerAlbumParser.parse(body),
        )
    }

    @Test
    fun `an artist's list has no artist field and artists need an id`() {
        assertEquals(
            DeezerAnswer.Hits(listOf(DeezerAlbumHit("17", "mgk", "xl", "xl", renamed = true))),
            DeezerAlbumParser.parseArtistAlbums("""{"data":[{"title":"17","cover_xl":"xl"}]}""", "mgk", true),
        )
        assertEquals(
            DeezerAnswer.Hits(listOf(DeezerArtist(7, "mgk"))),
            DeezerAlbumParser.parseArtists("""{"data":[{"id":7,"name":"mgk"},{"id":"../x","name":"y"}]}"""),
        )
    }

    @Test
    fun `a refusal by quota is told apart from other errors`() {
        assertEquals(DeezerAnswer.QuotaExceeded, DeezerAlbumParser.parse("""{"error":{"code":4}}"""))
        assertEquals(DeezerAnswer.Failed, DeezerAlbumParser.parse("""{"error":{"code":800}}"""))
        assertEquals(DeezerAnswer.Failed, DeezerAlbumParser.parse("<html>"))
    }
}
