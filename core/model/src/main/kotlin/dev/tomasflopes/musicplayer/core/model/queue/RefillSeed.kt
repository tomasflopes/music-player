package dev.tomasflopes.musicplayer.core.model.queue

/**
 * What a queue refills from (ADR 0078, 0116): a saved mix or one song chosen from Search, which every non-manual entry
 * carries so a restored queue keeps extending; or [Discover] and [Shuffle], which the queue works out from what it
 * holds (a Discover entry last, or shuffle on), so they need nothing stored.
 */
sealed interface RefillSeed {
    data class Mix(
        val id: Long,
    ) : RefillSeed

    data class Song(
        val id: Long,
    ) : RefillSeed

    /** A sound lane on one day (ADR 0156, 0157). */
    data class Lane(
        val day: LaneDay,
    ) : RefillSeed

    /** The last automatic song came from Discover: the next unheard songs follow. */
    data object Discover : RefillSeed

    /** A shuffled queue with no other seed: songs from the whole library follow, weighted by taste. */
    data object Shuffle : RefillSeed
}
