package dev.tomasflopes.musicplayer.data.sync

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import dev.tomasflopes.musicplayer.core.analysis.AnalysisScheduler
import dev.tomasflopes.musicplayer.core.analysis.ExportHeader
import dev.tomasflopes.musicplayer.core.analysis.ExportRecord
import dev.tomasflopes.musicplayer.core.analysis.HandBuiltProfilerV1
import dev.tomasflopes.musicplayer.core.analysis.ProfileExportCodec
import dev.tomasflopes.musicplayer.core.analysis.ProfilerVersions
import dev.tomasflopes.musicplayer.core.analysis.SoundProfile
import dev.tomasflopes.musicplayer.core.model.crossfade.CrossfadeSettings
import dev.tomasflopes.musicplayer.core.model.ports.MusicRoot
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.data.analysis.ProfileImporter
import dev.tomasflopes.musicplayer.data.analysis.ProfileRolloutStore
import dev.tomasflopes.musicplayer.data.analysis.ProfilerVersionMismatchException
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import dev.tomasflopes.musicplayer.data.db.artist
import dev.tomasflopes.musicplayer.data.db.inMemoryDatabase
import dev.tomasflopes.musicplayer.data.db.rollout
import dev.tomasflopes.musicplayer.data.db.rolloutStore
import dev.tomasflopes.musicplayer.data.db.songEntity
import dev.tomasflopes.musicplayer.data.scan.LibraryScanWorker
import dev.tomasflopes.musicplayer.data.scan.ScanProgressBus
import dev.tomasflopes.musicplayer.data.scan.WorkManagerScanController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.File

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

