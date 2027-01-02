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
import dev.tomasflopes.musicplayer.core.sync.InMemoryReviewStore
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
import dev.tomasflopes.musicplayer.core.sync.SongDownloader
import dev.tomasflopes.musicplayer.core.sync.StyleStaging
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
import dev.tomasflopes.musicplayer.data.styles.StyleFile
import dev.tomasflopes.musicplayer.data.styles.StyleFileReader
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

    private val reviews = InMemoryReviewStore()
    private var stylesEtag: String? = null
    private val importedStyles = mutableListOf<StyleFile>()
    private val styleStaging =
        object : StyleStaging {
            private var saved = ByteArray(0)

            override suspend fun save(stream: InputStream) {
                saved = stream.readBytes()
            }

            override suspend fun importSaved(): Int {
                val file = StyleFileReader.read(saved.inputStream())
                importedStyles += file
                return file.songs.size
            }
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
                styleStaging,
                object : SyncMetaStore {
                    override suspend fun stylesEtag() = this@SyncWorkerEndToEndTest.stylesEtag

                    override suspend fun setStylesEtag(etag: String?) {
                        this@SyncWorkerEndToEndTest.stylesEtag = etag
                    }

                    override suspend fun profilesEtag(): String? = null

                    override suspend fun setProfilesEtag(etag: String?) = Unit

                    override suspend fun syncedRoot(): String? = null

                    override suspend fun setSyncedRoot(root: String) = Unit
                },
                { Long.MAX_VALUE },
                { null },
                setOf(1),
                { 1000L },
            )
        val settingsStore =
            object : SyncSettingsStore {
                override val settings = this@SyncWorkerEndToEndTest.settings

                override suspend fun setEnabled(enabled: Boolean) = Unit

                override suspend fun setBaseUrl(baseUrl: String?) = Unit

                override suspend fun setWifiOnly(wifiOnly: Boolean) = Unit

                override suspend fun setAddMusicPage(page: String?) = Unit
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
                    appContext: Context,
                    workerClassName: String,
                    workerParameters: WorkerParameters,
                ): ListenableWorker =
                    SyncWorker(appContext, workerParameters, settingsStore, tokens, {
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

    private fun confirmedSync() {
        run()
        pending.value?.let { run(mapOf("confirmedManifest" to (it as PendingDecision.Confirm).manifestKey)) }
        assertEquals(ReportKind.COMPLETED, last.value?.outcome?.kind)
    }

    @Test
    fun stylesAreImportedWhenNewAndNotWhenUnchanged() {
        server.setStyles(
            """{"version":1,"styles":[{"id":11,"name":"Made up"}],"songs":[{"p":"A/a.mp3","s":11,"m":0.5}]}""",
        )
        confirmedSync()
        confirmedSync()
        assertEquals(1, importedStyles.size)
        assertEquals(
            "A/a.mp3",
            importedStyles
                .single()
                .songs
                .single()
                .path,
        )
        assertEquals(false, last.value?.outcome?.stylesFailed)
    }

    @Test
    fun aServerWithoutStylesSyncsWithoutAMessage() {
        confirmedSync()
        assertEquals(0, importedStyles.size)
        assertEquals(false, last.value?.outcome?.stylesFailed)
    }

    @Test
    fun brokenStylesAreReportedAndTheSongsStillSync() {
        server.setStyles("""{"version":2,"styles":[],"songs":[]}""")
        confirmedSync()
        assertEquals(true, last.value?.outcome?.stylesFailed)
        assertNull(stylesEtag)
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
