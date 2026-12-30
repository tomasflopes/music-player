package dev.tomasflopes.musicplayer.data.scan

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.config.LibraryConfig
import dev.tomasflopes.musicplayer.core.model.log.SearchItemType
import dev.tomasflopes.musicplayer.core.model.ports.MusicRoot
import dev.tomasflopes.musicplayer.core.tags.RawTags
import dev.tomasflopes.musicplayer.core.tags.TagReadResult
import dev.tomasflopes.musicplayer.core.tags.TagReader
import dev.tomasflopes.musicplayer.core.tags.TagSource
import dev.tomasflopes.musicplayer.core.tags.TagVersion
import dev.tomasflopes.musicplayer.data.db.entity.ArtistImageOverrideEntity
import dev.tomasflopes.musicplayer.data.db.entity.MixEntity
import dev.tomasflopes.musicplayer.data.db.entity.MixSeedEntity
import dev.tomasflopes.musicplayer.data.db.entity.SearchEventEntity
import dev.tomasflopes.musicplayer.data.db.inMemoryDatabase
import dev.tomasflopes.musicplayer.data.repo.RoomArtistReader
import dev.tomasflopes.musicplayer.data.repo.RoomSearchHistory
import dev.tomasflopes.musicplayer.data.repo.RoomSongReader
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.InputStream

/** Two spellings of one artist become one (ADR 0165). Files are made up: the artist is the file's folder. */
@RunWith(AndroidJUnit4::class)
class ArtistMergeScanTest {
    private val db = inMemoryDatabase()
    private val files = mutableListOf<MediaFile>()
    private val root = MusicRoot("content://test", volumeName = "external_primary", relativePath = "Music/")
    private val scanner =
        LibraryScanner(
            lister =
                object : SongFileLister {
                    override suspend fun list(root: MusicRoot) = files.toList()
                },
            tagSources = { file ->
                object : TagSource {
                    override val fileName = file.path

                    override fun openStream(): InputStream = InputStream.nullInputStream()

                    override fun readTail(byteCount: Int): ByteArray? = null
                }
            },
            tagReader =
                object : TagReader {
                    override fun read(source: TagSource): TagReadResult {
                        val (_, artist, name) = source.fileName.split("/")
                        val tags =
                            RawTags(name, artist, null, null, null, null, null, null, false, TagVersion.entries.first())
                        return TagReadResult.Success(tags, emptyList())
                    }
                },
            db = db,
            config = LibraryConfig(),
        )

    @After
    fun tearDown() = db.close()

    private fun add(
        artist: String,
        count: Int = 1,
    ) = repeat(count) {
        val n = files.size + 1L
        files += MediaFile(n, "external_primary", "Music/$artist/$n", n, n, n, 1000, "content://$n")
    }

    private suspend fun scan() = scanner.scan(root) { }

    private suspend fun artists() = RoomArtistReader(db).observeArtists().first().associate { it.name to it.songCount }

    private suspend fun id(name: String) = checkNotNull(db.artistDao().byName(name)).id

    @Test
    fun twoSpellingsAreOneArtistAndStayOne() =
        runTest {
            add("Jay-Z", 2)
            add("Jay Z")
            add("JAY")
            scan()

            assertEquals(mapOf("Jay-Z" to 3, "JAY" to 1), artists())
            val loser = ArtistId(id("Jay Z"))
            assertNull(RoomArtistReader(db).observeArtist(loser).first())
            assertEquals(3, RoomSongReader(db).observeArtistSongs(ArtistId(id("Jay-Z"))).first().size)

            val before = RoomSongReader(db).observeSongs().first()
            scan()
            assertEquals(before, RoomSongReader(db).observeSongs().first())

            add("Jay Z")
            scan()
            assertEquals(mapOf("Jay-Z" to 4, "JAY" to 1), artists())

            add("Jay Z", 9)
            scan()
            assertEquals(mapOf("Jay Z" to 13, "JAY" to 1), artists())
        }

    @Test
    fun seedsPhotoAndSearchChoicesMoveToTheWinner() =
        runTest {
            add("Dillaz")
            scan()
            add("DIllaz")
            scanner.scan(root) { }
            // Undo the merge by hand, as a database from before this rule has it.
            val winner = id("Dillaz")
            val loser = id("DIllaz")
            db.artistDao().moveSongs(winner, loser)
            add("Dillaz", 3)
            val both = db.mixDao().insert(MixEntity(name = "both", createdAt = 0, updatedAt = 0))
            val one = db.mixDao().insert(MixEntity(name = "one", createdAt = 0, updatedAt = 0))
            db.mixDao().insertSeeds(
                listOf(
                    MixSeedEntity(both, 0, "artist", winner),
                    MixSeedEntity(both, 1, "artist", loser),
                    MixSeedEntity(one, 0, "artist", loser),
                ),
            )
            db.artistImageDao().upsertOverride(ArtistImageOverrideEntity(loser, "generated", null, 0))
            db.searchEventDao().insert(
                SearchEventEntity(query = "d", chosenType = SearchItemType.ARTIST, chosenId = loser, at = 0),
            )

            scan()

            assertEquals(listOf(winner), db.mixDao().visibleSeeds(both).map { it.refId })
            assertEquals(listOf(winner), db.mixDao().visibleSeeds(one).map { it.refId })
            assertEquals("generated", db.artistImageDao().override(winner)?.kind)
            assertNull(db.artistImageDao().override(loser))
            assertEquals(
                winner,
                RoomSearchHistory(db)
                    .observeSince(0)
                    .first()
                    .single()
                    .chosenId,
            )
        }
}
