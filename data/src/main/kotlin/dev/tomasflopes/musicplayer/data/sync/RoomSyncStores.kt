package dev.tomasflopes.musicplayer.data.sync

import androidx.room.withTransaction
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.sync.RecentlyAddedDates
import dev.tomasflopes.musicplayer.core.sync.ReviewItem
import dev.tomasflopes.musicplayer.core.sync.ReviewStore
import dev.tomasflopes.musicplayer.core.sync.SyncPaths
import dev.tomasflopes.musicplayer.core.sync.SyncRecord
import dev.tomasflopes.musicplayer.core.sync.SyncedFileStore
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import dev.tomasflopes.musicplayer.data.db.entity.PhoneOnlyReviewEntity
import dev.tomasflopes.musicplayer.data.db.entity.SyncedFileEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Locale

/** SQLite caps bound variables per statement; stay well under the oldest limit (999). */
private const val CHUNK = 500
private const val MS_PER_SECOND = 1000L

class RoomSyncedFileStore(
    private val db: MusicDatabase,
) : SyncedFileStore {
    private val dao = db.syncedFileDao()

    override suspend fun all(): List<SyncRecord> =
        dao.all().map {
            SyncRecord(it.path, it.size, it.modifiedMs, it.firstSeenMs, it.syncedAt, it.downloaded, it.dateApplied)
        }

    override suspend fun record(records: List<SyncRecord>) {
        val rows =
            records.map {
                SyncedFileEntity(
                    it.path,
                    SyncPaths.key(it.path),
                    it.size,
                    it.modifiedMs,
                    it.firstSeenMs,
                    it.syncedAt,
                    it.downloaded,
                    it.dateApplied,
                )
            }
        db.withTransaction { rows.chunked(CHUNK).forEach { dao.upsert(it) } }
    }

    override suspend fun forget(paths: List<String>) {
        db.withTransaction { paths.chunked(CHUNK).forEach { dao.delete(it) } }
    }
}

class RoomReviewStore(
    private val db: MusicDatabase,
    private val clock: () -> Long = System::currentTimeMillis,
) : ReviewStore {
    private val dao = db.phoneOnlyReviewDao()

    override fun observe(): Flow<List<ReviewItem>> =
        dao.observe().map { rows -> rows.map { ReviewItem(it.path, it.state == KEPT, it.markedAt) } }

    override suspend fun reopen(paths: List<String>) {
        db.withTransaction { paths.chunked(CHUNK).forEach { dao.reopen(it) } }
    }

    override suspend fun kept(): Set<String> = dao.inState(KEPT).mapTo(HashSet()) { it.path }

    override suspend fun pending(): Set<String> = dao.inState(PENDING).mapTo(HashSet()) { it.path }

    override suspend fun replacePending(
        paths: List<String>,
        now: Long,
    ) {
        db.withTransaction {
            val markedBefore = dao.inState(PENDING).associate { it.path to it.markedAt }
            dao.clearPending()
            paths.chunked(CHUNK).forEach { chunk ->
                dao.insertIfAbsent(chunk.map { PhoneOnlyReviewEntity(it, PENDING, markedBefore[it] ?: now) })
            }
        }
    }

    override suspend fun keep(paths: List<String>) {
        val now = clock()
        db.withTransaction {
            paths.chunked(CHUNK).forEach { c ->
                dao.upsert(c.map { PhoneOnlyReviewEntity(it, KEPT, now) })
            }
        }
    }

    override suspend fun forget(paths: List<String>) {
        db.withTransaction { paths.chunked(CHUNK).forEach { dao.delete(it) } }
    }

    private companion object {
        const val PENDING = "PENDING"
        const val KEPT = "KEPT"
    }
}

/** ADR 0129: the server's first-seen date goes only to songs that sync downloaded. */
class RoomRecentlyAddedDates(
    private val db: MusicDatabase,
    private val settings: SettingsRepository,
) : RecentlyAddedDates {
    override suspend fun applyFirstSeen(): Int {
        val root = settings.musicRoot.first()?.relativePath ?: return 0
        val synced = db.syncedFileDao()
        val scan = db.songScanDao()
        return db.withTransaction {
            val waiting = synced.awaitingDate()
            if (waiting.isEmpty()) return@withTransaction 0
            val songs = scan.knownSongs()
            val exact = songs.associate { it.path to it.id }
            val folded =
                HashMap<String, Long>().also { m ->
                    songs.forEach { m.putIfAbsent(it.path.lowercase(Locale.ROOT), it.id) }
                }
            val applied = mutableListOf<String>()
            for (record in waiting) {
                val at = root + record.path
                val id = exact[at] ?: folded[at.lowercase(Locale.ROOT)] ?: continue
                scan.setDateAdded(id, record.firstSeenMs / MS_PER_SECOND)
                applied += record.path
            }
            applied.chunked(CHUNK).forEach { synced.markApplied(it) }
            applied.size
        }
    }
}
