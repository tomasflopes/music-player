package dev.tomasflopes.musicplayer.data.sync

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tomasflopes.musicplayer.core.model.crossfade.CrossfadeSettings
import dev.tomasflopes.musicplayer.core.model.ports.MusicRoot
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.sync.ReviewStoreContract
import dev.tomasflopes.musicplayer.core.sync.SyncRecord
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import dev.tomasflopes.musicplayer.data.db.artist
import dev.tomasflopes.musicplayer.data.db.inMemoryDatabase
import dev.tomasflopes.musicplayer.data.db.songEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.system.measureTimeMillis

@RunWith(AndroidJUnit4::class)
class RoomSyncStoresTest {
    private lateinit var db: MusicDatabase
    private var artistId: Long? = null

    private class FakeSettings(
        root: MusicRoot?,
    ) : SettingsRepository {
        override val musicRoot: Flow<MusicRoot?> = flowOf(root)
        override val recentlyAddedDays: Flow<Int> = flowOf(30)
        override val crossfade: Flow<CrossfadeSettings> = flowOf(CrossfadeSettings())
        override val extendSingleSongs: Flow<Boolean> = flowOf(true)

        override suspend fun setMusicRoot(root: MusicRoot) = Unit

        override suspend fun setRecentlyAddedDays(days: Int) = Unit

        override suspend fun setCrossfade(settings: CrossfadeSettings) = Unit

        override suspend fun setExtendSingleSongs(on: Boolean) = Unit
    }

    @Before
    fun open() {
        db = inMemoryDatabase()
    }

    @After
    fun close() = db.close()

    private fun rec(
        path: String,
        downloaded: Boolean = false,
        applied: Boolean = false,
        firstSeen: Long = 5_000_000,
    ) = SyncRecord(path, 10, 20, firstSeen, 30, downloaded, applied)

    private fun dates(root: String? = "Music/") =
        RoomRecentlyAddedDates(db, FakeSettings(root?.let { MusicRoot("tree", "external_primary", it) }))

    private fun dateAdded(path: String): Long =
        db.query("SELECT date_added FROM song WHERE path = ?", arrayOf(path)).use {
            it.moveToFirst()
            it.getLong(0)
        }

    private fun song(
        path: String,
        dateAdded: Long = 111,
    ) = runBlocking {
        val folder = path.substringBeforeLast('/')
        val entity =
            songEntity(
                path.substringAfterLast('/'),
                (
                    artistId ?: db.artist("A").also {
                        artistId = it
                    }
                ),
                dateAdded = dateAdded,
                folderPath = folder,
            )
        db.songScanDao().insert(entity)
    }

    @Test
    fun syncedFileStoreRoundTripsFlagsAndForgets() =
        runBlocking {
            val store = RoomSyncedFileStore(db)
            store.record(listOf(rec("A/a.mp3", downloaded = true, applied = true), rec("A/b.mp3")))
            store.record(listOf(rec("A/b.mp3", downloaded = true)))
            val all = store.all().associateBy { it.path }
            assertTrue(all.getValue("A/a.mp3").let { it.downloaded && it.dateApplied })
            assertTrue(all.getValue("A/b.mp3").let { it.downloaded && !it.dateApplied })
            store.forget(listOf("A/a.mp3", "nothing"))
            assertEquals(listOf("A/b.mp3"), store.all().map { it.path })
        }

    @Test
    fun reviewStoreKeepsTheContract() = runBlocking { ReviewStoreContract.check(RoomReviewStore(db)) }

    @Test
    fun reviewStoreReplacesPendingAndLeavesKept() =
        runBlocking {
            val reviews = RoomReviewStore(db, clock = { 9 })
            reviews.replacePending(listOf("x", "y"), 1)
            reviews.keep(listOf("y", "k"))
            assertEquals(setOf("x"), reviews.pending())
            assertEquals(setOf("y", "k"), reviews.kept())
            reviews.replacePending(listOf("z", "k"), 2)
            assertEquals(setOf("z"), reviews.pending())
            assertEquals(setOf("y", "k"), reviews.kept())
            reviews.forget(listOf("z", "y"))
            assertEquals(emptySet<String>(), reviews.pending())
            assertEquals(setOf("k"), reviews.kept())
        }

    @Test
    fun applyFirstSeenDatesDownloadedSongsOnlyAndIsIdempotent() =
        runBlocking {
            song("Music/A/new.mp3")
            song("Music/A/old.mp3")
            song("Music/A/Case.mp3")
            RoomSyncedFileStore(db).record(
                listOf(
                    rec("A/new.mp3", downloaded = true),
                    rec("A/old.mp3", downloaded = false),
                    rec("A/case.MP3", downloaded = true),
                    rec("A/late.mp3", downloaded = true),
                ),
            )
            assertEquals(2, dates().applyFirstSeen())
            assertEquals(5_000, dateAdded("Music/A/new.mp3"))
            assertEquals(111, dateAdded("Music/A/old.mp3"))
            assertEquals(5_000, dateAdded("Music/A/Case.mp3"))
            assertEquals(0, dates().applyFirstSeen())
            song("Music/A/late.mp3")
            assertEquals(1, dates().applyFirstSeen())
            assertEquals(5_000, dateAdded("Music/A/late.mp3"))
        }

    @Test
    fun applyFirstSeenWithoutARootDoesNothing() =
        runBlocking {
            RoomSyncedFileStore(db).record(listOf(rec("A/a.mp3", downloaded = true)))
            assertEquals(0, dates(root = null).applyFirstSeen())
        }

    @Test
    fun recording15000RecordsIsFast() =
        runBlocking {
            val store = RoomSyncedFileStore(db)
            val records = (1..15_000).map { rec("Artist/Album/track $it.mp3", downloaded = true) }
            val best = (1..5).minOf { measureTimeMillis { store.record(records) } }
            println("RECORD_15000_MS=$best")
            assertTrue("best of five took $best ms", best < 10_000)
            assertEquals(15_000, store.all().size)
        }
}
