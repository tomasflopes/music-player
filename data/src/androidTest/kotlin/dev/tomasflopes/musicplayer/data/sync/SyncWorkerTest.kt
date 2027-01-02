package dev.tomasflopes.musicplayer.data.sync

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.Data
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import dev.tomasflopes.musicplayer.core.sync.ConfirmationKey
import dev.tomasflopes.musicplayer.core.sync.FakeLibrarySource
import dev.tomasflopes.musicplayer.core.sync.Fetched
import dev.tomasflopes.musicplayer.core.sync.InMemoryLibraryWriter
import dev.tomasflopes.musicplayer.core.sync.IndexResult
import dev.tomasflopes.musicplayer.core.sync.LastRun
import dev.tomasflopes.musicplayer.core.sync.LibraryRefresh
import dev.tomasflopes.musicplayer.core.sync.LibrarySource
import dev.tomasflopes.musicplayer.core.sync.LibrarySync
import dev.tomasflopes.musicplayer.core.sync.LocalFile
import dev.tomasflopes.musicplayer.core.sync.MediaIndexer
import dev.tomasflopes.musicplayer.core.sync.NetworkCheck
import dev.tomasflopes.musicplayer.core.sync.NetworkState
import dev.tomasflopes.musicplayer.core.sync.PendingDecision
import dev.tomasflopes.musicplayer.core.sync.PhoneInventory
import dev.tomasflopes.musicplayer.core.sync.PlanSummary
import dev.tomasflopes.musicplayer.core.sync.ProfileStaging
import dev.tomasflopes.musicplayer.core.sync.RecentlyAddedDates
import dev.tomasflopes.musicplayer.core.sync.ReportKind
import dev.tomasflopes.musicplayer.core.sync.SongDownloader
import dev.tomasflopes.musicplayer.core.sync.SourceFailure
import dev.tomasflopes.musicplayer.core.sync.SourceResult
import dev.tomasflopes.musicplayer.core.sync.StartResult
import dev.tomasflopes.musicplayer.core.sync.StyleStaging
import dev.tomasflopes.musicplayer.core.sync.SyncConfig
import dev.tomasflopes.musicplayer.core.sync.SyncMetaStore
import dev.tomasflopes.musicplayer.core.sync.SyncPaths
import dev.tomasflopes.musicplayer.core.sync.SyncPlanner
import dev.tomasflopes.musicplayer.core.sync.SyncRecord
import dev.tomasflopes.musicplayer.core.sync.SyncReport
import dev.tomasflopes.musicplayer.core.sync.SyncTokenStore
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import dev.tomasflopes.musicplayer.data.db.inMemoryDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.InputStream
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class SyncWorkerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var db: MusicDatabase
    private lateinit var prefs: DataStore<Preferences>
    private lateinit var file: File

    private val server = FakeLibrarySource()
    private val disk = InMemoryLibraryWriter()
    private var sourceCreated = 0
    private var network = NetworkState.UNMETERED
    private var free = Long.MAX_VALUE
    private var secret: String? = "made-up-token-1"

    private val tokens =
        object : SyncTokenStore {
            override val hasToken = MutableStateFlow(true)

            override suspend fun read() = secret

            override suspend fun save(token: String) = Unit

            override suspend fun clear() = Unit
        }

    @Before
    fun open() {
        db = inMemoryDatabase()
        file = File(context.cacheDir, "worker-${UUID.randomUUID()}.preferences_pb")
        prefs = PreferenceDataStoreFactory.create(scope = scope) { file }
    }

    @After
    fun close() {
        scope.cancel()
        db.close()
        file.delete()
    }

    private val settings get() = DataStoreSyncSettingsStore(prefs)
    private val status get() = DataStoreSyncStatusStore(prefs)

    private fun configure(
        enabled: Boolean = true,
        url: String? = "https://server",
        wifiOnly: Boolean = true,
    ) = runBlocking {
        settings.setEnabled(enabled)
        settings.setBaseUrl(url)
        settings.setWifiOnly(wifiOnly)
    }

    private var confirmReplacesAbove = SyncConfig().confirmReplacesAbove

    private fun worker(input: Map<String, String> = emptyMap()): SyncWorker {
        val config = SyncConfig(spareBytes = 1000, confirmReplacesAbove = confirmReplacesAbove)
        val indexer =
            object : MediaIndexer {
                override suspend fun refresh(path: String) = IndexResult.Indexed
            }
        val inventory =
            object : PhoneInventory {
                override suspend fun list() =
                    disk
                        .snapshot()
                        .filterKeys {
                            !it.endsWith(
                                SyncPaths.PARTIAL,
                            )
                        }.map { LocalFile(it.key, it.value.size.toLong()) }
            }
        val refresh =
            object : LibraryRefresh {
                override suspend fun scanAndWait() = Unit

                override fun request() = Unit
            }
        val staging =
            object : ProfileStaging {
                override suspend fun save(stream: InputStream) {
                    stream.readBytes()
                }

                override suspend fun importSaved() = 0
            }
        val dates =
            object : RecentlyAddedDates {
                override suspend fun applyFirstSeen() = 0
            }
        val styleStaging =
            object : StyleStaging {
                override suspend fun save(stream: InputStream) {
                    stream.readBytes()
                }

                override suspend fun importSaved() = 0
            }
        val meta =
            object : SyncMetaStore {
                override suspend fun stylesEtag(): String? = null

                override suspend fun setStylesEtag(etag: String?) = Unit

                override suspend fun profilesEtag(): String? = null

                override suspend fun setProfilesEtag(etag: String?) = Unit

                override suspend fun syncedRoot(): String? = null

                override suspend fun setSyncedRoot(root: String) = Unit
            }
        val engine =
            LibrarySync(
                disk,
                inventory,
                { SongDownloader(it, disk, indexer, chunkSize = 1024) },
                SyncPlanner(config),
                config,
                RoomSyncedFileStore(db),
                RoomReviewStore(db),
                dates,
                refresh,
                staging,
                styleStaging,
                meta,
                { free },
                { null },
                setOf(1),
                { 1000L },
            )
        val factory =
            object : WorkerFactory() {
                override fun createWorker(
                    appContext: Context,
                    workerClassName: String,
                    workerParameters: WorkerParameters,
                ): ListenableWorker =
                    SyncWorker(
                        appContext,
                        workerParameters,
                        settings,
                        tokens,
                        { network },
                        { free },
                        engine,
                        {
                            sourceCreated++
                            server as LibrarySource
                        },
                        status,
                        config,
                    )
            }
        return TestListenableWorkerBuilder<SyncWorker>(context)
            .setWorkerFactory(factory)
            .setInputData(workDataOf(*input.toList().toTypedArray()))
            .build()
    }

    private fun run(input: Map<String, String> = emptyMap()) = runBlocking { worker(input).doWork() }

    private fun last() = runBlocking { status.last.first() }

    private fun pending() = runBlocking { status.pending.first() }

    private fun serve(vararg names: String) {
        names.forEach { server.songs[it] = FakeLibrarySource.Song(ByteArray(3000) { b -> b.toByte() }, 5_000) }
        server.publish()
    }

    private fun key() =
        ConfirmationKey.of(
            null,
            ((runBlocking { server.manifest(null) } as SourceResult.Ok).value as Fetched.Changed).etag!!,
        )

    @Test
    fun everyCheckSavesItsReportAndTouchesNoNetwork() {
        serve("A/a.mp3")
        configure(enabled = false)
        run()
        assertEquals(ReportKind.DISABLED, last()?.outcome?.kind)
        configure(url = null)
        run()
        assertEquals(ReportKind.NOT_CONFIGURED, last()?.outcome?.kind)
        configure()
        secret = null
        run()
        assertEquals(ReportKind.NOT_CONFIGURED, last()?.outcome?.kind)
        secret = "made-up-token-1"
        network = NetworkState.NONE
        run()
        assertEquals(ReportKind.NO_NETWORK, last()?.outcome?.kind)
        network = NetworkState.METERED
        run()
        assertEquals(ReportKind.NEEDS_WIFI, last()?.outcome?.kind)
        network = NetworkState.UNMETERED
        free = 10
        run()
        assertEquals(ReportKind.STORAGE_LOW, last()?.outcome?.kind)
        assertEquals(0, sourceCreated)
        assertTrue(server.songCalls.isEmpty())
    }

    @Test
    fun firstSyncAsksThenCompletesWithTheKey() {
        configure()
        serve("A/a.mp3", "A/b.mp3")
        assertEquals(
            androidx.work.ListenableWorker.Result
                .success(),
            run(),
        )
        assertEquals(ReportKind.NEEDS_CONFIRMATION, last()?.outcome?.kind)
        val ask = pending() as PendingDecision.Confirm
        assertEquals(key(), ask.manifestKey)
        run(mapOf("confirmedManifest" to ask.manifestKey))
        assertEquals(ReportKind.COMPLETED, last()?.outcome?.kind)
        assertEquals(2, last()?.outcome?.new)
        assertNull(pending())
        assertEquals(2, disk.snapshot().size)
    }

    @Test
    fun shrinkRefusalSavesAllowShrink() {
        configure()
        runBlocking {
            RoomSyncedFileStore(db).record((1..20).map { SyncRecord("S/$it.mp3", 10, 1, 1, 1, true, true) })
        }
        serve("S/1.mp3", "S/2.mp3")
        run()
        assertEquals(ReportKind.REFUSED_SHRUNK, last()?.outcome?.kind)
        assertEquals(PendingDecision.AllowShrink(2, 20, key()), pending())
    }

    @Test
    fun anAllowedShrinkIsKeptInTheConfirmation() {
        configure()
        confirmReplacesAbove = 1
        runBlocking {
            RoomSyncedFileStore(db).record((1..20).map { SyncRecord("S/$it.mp3", 10, 1, 1, 1, true, true) })
            listOf("S/1.mp3", "S/2.mp3").forEach { path ->
                disk.writePartial(path, 1, false) { it.write(ByteArray(10)) }
                disk.commit(path, 1, 10)
            }
        }
        serve("S/1.mp3", "S/2.mp3")
        run(mapOf("allowShrinkFor" to key()))
        assertEquals(true, (pending() as PendingDecision.Confirm).shrinkAllowed)
    }

    @Test
    fun confirmAfterAnAllowedShrinkSendsBothAnswers() {
        configure()
        val inputs = mutableListOf<Data>()
        val (_, c) = controller(inputs)
        val ask = PendingDecision.Confirm(PlanSummary(0, 0, 2, 0, 0, 0), emptySet(), "k", shrinkAllowed = true)
        runBlocking {
            status.save(LastRun(1, SyncReport(ReportKind.NEEDS_CONFIRMATION)), ask)
            c.confirm("k")
        }
        assertEquals("k", inputs.first().getString(SyncWorker.CONFIRMED_MANIFEST))
        assertEquals("k", inputs.first().getString(SyncWorker.ALLOW_SHRINK_FOR))
    }

    @Test
    fun unreachableAndUnauthorizedSaveTheirReports() {
        configure()
        serve("A/a.mp3")
        server.failure = SourceFailure.Unreachable("no route")
        run()
        assertEquals(ReportKind.MANIFEST_UNREACHABLE, last()?.outcome?.kind)
        server.failure = SourceFailure.Unauthorized
        run()
        assertEquals(ReportKind.MANIFEST_UNAUTHORIZED, last()?.outcome?.kind)
        assertNull(pending())
    }

    @Test
    fun cancelledMidDownloadSavesLost() {
        configure()
        serve("A/a.mp3", "A/b.mp3")
        run(mapOf("confirmedManifest" to key()))
        server.songs["A/c.mp3"] = FakeLibrarySource.Song(ByteArray(5000), 5_000)
        server.publish()
        lateinit var job: kotlinx.coroutines.Job
        server.onBytesRead = { job.cancel() }
        runBlocking {
            job = launch(Dispatchers.Default) { worker(mapOf("confirmedManifest" to key())).doWork() }
            job.join()
        }
        assertEquals(ReportKind.LOST, last()?.outcome?.kind)
        assertNotNull(last())
    }

    private class HoldWorker(
        context: Context,
        params: WorkerParameters,
    ) : Worker(context, params) {
        override fun doWork(): Result = Result.retry()
    }

    private fun controller(inputs: MutableList<Data> = mutableListOf()): Pair<WorkManager, WorkManagerSyncController> {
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
                        ): ListenableWorker {
                            inputs += workerParameters.inputData
                            return HoldWorker(appContext, workerParameters)
                        }
                    },
                ).build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
        val wm = WorkManager.getInstance(context)
        return wm to WorkManagerSyncController(wm, settings, tokens, NetworkCheck { network }, status, root)
    }

    private val root = MutableStateFlow<String?>("tree:A")

    @Test
    fun aQuestionShowsOnlyInTheFolderItWasAskedIn() {
        val (_, c) = controller()
        val key = ConfirmationKey.of("tree:A", "e")
        val ask = PendingDecision.Confirm(PlanSummary(0, 12, 0, 0, 0, 0), emptySet(), key)
        runBlocking {
            status.save(LastRun(1, SyncReport(ReportKind.NEEDS_CONFIRMATION)), ask)
            assertEquals(ask, c.status.first().pending)
            root.value = "tree:B"
            assertNull(c.status.first().pending)
            root.value = "tree:A"
            assertEquals(ask, c.status.first().pending)
        }
    }

    private fun works(wm: WorkManager) =
        wm.getWorkInfosForUniqueWork(SyncWorker.UNIQUE_NAME).get().filter { it.state == WorkInfo.State.ENQUEUED }

    @Test
    fun syncNowTwiceGivesOneWorkAndAlreadyRunning() {
        configure()
        val (wm, c) = controller()
        runBlocking {
            assertEquals(StartResult.Started, c.syncNow())
            assertEquals(StartResult.AlreadyRunning, c.syncNow())
            assertEquals(1, works(wm).size)
            assertTrue(c.status.first().running)
        }
    }

    @Test
    fun syncNowOnMobileDataWithWifiOnlyIsBlockedAndEnqueuesNothing() {
        configure(wifiOnly = true)
        network = NetworkState.METERED
        val (wm, c) = controller()
        runBlocking {
            val r = c.syncNow() as StartResult.Blocked
            assertEquals(ReportKind.NEEDS_WIFI, r.report.kind)
        }
        assertTrue(wm.getWorkInfosForUniqueWork(SyncWorker.UNIQUE_NAME).get().isEmpty())
    }
}
