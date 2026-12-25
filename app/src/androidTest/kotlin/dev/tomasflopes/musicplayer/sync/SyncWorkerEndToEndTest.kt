package dev.tomasflopes.musicplayer.sync

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import dev.tomasflopes.musicplayer.core.sync.FakeLibraryServer
import dev.tomasflopes.musicplayer.core.sync.InMemoryLibraryWriter
import dev.tomasflopes.musicplayer.core.sync.IndexResult
import dev.tomasflopes.musicplayer.core.sync.LastRun
import dev.tomasflopes.musicplayer.core.sync.LibraryRefresh
import dev.tomasflopes.musicplayer.core.sync.LibrarySync
import dev.tomasflopes.musicplayer.core.sync.LocalFile
import dev.tomasflopes.musicplayer.core.sync.MediaIndexer
import dev.tomasflopes.musicplayer.core.sync.NetworkState
import dev.tomasflopes.musicplayer.core.sync.PendingDecision
import dev.tomasflopes.musicplayer.core.sync.PhoneInventory
import dev.tomasflopes.musicplayer.core.sync.ProfileStaging
import dev.tomasflopes.musicplayer.core.sync.RecentlyAddedDates
import dev.tomasflopes.musicplayer.core.sync.ReportKind
import dev.tomasflopes.musicplayer.core.sync.ReviewStore
import dev.tomasflopes.musicplayer.core.sync.SongDownloader
import dev.tomasflopes.musicplayer.core.sync.SyncConfig
import dev.tomasflopes.musicplayer.core.sync.SyncMetaStore
import dev.tomasflopes.musicplayer.core.sync.SyncPaths
import dev.tomasflopes.musicplayer.core.sync.SyncPlanner
import dev.tomasflopes.musicplayer.core.sync.SyncRecord
import dev.tomasflopes.musicplayer.core.sync.SyncSettings
import dev.tomasflopes.musicplayer.core.sync.SyncSettingsStore
import dev.tomasflopes.musicplayer.core.sync.SyncStatusStore
import dev.tomasflopes.musicplayer.core.sync.SyncTokenStore
import dev.tomasflopes.musicplayer.core.sync.SyncedFileStore
import dev.tomasflopes.musicplayer.data.sync.SyncWorker
import dev.tomasflopes.musicplayer.di.SyncModule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.InputStream

