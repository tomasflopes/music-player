package dev.tomasflopes.musicplayer.core.analysis

import kotlinx.coroutines.flow.Flow

data class ProfilerVersions(
    val readable: Set<Int>,
    val own: Int,
) {
    init {
        require(readable.isNotEmpty() && own == readable.max()) { "own version $own must be the newest of $readable" }
    }
}

data class ProfileRolloutConfig(
    val maxUncoveredShare: Double = 0.02,
)

data class CoverageGroup(
    val versions: Set<Int>,
    val songs: Int,
)

class ActiveVersionRule(
    private val config: ProfileRolloutConfig = ProfileRolloutConfig(),
) {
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

interface ActiveProfilerVersion {
    suspend fun current(): Int

    fun observe(): Flow<Int>
}
