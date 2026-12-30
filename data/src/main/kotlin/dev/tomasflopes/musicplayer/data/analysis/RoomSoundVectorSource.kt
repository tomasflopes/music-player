package dev.tomasflopes.musicplayer.data.analysis

import android.os.SystemClock
import android.util.Log
import dev.tomasflopes.musicplayer.core.analysis.ProfileBlobCodec
import dev.tomasflopes.musicplayer.core.analysis.RawSoundProfile
import dev.tomasflopes.musicplayer.core.analysis.SoundProfiler
import dev.tomasflopes.musicplayer.core.analysis.SoundVectorizer
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.data.BuildConfig
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import dev.tomasflopes.musicplayer.data.db.dao.SoundStamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The sound space over Room (ADR 0069). One query reads only `song_id` and the first 132 bytes of each current
 * profile of an in-library song (ADR 0058); the vectorizer normalises over exactly those songs. The space is kept
 * while the [SoundStamp] of those rows stays the same and is built again by the first call after it changed
 * (ADR 0140). Nothing observes the table: a space is only built when somebody asks for one.
 */
@Singleton
class RoomSoundVectorSource
    @Inject
    constructor(
        private val db: MusicDatabase,
        private val profiler: SoundProfiler,
    ) : SoundVectorSource {
        private val vectorizer = SoundVectorizer()
        private val lock = Mutex()

        private var cached: Pair<SoundStamp, SoundSpace>? = null
        private var stampTimeLogged = false
        private var buildTimeLogged = false

        override suspend fun space(): SoundSpace =
            lock.withLock {
                // Read before the rows: a write in between costs one extra rebuild, never a stale space.
                val start = SystemClock.elapsedRealtime()
                val stamp = db.soundProfileDao().soundStamp(profiler.version)
                if (!stampTimeLogged) stampTimeLogged = logTime("stamp", start)
                cached?.takeIf { it.first == stamp }?.second ?: rebuild(stamp)
            }

        private suspend fun rebuild(stamp: SoundStamp): SoundSpace {
            val start = SystemClock.elapsedRealtime()
            val space = build()
            if (!buildTimeLogged) buildTimeLogged = logTime("rebuild of ${space.size} songs", start)
            cached = stamp to space
            return space
        }

        private fun logTime(
            what: String,
            start: Long,
        ): Boolean {
            if (BuildConfig.DEBUG) Log.d(TAG, "$what took ${SystemClock.elapsedRealtime() - start} ms")
            return true
        }

        private suspend fun build(): SoundSpace {
            val rows = db.soundProfileDao().soundHeads(profiler.version)
            return withContext(Dispatchers.Default) {
                vectorizer.vectorize(rows.map { RawSoundProfile(it.songId, ProfileBlobCodec.decodeFixed(it.head)) })
            }
        }

        private companion object {
            const val TAG = "SoundVectorSource"
        }
    }
