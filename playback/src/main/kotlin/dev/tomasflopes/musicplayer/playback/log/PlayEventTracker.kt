package dev.tomasflopes.musicplayer.playback.log

import dev.tomasflopes.musicplayer.core.model.log.EndedBy
import dev.tomasflopes.musicplayer.core.model.log.PlayEvent
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.log.StartedBy
import dev.tomasflopes.musicplayer.playback.queue.QueueEntry

fun monotonicMs(): Long = System.nanoTime() / NANOS_PER_MS

private const val NANOS_PER_MS = 1_000_000L

class PlayEventTracker(
    private val wallMs: () -> Long,
    private val monoMs: () -> Long,
) {
    private var active: Active? = null

    fun onStarted(
        entry: QueueEntry,
        durationMs: Long,
        startedBy: StartedBy,
        shuffle: Boolean,
        playing: Boolean = false,
        holdClock: Boolean = false,
    ): PlayEvent? {
        val finished = finish(EndedBy.SKIPPED)
        val running = playing && !holdClock
        val now = monoMs()
        val wallNow = wallMs()
        active =
            Active(
                entry = entry,
                startedAtMs = wallNow,
                durationMs = durationMs.coerceAtLeast(0),
                startedBy = startedBy,
                shuffle = shuffle,
                playingSinceMs = if (running) now else null,
                playingSinceWallMs = if (running) wallNow else null,
                held = holdClock,
            )
        return finished
    }

    fun onPlayingChanged(isPlaying: Boolean) {
        val current = active ?: return
        val now = monoMs()
        if (isPlaying && current.playingSinceMs == null && !current.held) {
            current.playingSinceMs = now
            current.playingSinceWallMs = wallMs()
        }
        if (!isPlaying) current.stopListening(now)
    }

    fun releaseHold(playing: Boolean) {
        val current = active ?: return
        current.held = false
        if (playing && current.playingSinceMs == null) {
            current.playingSinceMs = monoMs()
            current.playingSinceWallMs = wallMs()
        }
    }

    fun onEndedNaturally(): PlayEvent? = finish(EndedBy.COMPLETED, completed = true)

    fun onStopped(): PlayEvent? = finish(EndedBy.STOPPED)

    fun pending(): PendingPlay? = active?.pending()

    private fun finish(
        endedBy: EndedBy,
        completed: Boolean = false,
    ): PlayEvent? {
        val current = active ?: return null
        active = null
        return current.event(endedBy, monoMs(), completed)
    }

    private class Active(
        val entry: QueueEntry,
        val startedAtMs: Long,
        val durationMs: Long,
        val startedBy: StartedBy,
        val shuffle: Boolean,
        var listenedMs: Long = 0,
        var playingSinceMs: Long? = null,
        var playingSinceWallMs: Long? = null,
        var held: Boolean = false,
    ) {
        fun stopListening(now: Long) {
            val since = playingSinceMs ?: return
            listenedMs += (now - since).coerceAtLeast(0)
            playingSinceMs = null
            playingSinceWallMs = null
        }

        private fun listenedAt(now: Long): Long {
            val running = playingSinceMs?.let { (now - it).coerceAtLeast(0) } ?: 0
            return listenedMs + running
        }

        fun pending() = PendingPlay(row(EndedBy.STOPPED, listenedMs), playingSinceWallMs)

        fun event(
            endedBy: EndedBy,
            now: Long,
            completed: Boolean = false,
        ) = row(endedBy, if (completed) durationMs else listenedAt(now))

        private fun row(
            endedBy: EndedBy,
            listened: Long,
        ) = PlayEvent(
            songId = entry.ref.songId,
            startedAtEpochMs = startedAtMs,
            listenedMs = listened,
            songDurationMs = durationMs,
            endedBy = endedBy,
            source = if (entry.manual) PlaySource.QUEUE else entry.source,
            startedBy = startedBy,
            shuffle = shuffle,
            mixId = if (entry.manual) null else entry.mixId,
            playlistId = if (entry.manual) null else entry.playlistId,
        )
    }
}
