package dev.tomasflopes.musicplayer.radio

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.playback.PlayRequest

internal fun radioRequest(batch: List<Song>) =
    PlayRequest(
        songs = batch.map { it.ref },
        startIndex = 0,
        shuffle = false,
        source = PlaySource.RADIO,
        picked = true,
    )
