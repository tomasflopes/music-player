package dev.tomasflopes.musicplayer.data.analysis

import androidx.room.InvalidationTracker
import androidx.room.withTransaction
import dev.tomasflopes.musicplayer.core.analysis.ActiveProfilerVersion
import dev.tomasflopes.musicplayer.core.analysis.ActiveVersionRule
import dev.tomasflopes.musicplayer.core.analysis.CoverageGroup
import dev.tomasflopes.musicplayer.core.analysis.ProfilerVersions
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The active profiler version over Room (ADR 0149). The coverage query runs again only after `song` or
 * `sound_profile` changed; with one readable version no query runs at all.
 */
@Singleton
class RoomProfileRollout
    @Inject
    constructor(
        private val db: MusicDatabase,
        private val versions: ProfilerVersions,
        private val store: ProfileRolloutStore,
    ) : ActiveProfilerVersion {
        private val rule = ActiveVersionRule()
        private val single = versions.readable.size == 1
        private val changes = AtomicLong()
        private val lock = Mutex()
        private var cached: Pair<Long, Int>? = null
        private var watching = false

        override suspend fun current(): Int {
            if (single) return versions.own
            return lock.withLock {
                watch()
                // Read before the query: a write in between costs one more query, never a stale answer.
                val seen = changes.get()
                cached?.takeIf { it.first == seen }?.second ?: compute().also { cached = seen to it }
            }
        }

        /** [current] without waiting for Room to report the last write. */
        suspend fun refresh(): Int {
            changes.incrementAndGet()
            return current()
        }

        override fun observe(): Flow<Int> =
            if (single) {
                flowOf(versions.own)
            } else {
                db.invalidationTracker
                    .createFlow(*TABLES)
                    .map { refresh() }
                    .distinctUntilChanged()
            }

        /**
         * Once a newer version is active, deletes in one transaction the older rows of the songs that have a current
         * one of it, and remembers the switch: the rows kept for other songs must not bring the old version back.
         */
        suspend fun removeSuperseded() {
            if (single) return
            // First, so that no reader asks for the version whose rows are about to go.
            refresh()
            val switched =
                db.withTransaction {
                    val active = active(coverage())
                    active.takeIf { db.soundProfileDao().deleteProfilesOlderThan(it) > 0 }
                }
            switched?.let { store.switched(it) }
            refresh()
        }

        private suspend fun compute(): Int = active(coverage())

        private suspend fun coverage(): List<CoverageGroup> =
            db.soundProfileDao().coverage(versions.readable.toList()).map { row ->
                CoverageGroup(
                    row.versions
                        .split(',')
                        .map { it.toInt() }
                        .toSet(),
                    row.songs,
                )
            }

        private suspend fun active(coverage: List<CoverageGroup>): Int =
            rule.active(versions.readable, coverage, db.soundProfileDao().librarySize(), store.switchedTo())

        private suspend fun watch() {
            if (watching) return
            withContext(Dispatchers.IO) {
                db.invalidationTracker.addObserver(
                    object : InvalidationTracker.Observer(TABLES) {
                        override fun onInvalidated(tables: Set<String>) {
                            changes.incrementAndGet()
                        }
                    },
                )
            }
            watching = true
        }

        private companion object {
            val TABLES = arrayOf("song", "sound_profile")
        }
    }
