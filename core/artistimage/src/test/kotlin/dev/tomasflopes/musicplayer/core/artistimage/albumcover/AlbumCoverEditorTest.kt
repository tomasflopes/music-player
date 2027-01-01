package dev.tomasflopes.musicplayer.core.artistimage.albumcover

import dev.tomasflopes.musicplayer.core.artistimage.ArtistImageCandidate
import dev.tomasflopes.musicplayer.core.artistimage.CandidateResult
import dev.tomasflopes.musicplayer.core.model.AlbumId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private val ID = AlbumId(1)

class AlbumCoverEditorTest {
    private val store = FakeCoverStore()
    private val files = FakeCoverFiles()
    private var allowed = true
    private var downloads = 0
    private var requested = 0

    private val requests = AlbumCoverRequests({ allowed }, RequestPacer({ 0 }))

    private val editor =
        AlbumCoverEditor(
            store,
            files,
            {
                downloads++
                byteArrayOf(1)
            },
            requests,
            { 7 },
            object : AlbumCoverScheduler {
                override val running: Flow<Boolean> = emptyFlow()

                override suspend fun request() {
                    requested++
                }

                override suspend fun settingChanged() = Unit
            },
        )

    private fun stored() = store.covers[ID]

    @Test
    fun `an online picture and a gallery image are stored as chosen and replace the file before`() =
        runTest {
            editor.useOnline(ID, "url")
            assertEquals(AlbumCover(AlbumCoverKind.CHOSEN, "file0", 7), stored())

            editor.useImage(ID, byteArrayOf(2))

            assertEquals("file1", stored()?.fileName)
            assertEquals(setOf(AlbumCoverKind.CHOSEN to "file1"), files.files.keys)
        }

    @Test
    fun `no cover hides it and removes the file`() =
        runTest {
            editor.useImage(ID, byteArrayOf(1))

            editor.useNone(ID)

            assertEquals(AlbumCover(AlbumCoverKind.HIDDEN, null, 7), stored())
            assertTrue(files.files.isEmpty())
        }

    @Test
    fun `automatic forgets the choice so the album is looked up again`() =
        runTest {
            editor.useNone(ID)

            editor.useAutomatic(ID)

            assertNull(stored())
            assertTrue(stored().needsSearch(0, files))
            assertEquals(1, requested)
        }

    @Test
    fun `off makes no request and changes nothing`() =
        runTest {
            allowed = false
            val candidates = AlbumCoverCandidates({ _, _ -> error("must not search") }, requests)

            editor.useOnline(ID, "url")

            assertEquals(CandidateResult.Disabled, candidates.find("Queen", "Jazz"))
            assertEquals(0, downloads)
            assertNull(stored())
        }

    @Test
    fun `the candidates name album and artist`() =
        runTest {
            val body = """{"data":[{"title":"Jazz","artist":{"name":"Queen"},"cover_xl":"xl"}]}"""
            val candidates = AlbumCoverCandidates({ _, _ -> body }, requests)

            assertEquals(
                CandidateResult.Found(listOf(ArtistImageCandidate("Jazz\nQueen", "xl"))),
                candidates.find("Queen", "Jazz"),
            )
        }
}
