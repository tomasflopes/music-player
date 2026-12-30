package dev.tomasflopes.musicplayer.ui.library.artist

import dev.tomasflopes.musicplayer.core.artistimage.ArtistImage
import dev.tomasflopes.musicplayer.fakes.testSong
import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistPageTest {
    private val bare = testSong(1)
    private val covered = testSong(2, hasCover = true)

    @Test
    fun `a photo wins over any cover`() {
        listOf(ArtistImage.Remote("https://x/p.jpg"), ArtistImage.LocalFile("p.jpg")).forEach {
            assertEquals(ArtistPicture.Photo(it), artistPicture(it, "Ada Lark", listOf(covered)))
        }
    }

    @Test
    fun `a generated picture gives way to the first song with a cover`() {
        listOf(ArtistImage.Initials("AL"), ArtistImage.Collage(listOf(covered))).forEach {
            assertEquals(ArtistPicture.Cover(covered), artistPicture(it, "Ada Lark", listOf(bare, covered)))
        }
    }

    @Test
    fun `without any cover the letters stand`() {
        assertEquals(
            ArtistPicture.Initials("AL"),
            artistPicture(ArtistImage.Initials("AL"), "Ada Lark", listOf(bare)),
        )
    }

    @Test
    fun `without songs only the photo can be changed`() {
        assertEquals(listOf(ArtistAction.CHANGE_PHOTO), ArtistAction.entries.filter { it.enabled(hasSongs = false) })
        assertEquals(ArtistAction.entries, ArtistAction.entries.filter { it.enabled(hasSongs = true) })
    }
}
