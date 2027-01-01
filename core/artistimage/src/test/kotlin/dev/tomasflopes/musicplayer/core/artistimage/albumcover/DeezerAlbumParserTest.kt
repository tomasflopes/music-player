package dev.tomasflopes.musicplayer.core.artistimage.albumcover

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DeezerAlbumParserTest {
    private fun item(cover: String) = """{"title":"17","artist":{"name":"X"},"cover_medium":"m","cover_xl":"$cover"}"""

    @Test
    fun `takes the largest picture and skips the empty one`() {
        val body = """{"data":[${item("https://c/images/cover//1000.jpg")},${item("https://c/xl.jpg")}]}"""

        assertEquals(
            AlbumSearch.Hits(listOf(DeezerAlbumHit("17", "X", "https://c/xl.jpg", "m"))),
            DeezerAlbumParser.parse(body),
        )
    }

    @Test
    fun `a refusal by quota is told apart from other errors`() {
        assertEquals(AlbumSearch.QuotaExceeded, DeezerAlbumParser.parse("""{"error":{"code":4}}"""))
        assertEquals(AlbumSearch.Failed, DeezerAlbumParser.parse("""{"error":{"code":800}}"""))
        assertEquals(AlbumSearch.Failed, DeezerAlbumParser.parse("<html>"))
    }
}
