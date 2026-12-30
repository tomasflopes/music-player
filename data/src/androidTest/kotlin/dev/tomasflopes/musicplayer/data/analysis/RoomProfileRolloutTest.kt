package dev.tomasflopes.musicplayer.data.analysis

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tomasflopes.musicplayer.core.analysis.ActiveProfilerVersion
import dev.tomasflopes.musicplayer.core.analysis.HandBuiltProfilerV1
import dev.tomasflopes.musicplayer.core.analysis.ProfileBlobCodec
import dev.tomasflopes.musicplayer.core.analysis.SoundProfile
import dev.tomasflopes.musicplayer.core.analysis.SoundProfiler
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import dev.tomasflopes.musicplayer.data.db.artist
import dev.tomasflopes.musicplayer.data.db.dao.AnalysisProgressRow
import dev.tomasflopes.musicplayer.data.db.dao.AnalysisSummaryRow
import dev.tomasflopes.musicplayer.data.db.entity.SoundProfileEntity
import dev.tomasflopes.musicplayer.data.db.inMemoryDatabase
import dev.tomasflopes.musicplayer.data.db.macWait
import dev.tomasflopes.musicplayer.data.db.rollout
import dev.tomasflopes.musicplayer.data.db.rolloutStore
import dev.tomasflopes.musicplayer.data.db.songEntity
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The rollout of a new profiler version over Room (ADR 0149). Version 2 is invented: only 1 exists. */
@RunWith(AndroidJUnit4::class)
class RoomProfileRolloutTest {
    private lateinit var db: MusicDatabase
    private var added = 0

    @Before
    fun open() {
        db = inMemoryDatabase()
    }

    @After
    fun close() = db.close()

    private val artistId by lazy { runBlocking { db.artist("Artist") } }

    private val dao get() = db.soundProfileDao()

    private suspend fun songs(
        count: Int,
        inLibrary: Boolean = true,
    ): List<Long> =
        List(count) {
            val name = "p${added++}.mp3"
            db.songScanDao().insert(songEntity(name, artistId, dateAdded = added.toLong(), inLibrary = inLibrary))
        }

    private suspend fun profile(
        ids: List<Long>,
        version: Int,
        source: String = "mac",
        size: Long = 100,
        level: Float = version.toFloat(),
    ) {
        // A different blob per version and per level, so a test sees which row was read.
        val fixed = FloatArray(SoundProfile.FIXED_SIZE) { level + it }
        val blob = ProfileBlobCodec.encode(SoundProfile(fixed, FloatArray(3) { level }))
        ids.forEach { dao.upsert(SoundProfileEntity(it, version, blob, source, size, 5)) }
    }

    private suspend fun rows(version: Int): Int =
        db.openHelper.readableDatabase
            .query("SELECT COUNT(*) FROM sound_profile WHERE profiler_version = $version")
            .use {
                it.moveToFirst()
                it.getInt(0)
            }

    private fun versioned(version: Int): SoundProfiler =
        object : SoundProfiler by HandBuiltProfilerV1() {
            override val version = version
        }

    private fun fixedVersion(answer: () -> Int) =
        object : ActiveProfilerVersion {
            override suspend fun current(): Int = answer()

            override fun observe(): Flow<Int> = flow { emit(answer()) }
        }

    @Test
    fun twoVersionsSideBySideCountNoSongTwice() =
        runBlocking {
            val ids = songs(3)
            profile(ids.take(2), 1)
            profile(ids.take(2), 2)

            assertEquals(listOf(ids[0], ids[1]), dao.soundHeads(1).map { it.songId })
            assertEquals(listOf(ids[0], ids[1]), dao.soundHeads(2).map { it.songId })
            assertEquals(AnalysisSummaryRow(profiled = 2, queued = 1), dao.observeSummary(2).first())
            assertEquals(AnalysisProgressRow(2, 1, 0), dao.observeProgress(2, 1, 3).first())
            assertEquals(2, dao.coverage(listOf(1, 2)).sumOf { it.songs })
        }

