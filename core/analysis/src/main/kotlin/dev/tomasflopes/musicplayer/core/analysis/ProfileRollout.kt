package dev.tomasflopes.musicplayer.core.analysis

import kotlinx.coroutines.flow.Flow

/**
 * The profiler versions of this build (ADR 0149): the ones it can [readable] read and the [own] one the phone writes.
 * The own version is the newest readable one: an older one would be analysed only to be deleted at the switch.
 */
data class ProfilerVersions(
    val readable: Set<Int>,
    val own: Int,
) {
    init {
        require(readable.isNotEmpty() && own == readable.max()) { "own version $own must be the newest of $readable" }
    }
}

/** Numbers of the rollout of a new profiler version (ADR 0149). */
data class ProfileRolloutConfig(
    /** The largest share of the library an older version may cover alone while a newer one takes over. */
    val maxUncoveredShare: Double = 0.02,
)

/** [songs] in-library songs have a current profile of exactly these [versions]. */
data class CoverageGroup(
    val versions: Set<Int>,
    val songs: Int,
)

/** Which version every reader of profiles uses, so that versions are never mixed (ADR 0149). */
class ActiveVersionRule(
    private val config: ProfileRolloutConfig = ProfileRolloutConfig(),
) {
    /**
     * The newest of [readable] for which the songs that have an older readable version but not this one are at most
     * the configured share of [librarySize]. The oldest one always qualifies, and so does [floor], the version
     * already switched to. Songs without any profile don't count.
     */
    fun active(
        readable: Set<Int>,
        coverage: List<CoverageGroup>,
        librarySize: Int,
        floor: Int = 0,
    ): Int =
        readable.sortedDescending().first { version ->
            val older = readable.filter { it < version }.toSet()
            val uncovered =
                coverage
                    .filter { group -> version !in group.versions && group.versions.any { it in older } }
                    .sumOf { it.songs }
            version <= floor || uncovered <= config.maxUncoveredShare * librarySize
        }
}

/** The port to the active version. Cheap to call: implementations cache it. */
interface ActiveProfilerVersion {
    suspend fun current(): Int

    /** [current], and again each time it changes. */
    fun observe(): Flow<Int>
}
