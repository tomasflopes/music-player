package dev.tomasflopes.musicplayer.core.model.mixes

import dev.tomasflopes.musicplayer.core.model.playlists.PlaylistName

@JvmInline
value class MixId(
    val value: Long,
)

// The wire values are stored in the database: never rename.
enum class MixSeedKind(
    val wire: String,
) {
    SONG("song"),
    ARTIST("artist"),
    ;

    companion object {
        fun fromWire(wire: String): MixSeedKind = entries.first { it.wire == wire }
    }
}

data class MixSeed(
    val kind: MixSeedKind,
    val refId: Long,
)

data class Mix(
    val id: MixId,
    val name: String,
    val seeds: List<MixSeed>,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

object MixLimits {
    const val MIN_SEEDS = 1
    const val MAX_SEEDS = 5
    const val CREATE_MIN_SEEDS = 3
}

object MixName {
    const val MAX_LENGTH = PlaylistName.MAX_LENGTH

    fun clean(raw: String): String? = PlaylistName.clean(raw)
}
