package dev.tomasflopes.musicplayer.data.analysis

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tomasflopes.musicplayer.core.analysis.ProfileBlobCodec
import dev.tomasflopes.musicplayer.core.analysis.SoundProfile
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import dev.tomasflopes.musicplayer.data.db.artist
import dev.tomasflopes.musicplayer.data.db.dao.AnalysisProgressRow
import dev.tomasflopes.musicplayer.data.db.dao.AnalysisSummaryRow
import dev.tomasflopes.musicplayer.data.db.entity.SoundProfileEntity
import dev.tomasflopes.musicplayer.data.db.inMemoryDatabase
import dev.tomasflopes.musicplayer.data.db.rollout
import dev.tomasflopes.musicplayer.data.db.songEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The rollout of a new profiler version over Room (ADR 0150). Version 2 is invented: only 1 exists. */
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
    ) {
        val blob = ProfileBlobCodec.encode(SoundProfile(FloatArray(SoundProfile.FIXED_SIZE), FloatArray(3)))
        ids.forEach { dao.upsert(SoundProfileEntity(it, version, blob, source, size, 5)) }
    }

    private suspend fun rows(version: Int): Int =
        db.openHelper.readableDatabase
            .query("SELECT COUNT(*) FROM sound_profile WHERE profiler_version = $version")
            .use {
                it.moveToFirst()
                it.getInt(0)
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

            assertEquals(0, rows(1))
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
