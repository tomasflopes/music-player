package dev.tomasflopes.musicplayer.playback

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.queue.Steering

data class RefillSignal(
    val seed: RefillSeed,
    val nonManualAhead: Int,
    val queued: List<SongRef>,
    val lastArtists: List<ArtistId>,
    val epoch: Int,
    val steering: Steering? = null,
    val current: SongId? = null,
)