    @Test
    fun theNewVersionTakesOverAtNinetyEightPercent() =
        runBlocking {
            val ids = songs(100)
            profile(ids, 1)
            val rollout = rollout(db, 1, 2)
            assertEquals(1, rollout.refresh())

            profile(ids.take(97), 2)
            assertEquals(1, rollout.refresh())

            profile(ids.take(98), 2)
            assertEquals(2, rollout.refresh())
        }

    @Test
    fun aFreshInstallStartsWithTheNewestAndNewSongsDontUndoTheSwitch() =
        runBlocking {
            val rollout = rollout(db, 1, 2)
            assertEquals(2, rollout.refresh())

            val ids = songs(10)
            profile(ids, 1)
            profile(ids, 2)
            rollout.removeSuperseded()
            songs(50)

            assertEquals(2, rollout.refresh())
        }

    @Test
    fun replacedFilesAndRetiredSongsDontHoldTheSwitchBack() =
        runBlocking {
            val ids = songs(10)
            val retired = songs(5, inLibrary = false)
            profile(ids.take(8), 1)
            profile(ids.take(8), 2)
            profile(ids.drop(8), 1, size = 999)
            profile(retired, 1)

            assertEquals(2, rollout(db, 1, 2).refresh())
        }

    @Test
    fun aVersionThisBuildCannotReadChangesNothing() =
        runBlocking {
            val ids = songs(3)
            profile(ids, 2)

            assertEquals(1, rollout(db, 1).refresh())
        }

    @Test
    fun theSwitchIsReportedToObservers() =
        runBlocking {
            val ids = songs(1)
            profile(ids, 1)
            val active = rollout(db, 1, 2).observe()
            assertEquals(1, active.first())

            profile(ids, 2)

            assertEquals(2, withTimeout(5_000) { active.first { it == 2 } })
        }

    @Test
    fun songsTheMacHasWaitForItAndPhoneOnlySongsAreQueuedLast() =
        runBlocking {
            val (none, mac, phone, done) = songs(4)
            profile(listOf(mac), 1)
            profile(listOf(phone), 1, source = "phone")
            profile(listOf(done), 2, source = "phone")

            val queued = dao.nextQueued(2, 1, 3, emptyList(), 10).map { it.id }

            assertEquals(listOf(none, phone), queued)
            assertEquals(2, dao.countWaiting(2, 1, 3))
            assertEquals(AnalysisProgressRow(2, 2, 0), dao.observeProgress(2, 1, 3).first())
        }

    @Test
    fun afterTheSwitchNothingWaitsForTheMac() =
        runBlocking {
            val (none, mac) = songs(2)
            profile(listOf(mac), 1)

            assertEquals(listOf(none, mac), dao.nextQueued(2, 2, 3, emptyList(), 10).map { it.id })
            assertEquals(AnalysisProgressRow(0, 2, 0), dao.observeProgress(2, 2, 3).first())
        }

    @Test
    fun aMacProfileOfAReplacedFileIsNotWaitedFor() =
        runBlocking {
            val ids = songs(1)
            profile(ids, 1, size = 999)

            assertEquals(ids, dao.nextQueued(2, 1, 3, emptyList(), 10).map { it.id })
        }

    @Test
    fun oldRowsStayWhileTheirVersionIsActive() =
        runBlocking {
            val ids = songs(10)
            profile(ids, 1)
            profile(ids.take(5), 2)

            rollout(db, 1, 2).removeSuperseded()

            assertEquals(10, rows(1))
            assertEquals(5, rows(2))
        }

    @Test
    fun oldRowsGoOnceTheNewVersionIsActive() =
        runBlocking {
            val ids = songs(100)
            profile(ids, 1)
            profile(ids.take(99), 2)

            rollout(db, 1, 2).removeSuperseded()

            // The one song without a new row keeps its old one.
            assertEquals(1, rows(1))
            assertEquals(99, rows(2))
        }

    @Test
    fun oldRowsStayWhileNothingCurrentReplacesThem() =
        runBlocking {
            val retired = songs(3, inLibrary = false)
            profile(retired, 1)

            rollout(db, 1, 2).removeSuperseded()

            assertEquals(3, rows(1))
        }