/** The real worker, the real HTTP source on the sync client, and a fake server on loopback. */
@RunWith(AndroidJUnit4::class)
class SyncWorkerEndToEndTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val server = FakeLibraryServer()
    private val disk = InMemoryLibraryWriter()
    private val settings = MutableStateFlow(SyncSettings())
    private val last = MutableStateFlow<LastRun?>(null)
    private val pending = MutableStateFlow<PendingDecision?>(null)
    private var token = server.token
    private val songBytes = ByteArray(5000) { (it * 7).toByte() }

    @Before
    fun serve() {
        server.put("A/a.mp3", songBytes, 5_000)
        server.publish()
        settings.value = SyncSettings(enabled = true, baseUrl = server.baseUrl, wifiOnly = false)
    }

    @After
    fun close() = server.close()

    private val synced =
        object : SyncedFileStore {
            val rows = LinkedHashMap<String, SyncRecord>()

            override suspend fun all() = rows.values.toList()

            override suspend fun record(records: List<SyncRecord>) = records.forEach { rows[it.path] = it }

            override suspend fun forget(paths: List<String>) = paths.forEach { rows.remove(it) }
        }

    private val reviews =
        object : ReviewStore {
            override suspend fun kept() = emptySet<String>()

            override suspend fun pending() = emptySet<String>()

            override suspend fun replacePending(
                paths: List<String>,
                now: Long,
            ) = Unit

            override suspend fun keep(paths: List<String>) = Unit

            override suspend fun forget(paths: List<String>) = Unit
        }

    private fun worker(input: Map<String, String> = emptyMap()): SyncWorker {
        val config = SyncConfig(spareBytes = 1000)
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
        val engine =
            LibrarySync(
                disk,
                inventory,
                { SongDownloader(it, disk, indexer, chunkSize = 1024) },
                SyncPlanner(config),
                config,
                synced,
                reviews,
                object : RecentlyAddedDates {
                    override suspend fun applyFirstSeen() = 0
                },
                object : LibraryRefresh {
                    override suspend fun scanAndWait() = Unit

                    override fun request() = Unit
                },
                object : ProfileStaging {
                    override suspend fun save(stream: InputStream) {
                        stream.readBytes()
                    }

                    override suspend fun importSaved() = 0
                },
                object : SyncMetaStore {
                    override suspend fun profilesEtag(): String? = null

                    override suspend fun setProfilesEtag(etag: String?) = Unit

                    override suspend fun syncedRoot(): String? = null

                    override suspend fun setSyncedRoot(root: String) = Unit
                },
                { Long.MAX_VALUE },
                { null },
                { 1000L },
            )
        val settingsStore =
            object : SyncSettingsStore {
                override val settings = this@SyncWorkerEndToEndTest.settings

                override suspend fun setEnabled(enabled: Boolean) = Unit

                override suspend fun setBaseUrl(baseUrl: String?) = Unit

                override suspend fun setWifiOnly(wifiOnly: Boolean) = Unit
            }
        val tokens =
            object : SyncTokenStore {
                override val hasToken = MutableStateFlow(true)

                override suspend fun read() = token

                override suspend fun save(token: String) = Unit

                override suspend fun clear() = Unit
            }
        val statusStore =
            object : SyncStatusStore {
                override val last = this@SyncWorkerEndToEndTest.last
                override val pending = this@SyncWorkerEndToEndTest.pending

                override suspend fun save(
                    last: LastRun,
                    pending: PendingDecision?,
                ) {
                    this@SyncWorkerEndToEndTest.last.value = last
                    this@SyncWorkerEndToEndTest.pending.value = pending
                }
            }
        val sources = SyncModule.librarySourceFactory(SyncModule.syncHttpClient())
        val factory =
            object : WorkerFactory() {
                override fun createWorker(
                    c: Context,
                    n: String,
                    p: WorkerParameters,
                ): ListenableWorker =
                    SyncWorker(c, p, settingsStore, tokens, {
                        NetworkState.UNMETERED
                    }, { Long.MAX_VALUE }, engine, sources, statusStore, config)
            }
        return TestListenableWorkerBuilder<SyncWorker>(context)
            .setWorkerFactory(factory)
            .setInputData(workDataOf(*input.toList().toTypedArray()))
            .build()
    }

    private fun run(input: Map<String, String> = emptyMap()) = runBlocking { worker(input).doWork() }

    @Test
    fun firstSyncAsksThenConfirmingDownloadsTheServersBytes() {
        run()
        val ask = pending.value as PendingDecision.Confirm
        assertEquals(ReportKind.NEEDS_CONFIRMATION, last.value?.outcome?.kind)
        run(mapOf("confirmedManifest" to ask.manifestKey))
        assertEquals(ReportKind.COMPLETED, last.value?.outcome?.kind)
        assertNull(pending.value)
        assertArrayEquals(songBytes, disk.snapshot().getValue("A/a.mp3"))
    }

    @Test
    fun anUnreachableAddressSaysTailscaleWithinTenSeconds() {
        settings.value = settings.value.copy(baseUrl = "https://127.0.0.1:1")
        val start = System.currentTimeMillis()
        run()
        assertTrue(System.currentTimeMillis() - start < 10_000)
        assertEquals(ReportKind.MANIFEST_UNREACHABLE, last.value?.outcome?.kind)
    }

    @Test
    fun aWrongTokenSaysTheTokenWasRefused() {
        token = "wrong-made-up-token"
        run()
        assertEquals(ReportKind.MANIFEST_UNAUTHORIZED, last.value?.outcome?.kind)
    }
}
