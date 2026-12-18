package dev.tomasflopes.musicplayer.debug.writespike

import android.content.Context
import android.content.IntentSender
import android.provider.DocumentsContract.Document
import android.provider.MediaStore
import androidx.work.WorkInfo
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tomasflopes.musicplayer.data.analysis.WorkManagerAnalysisScheduler
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import dev.tomasflopes.musicplayer.data.scan.LibraryScanWorker
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** Reads through the SAF grant: it sees every file, `.partial` ones too, whatever access the candidate has. */
class SafSpikeDisk
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val tree: SafTree,
        private val folder: SpikeFolder,
    ) : SpikeDisk {
        override suspend fun files(): List<String> = tree.walk(SpikeFolder.PATH).map(folder::checkStoragePath)

        override suspend fun fingerprint(path: String): Fingerprint =
            withContext(Dispatchers.IO) { open(path).use { it.fingerprint() } }

        override suspend fun stat(path: String): FileStat =
            withContext(Dispatchers.IO) {
                val columns = arrayOf(Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED)
                val uri = tree.uri(folder.check(path))
                checkNotNull(context.contentResolver.query(uri, columns, null, null, null)).use {
                    check(it.moveToFirst()) { "No document: $path" }
                    FileStat(size = it.getLong(0), modifiedMs = it.getLong(1))
                }
            }

        private fun open(path: String) =
            checkNotNull(context.contentResolver.openInputStream(tree.uri(folder.check(path))))

        override suspend fun read(path: String): ByteArray =
            withContext(Dispatchers.IO) { open(path).use { it.readBytes() } }
    }

/** The runner asks here; the activity launches the screen and answers. */
@Singleton
class ConsentBroker
    @Inject
    constructor() : ConsentHost {
        class Request(
            val sender: IntentSender,
        ) {
            val result = CompletableDeferred<ConsentResult>()
        }

        val requests = Channel<Request>(Channel.UNLIMITED)

        override suspend fun show(sender: IntentSender): ConsentResult {
            val request = Request(sender)
            requests.send(request)
            return request.result.await()
        }
    }

class MediaStoreSpikeIndex
    @Inject
    constructor(
        private val rows: MediaRows,
    ) : MediaIndex {
        override suspend fun count() = withContext(Dispatchers.IO) { rows.count() }

        override suspend fun await(expected: Map<String, Long?>) =
            withContext(Dispatchers.IO) {
                val start = TimeSource.Monotonic.markNow()
                while (true) {
                    val sizes = rows.all().associate { it.path to it.size }
                    if (expected.all { (path, size) -> sizes[path] == size }) return@withContext start.elapsedNow()
                    if (start.elapsedNow() > LIMIT) break
                    delay(POLL)
                }
                null
            }

        override suspend fun row(path: String) = withContext(Dispatchers.IO) { rows.state(path) }

        private companion object {
            val LIMIT = 120.seconds
            val POLL = 100.milliseconds
        }
    }

class AppBackgroundWork
    @Inject
    constructor(
        private val workManager: WorkManager,
    ) : BackgroundWork {
        override suspend fun quiet() {
            NAMES.forEach { workManager.cancelUniqueWork(it) }
            while (running().isNotEmpty()) delay(POLL)
        }

        override suspend fun running(): Set<String> =
            NAMES
                .filter { name ->
                    val infos = workManager.getWorkInfosForUniqueWorkFlow(name).first()
                    infos.any { it.state == WorkInfo.State.RUNNING }
                }.toSet()

        private companion object {
            val NAMES = listOf(LibraryScanWorker.UNIQUE_NAME, WorkManagerAnalysisScheduler.UNIQUE_NAME)
            val POLL = 100.milliseconds
        }
    }

/** Reads `song` and `play_event`; writes nothing. */
class DbLibraryProbe
    @Inject
    constructor(
        private val db: MusicDatabase,
        private val folder: SpikeFolder,
    ) : LibraryProbe {
        override suspend fun song(path: String): SongSnapshot? =
            withContext(Dispatchers.IO) {
                db
                    .query(
                        "SELECT id, title, date_added, media_store_id, in_library, " +
                            "(SELECT COUNT(*) FROM play_event WHERE song_id = song.id), " +
                            "file_size, file_modified, duration_ms " +
                            "FROM song WHERE volume_name = ? AND path = ?",
                        arrayOf(MediaStore.VOLUME_EXTERNAL_PRIMARY, folder.check(path)),
                    ).use {
                        if (!it.moveToFirst()) return@use null
                        var column = 0
                        SongSnapshot(
                            id = it.getLong(column++),
                            title = it.getString(column++),
                            dateAdded = it.getLong(column++),
                            mediaStoreId = it.getLong(column++),
                            inLibrary = it.getInt(column++) != 0,
                            plays = it.getInt(column++),
                            fileSize = it.getLong(column++),
                            fileModified = it.getLong(column++),
                            durationMs = it.getLong(column),
                        )
                    }
            }
    }