    private suspend fun waiting(
        store: ProfileRolloutStore,
        own: Int,
    ): List<Long> =
        RoomAnalysisQueue(db, versioned(own), macWait(db, 1, own, store = store)).next(200, emptySet()).map {
            it.songId
        }

    @Test
    fun aSongTheComputerNeverDeliversIsQueuedOnceAWholeImportOfTheNewVersionFinished() =
        runBlocking {
            val ids = songs(100)
            profile(ids, 1)
            profile(ids.take(97), 2)
            val store = rolloutStore()
            assertEquals(emptyList<Long>(), waiting(store, own = 2))

            store.completeImport(2)

            assertEquals(ids.drop(97).reversed(), waiting(store, own = 2))
            assertEquals(3, dao.countWaiting(2, macWait(db, 1, 2, store = store).from(2), 3))
        }

    @Test
    fun aLaterVersionWaitsAgain() =
        runBlocking {
            val ids = songs(10)
            profile(ids, 1)
            val store = rolloutStore()
            store.completeImport(2)

            assertEquals(emptyList<Long>(), waiting(store, own = 3))
        }

    @Test
    fun cleanUpKeepsTheOnlyProfileOfSongsThatAreAway() =
        runBlocking {
            val here = songs(70)
            val away = songs(30, inLibrary = false)
            profile(here + away, 1)
            profile(here, 2)

            rollout(db, 1, 2).removeSuperseded()

            assertEquals(30, rows(1))
            assertEquals(70, rows(2))
        }

    @Test
    fun songsThatComeBackAfterTheSwitchDontUndoIt() =
        runBlocking {
            val here = songs(70)
            val away = songs(30, inLibrary = false)
            profile(here + away, 1)
            profile(here, 2)
            val store = rolloutStore()
            rollout(db, 1, 2, store = store).removeSuperseded()

            db.openHelper.writableDatabase.execSQL("UPDATE song SET in_library = 1")

            assertEquals(2, rollout(db, 1, 2, store = store).refresh())
        }

    /** The version can change while the rows are read: the space is then read again. */
    @Test
    fun aSwitchDuringTheReadGivesTheNewVersion() =
        runBlocking {
            val ids = songs(3)
            profile(ids, 2)
            val answers = ArrayDeque(listOf(1))
            val source = RoomSoundVectorSource(db, fixedVersion { answers.removeFirstOrNull() ?: 2 })

            assertEquals(3, source.space().size)
        }

    /** Same songs, count and write time: only the version tells the two apart. */
    @Test
    fun theStampTellsTheVersionsApart() =
        runBlocking {
            val ids = songs(3)
            profile(ids, 1, level = 1f)
            profile(ids.take(1), 2, level = 1f)
            profile(ids.drop(1), 2, level = 9f)
            var version = 1
            val source = RoomSoundVectorSource(db, fixedVersion { version })
            val before = source.space().values.toList()

            version = 2

            assertNotEquals(before, source.space().values.toList())
        }

    @Test
    fun theCacheFollowsWritesByItself() =
        runBlocking {
            val ids = songs(1)
            profile(ids, 1)
            val rollout = rollout(db, 1, 2)
            assertEquals(1, rollout.current())

            profile(ids, 2)

            withTimeout(5_000) { while (rollout.current() != 2) delay(20) }
        }

    @Test
    fun theSoundSpaceHoldsOneVersionBeforeAndAfterTheSwitch() =
        runBlocking {
            val ids = songs(100)
            val rollout = rollout(db, 1, 2)
            val source = RoomSoundVectorSource(db, rollout)
            profile(ids, 1)
            profile(ids.take(97), 2)
            rollout.refresh()
            assertEquals(100, source.space().size)

            profile(listOf(ids[97]), 2)
            rollout.refresh()

            assertEquals(98, source.space().size)
        }

    @Test
    fun bothSidesOfATransitionComeFromTheActiveVersion() =
        runBlocking {
            val (first, second) = songs(2)
            profile(listOf(first, second), 1)
            profile(listOf(first), 2)
            val rollout = rollout(db, 1, 2)
            rollout.refresh()
            val source = RoomTransitionProfileSource(db, rollout)

            val pair = source.pair(first, second)

            assertEquals(source.profile(first) to source.profile(second), pair)
        }
}
