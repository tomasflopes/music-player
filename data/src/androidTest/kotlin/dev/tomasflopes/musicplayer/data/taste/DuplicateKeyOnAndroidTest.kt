package dev.tomasflopes.musicplayer.data.taste

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.taste.lists.duplicateKey
import dev.tomasflopes.musicplayer.core.taste.lists.duplicateKeyTexts
import dev.tomasflopes.musicplayer.core.taste.lists.referenceNormalised
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The duplicate key against the reference on the device: its `\s` and `\p{L}` are ICU's, not the JVM's. */
@RunWith(AndroidJUnit4::class)
class DuplicateKeyOnAndroidTest {
    private val song =
        Song(
            id = SongId(1),
            contentUri = "",
            volumeName = "",
            path = "",
            fileName = "",
            folderPath = "",
            title = "",
            artistId = ArtistId(1),
            artistName = "",
            albumId = null,
            albumTitle = null,
            albumArtist = null,
            trackNumber = null,
            discNumber = null,
            durationMs = 0,
            hasCover = false,
            dateAddedEpochSec = 0,
        )

    @Test
    fun givesExactlyTheReferencesString() {
        duplicateKeyTexts().forEach { text ->
            val key = song.copy(title = text).duplicateKey()
            val expected = referenceNormalised(song.tagArtistName) + '\u0000' + referenceNormalised(text)
            assertEquals(text.map { it.code }.toString(), expected, key)
        }
    }
}
