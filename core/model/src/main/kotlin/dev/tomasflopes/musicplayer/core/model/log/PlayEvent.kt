package dev.tomasflopes.musicplayer.core.model.log

import dev.tomasflopes.musicplayer.core.model.SongId

data class PlayEvent(
    val songId: SongId,
    val startedAtEpochMs: Long,
    val listenedMs: Long,
    val songDurationMs: Long,
    val endedBy: EndedBy,
    val source: PlaySource,
    val startedBy: StartedBy,
    val shuffle: Boolean,
    val mixId: Long? = null,
    val playlistId: Long? = null,
)
