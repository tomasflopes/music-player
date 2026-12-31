package dev.tomasflopes.musicplayer.playback

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.PlaySource

data class QueueContent(
    val songs: List<SongId>,
    val sources: Set<PlaySource>,
)
