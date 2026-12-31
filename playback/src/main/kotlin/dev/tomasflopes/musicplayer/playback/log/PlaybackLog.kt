package dev.tomasflopes.musicplayer.playback.log

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.StartedBy
import dev.tomasflopes.musicplayer.playback.queue.PlayQueue

internal class PlaybackLog(
    private val recorder: PlayEventRecorder,
    private val queue: PlayQueue,
    private val durationOf: (SongId) -> Long,
    private val isPlaying: () -> Boolean,
) {
    private var awaitingFirstPlay = false

    fun started(startedBy: StartedBy) {
        awaitingFirstPlay = false
        val entry = queue.current ?: return
        recorder.started(entry, durationOf(entry.ref.songId), startedBy, queue.shuffled, isPlaying())
    }

    fun startedDuringFade(startedBy: StartedBy) {
        awaitingFirstPlay = false
        val entry = queue.current ?: return
        val duration = durationOf(entry.ref.songId)
        recorder.started(entry, duration, startedBy, queue.shuffled, playing = false, holdClock = true)
    }

    fun fadeEnded() = recorder.releaseHold(isPlaying())

    fun completed() = recorder.endedNaturally()

    fun stopped() = recorder.stopped()

    fun restarted() {
        recorder.stopped()
        started(StartedBy.NAV)
    }

    fun awaitFirstPlay() {
        awaitingFirstPlay = true
    }

    fun playingChanged(playing: Boolean) {
        if (playing && awaitingFirstPlay) started(StartedBy.AUTO)
        recorder.playingChanged(playing)
    }
}
