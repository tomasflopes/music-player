package dev.tomasflopes.musicplayer.core.model.queue

sealed interface RefillSeed {
    data class Mix(
        val id: Long,
    ) : RefillSeed

    data class Song(
        val id: Long,
    ) : RefillSeed

    data class Lane(
        val day: LaneDay,
    ) : RefillSeed

    data class ArtistMix(
        val artistId: Long,
    ) : RefillSeed

    data object Discover : RefillSeed

    data object Shuffle : RefillSeed
}
