package dev.tomasflopes.musicplayer.shuffle

import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.playback.PlayRequest
import dev.tomasflopes.musicplayer.playback.PlaybackController

/** Every song once, in a random order; does nothing while the library is empty. */
suspend fun PlaybackController.shuffleAll(songs: SongReader) {
    val refs = songs.allSongRefs()
    if (refs.isEmpty()) return
    play(PlayRequest(refs, 0, shuffle = true, PlaySource.SHUFFLE_ALL, picked = false))
}
