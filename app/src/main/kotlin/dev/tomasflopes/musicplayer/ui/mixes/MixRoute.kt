package dev.tomasflopes.musicplayer.ui.mixes

import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeed
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeedKind

object NewMixRoute {
    const val ARG_SEEDS = "seeds"
    const val PATTERN = "mix/new?$ARG_SEEDS={$ARG_SEEDS}"
    private const val SEPARATOR = ","

    private const val ARTIST_MARK = "a"

    fun create(seeds: List<MixSeed> = emptyList()): String =
        if (seeds.isEmpty()) "mix/new" else "mix/new?$ARG_SEEDS=${seeds.joinToString(SEPARATOR, transform = ::token)}"

    fun parseSeeds(argument: String?): List<MixSeed> = argument.orEmpty().split(SEPARATOR).mapNotNull(::seed)

    private fun token(seed: MixSeed) =
        when (seed.kind) {
            MixSeedKind.SONG -> "${seed.refId}"
            MixSeedKind.ARTIST -> "$ARTIST_MARK${seed.refId}"
        }

    private fun seed(token: String): MixSeed? {
        val kind = if (token.startsWith(ARTIST_MARK)) MixSeedKind.ARTIST else MixSeedKind.SONG
        return token.removePrefix(ARTIST_MARK).toLongOrNull()?.let { MixSeed(kind, it) }
    }
}

object EditMixRoute {
    const val ARG_ID = "id"
    const val PATTERN = "mix/{$ARG_ID}/edit"

    fun create(id: MixId) = "mix/${id.value}/edit"
}
