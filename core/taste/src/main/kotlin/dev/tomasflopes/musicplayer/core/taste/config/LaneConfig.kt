package dev.tomasflopes.musicplayer.core.taste.config

import dev.tomasflopes.musicplayer.core.model.queue.LaneDay

/**
 * One sound lane (ADR 0155). [centre] is the seven values of a `SoundSpace` in `SoundVectorizer.NAMES` order, already
 * weighted, then the loudness level.
 */
data class Lane(
    val id: Int,
    val name: String,
    val centre: List<Double>,
)

/** Numbers of the sound lanes (ADR 0155, 0156). */
data class LaneConfig(
    val lanes: List<Lane> = DEFAULT_LANES,
    /** The profiler version the centres belong to; with another active version there are no lanes. */
    val profilerVersion: Int = 1,
    val minDurationMs: Long = 90_000,
    val maxDurationMs: Long = 600_000,
    /** A lane with fewer songs has no mix. */
    val minSongs: Int = 100,
    val enjoyedSeeds: Int = 2,
    val seeds: Int = 4,
    /** Distinct seeds are drawn from this many songs with the largest margin. */
    val distinctPool: Int = 300,
    /** Enjoyed seeds are drawn from this share of the lane, largest margin first. */
    val enjoyedPoolShare: Double = 0.5,
    /** The share of a song that must have been listened to for it to count as enjoyed. */
    val enjoyedListenedShare: Double = 0.5,
    /** Days in one rotation cycle; in each, every lane rests once. */
    val cycleDays: Int = 3,
) {
    init {
        require(lanes.map { it.id } == (1..LaneDay.LANE_COUNT).toList()) { "lanes must have the ids 1.." }
        require(lanes.all { it.centre.size == CENTRE_SIZE }) { "a centre has $CENTRE_SIZE values" }
        require(minDurationMs in 0..maxDurationMs) { "duration limits out of order" }
        require(minSongs >= 0 && distinctPool >= 0) { "counts must not be negative" }
        require(seeds >= 1 && enjoyedSeeds in 0..seeds) { "enjoyedSeeds must be in 0..seeds" }
        require(enjoyedPoolShare in 0.0..1.0 && enjoyedListenedShare in 0.0..1.0) { "shares must be in 0..1" }
        require(cycleDays >= 2 && lanes.size % cycleDays == 0) { "cycleDays must divide the lanes" }
    }

    companion object {
        /** The dimensions of a space, plus the loudness level. */
        const val CENTRE_SIZE = 8

        val DEFAULT_LANES =
            listOf(
                lane(1, "Loud and bassy", 0.45964, 0.79851, 0.31852, 0.56804, 0.28223, 0.39196, 0.24602, 0.77681),
                lane(2, "Loud and sharp", 0.69323, 0.51389, 0.31377, 0.33988, 0.21664, 0.43855, 0.22405, 0.72072),
                lane(3, "Dark and smooth", 0.3165, 0.68222, 0.23266, 0.33774, 0.25328, 0.38253, 0.20676, 0.69678),
                lane(4, "Deep and quiet", 0.27555, 0.81015, 0.19622, 0.48063, 0.52218, 0.30338, 0.20164, 0.47841),
                lane(5, "Stripped back", 0.45687, 0.2705, 0.22262, 0.30493, 0.26247, 0.446, 0.2095, 0.47062),
                lane(6, "Boom bap", 0.6073, 0.62705, 0.27471, 0.47721, 0.42628, 0.3973, 0.1841, 0.44302),
            )

        private fun lane(
            id: Int,
            name: String,
            vararg centre: Double,
        ) = Lane(id, name, centre.toList())
    }
}
