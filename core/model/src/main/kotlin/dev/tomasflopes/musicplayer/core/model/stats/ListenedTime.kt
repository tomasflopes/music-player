package dev.tomasflopes.musicplayer.core.model.stats

object ListenedTime {
    const val MAX_SONG_MS: Long = 4L * 60 * 60 * 1000

    fun countedMs(
        listenedMs: Long,
        songDurationMs: Long,
    ): Long =
        if (listenedMs <= 0 || songDurationMs <= 0 || songDurationMs > MAX_SONG_MS) {
            0L
        } else {
            minOf(listenedMs, songDurationMs)
        }
}
