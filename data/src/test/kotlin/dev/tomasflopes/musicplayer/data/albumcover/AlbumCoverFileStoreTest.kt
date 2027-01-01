package dev.tomasflopes.musicplayer.data.albumcover

import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverKind
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class AlbumCoverFileStoreTest {
    @TempDir lateinit var root: File

    private fun store() = AlbumCoverFileStore(root, { it.first() == 1.toByte() })

    @Test
    fun `each picture gets its own name in the folder of its kind`() =
        runBlocking {
            val fetched = checkNotNull(store().save(byteArrayOf(1), AlbumCoverKind.FETCHED))
            val again = checkNotNull(store().save(byteArrayOf(1), AlbumCoverKind.FETCHED))
            val chosen = checkNotNull(store().save(byteArrayOf(1), AlbumCoverKind.CHOSEN))

            assertNotEquals(fetched, again)
            assertTrue(File(root, "album_covers/$fetched").isFile)
            assertTrue(File(root, "album_covers_chosen/$chosen").isFile)
            assertEquals(3, root.walk().count { it.isFile })
        }

    @Test
    fun `a picture that does not decode or is too large is not saved`() =
        runBlocking {
            assertNull(store().save(byteArrayOf(2), AlbumCoverKind.FETCHED))
            assertNull(store().save(ByteArray(MAX_COVER_BYTES) { 1 }, AlbumCoverKind.FETCHED))
            assertFalse(root.walk().any { it.isFile })
        }
}