@RunWith(AndroidJUnit4::class)
class SyncAdaptersTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: MusicDatabase

    @Before
    fun open() {
        db = inMemoryDatabase()
    }

    @After
    fun close() = db.close()

    @Test
    fun freeSpaceIsPositive() =
        runBlocking {
            assertTrue(StatFsFreeSpace(context, FakeSettings(null)).bytesAvailable() > 0)
            val root = MusicRoot("content://tree", "external_primary", "Music")
            assertTrue(StatFsFreeSpace(context, FakeSettings(root)).bytesAvailable() > 0)
        }

    @Test
    fun stagingSavesImportsAndLeavesNoFile() =
        runBlocking {
            val artist = db.artist("A")
            db.songScanDao().insert(songEntity("a.mp3", artist, folderPath = "Music/Album"))
            val settings = FakeSettings(MusicRoot("content://tree", "external_primary", "Music"))
            val importer = importer(settings)
            val dir = File(context.cacheDir, "staging-${System.nanoTime()}").apply { mkdirs() }
            val staging = FileProfileStaging(dir, importer)
            val profile = SoundProfile(FloatArray(SoundProfile.FIXED_SIZE), FloatArray(4))
            val text =
                ProfileExportCodec.headerLine(ExportHeader(HandBuiltProfilerV1.VERSION, "Music")) + "\n" +
                    ProfileExportCodec.songLine(ExportRecord("Album/a.mp3", 100, 1000, profile)) + "\n"
            staging.save(ByteArrayInputStream(text.toByteArray()))
            assertTrue(File(dir, "sync/profiles.jsonl").exists())
            assertFalse(File(dir, "sync/profiles.jsonl.part").exists())
            assertEquals(1, staging.importSaved())
            assertFalse(File(dir, "sync/profiles.jsonl").exists())
            val failed = runCatching { staging.importSaved() }
            assertTrue(failed.isFailure)
            dir.deleteRecursively()
            Unit
        }

    private fun importer(
        settings: FakeSettings,
        vararg readable: Int = intArrayOf(1),
        store: ProfileRolloutStore = rolloutStore(),
    ) = ProfileImporter(
        context,
        db,
        settings,
        object : AnalysisScheduler {
            override suspend fun request() = Unit
        },
        ProfilerVersions(readable.toSet(), readable.max()),
        rollout(db, *readable, store = store),
        store,
    )

    private fun export(
        version: Int,
        vararg files: String,
    ): ByteArray {
        val profile = SoundProfile(FloatArray(SoundProfile.FIXED_SIZE), FloatArray(4))
        val lines =
            listOf(ProfileExportCodec.headerLine(ExportHeader(version, "Music"))) +
                files.map { ProfileExportCodec.songLine(ExportRecord(it, 100, 1000, profile)) }
        return lines.joinToString("") { "$it\n" }.toByteArray()
    }

    private fun versions(): List<Int> =
        db.openHelper.readableDatabase
            .query("SELECT profiler_version FROM sound_profile ORDER BY song_id, profiler_version")
            .use { cursor -> buildList { while (cursor.moveToNext()) add(cursor.getInt(0)) } }

    /** Version 2 is invented: only 1 exists (ADR 0149). */
    @Test
    fun aPartialImportOfANewVersionKeepsTheOldRowsAndAFullOneReplacesThem() =
        runBlocking {
            val artist = db.artist("A")
            db.songScanDao().insert(songEntity("a.mp3", artist, folderPath = "Music/Album"))
            db.songScanDao().insert(songEntity("b.mp3", artist, folderPath = "Music/Album"))
            val importer = importer(FakeSettings(MusicRoot("content://tree", "external_primary", "Music")), 1, 2)

            importer.importFrom(ByteArrayInputStream(export(1, "Album/a.mp3", "Album/b.mp3")), 1)
            importer.importFrom(ByteArrayInputStream(export(2, "Album/a.mp3")), 1)
            assertEquals(listOf(1, 2, 1), versions())

            importer.importFrom(ByteArrayInputStream(export(2, "Album/b.mp3")), 1)
            assertEquals(listOf(2, 2), versions())
        }

    @Test
    fun onlyAWholeExportThatMatchesSomethingCountsAsComplete() =
        runBlocking {
            val artist = db.artist("A")
            db.songScanDao().insert(songEntity("a.mp3", artist, folderPath = "Music/Album"))
            val store = rolloutStore()
            val settings = FakeSettings(MusicRoot("content://tree", "external_primary", "Music"))
            val importer = importer(settings, 1, 2, store = store)

            val halfWritten = export(2, "Album/a.mp3") + "{\"path\":".toByteArray()
            importer.importFrom(ByteArrayInputStream(halfWritten), 1)
            importer.importFrom(ByteArrayInputStream(export(2, "Elsewhere/z.mp3")), 1)
            assertEquals(emptySet<Int>(), store.completeImports.first())

            importer.importFrom(ByteArrayInputStream(export(2, "Album/a.mp3")), 1)
            assertEquals(setOf(2), store.completeImports.first())
        }

    @Test
    fun anUnreadableVersionIsRefusedBeforeAnythingIsWritten() =
        runBlocking {
            val artist = db.artist("A")
            db.songScanDao().insert(songEntity("a.mp3", artist, folderPath = "Music/Album"))
            val importer = importer(FakeSettings(MusicRoot("content://tree", "external_primary", "Music")))

            val failed = runCatching { importer.importFrom(ByteArrayInputStream(export(2, "Album/a.mp3")), 1) }

            assertTrue(failed.exceptionOrNull() is ProfilerVersionMismatchException)
            assertEquals(emptyList<Int>(), versions())
        }

    /** The scan work is held by a worker that finishes only when the test says so. */
    @Test
    fun requestAndAwaitReturnsAfterTheScanWorkFinishes() {
        val config =
            Configuration
                .Builder()
                .setExecutor(SynchronousExecutor())
                .setWorkerFactory(
                    object : WorkerFactory() {
                        override fun createWorker(
                            appContext: Context,
                            workerClassName: String,
                            workerParameters: WorkerParameters,
                        ): ListenableWorker =
                            object : Worker(appContext, workerParameters) {
                                override fun doWork(): Result = Result.success()
                            }
                    },
                ).build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
        val wm = WorkManager.getInstance(context)
        val controller = WorkManagerScanController(wm, ScanProgressBus())
        runBlocking { controller.requestAndAwait(timeoutMs = 20_000) }
        val states = wm.getWorkInfosForUniqueWork(LibraryScanWorker.UNIQUE_NAME).get().map { it.state }
        assertEquals(listOf(WorkInfo.State.SUCCEEDED), states)
    }
}
