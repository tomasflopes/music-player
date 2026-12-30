package dev.tomasflopes.musicplayer.ui.mixes

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.mixes.MixId

/** "New mix": the create screen, a plain string route like the playlist routes, optionally filled with songs. */
object NewMixRoute {
    const val ARG_SEEDS = "seeds"
    const val PATTERN = "mix/new?$ARG_SEEDS={$ARG_SEEDS}"
    private const val SEPARATOR = ","

    fun create(seeds: List<SongId> = emptyList()): String =
        if (seeds.isEmpty()) "mix/new" else "mix/new?$ARG_SEEDS=${seeds.joinToString(SEPARATOR) { "${it.value}" }}"

    fun parseSeeds(argument: String?): List<SongId> =
        argument.orEmpty().split(SEPARATOR).mapNotNull { it.toLongOrNull()?.let(::SongId) }
}

/** The edit screen of one mix. */
object EditMixRoute {
    const val ARG_ID = "id"
    const val PATTERN = "mix/{$ARG_ID}/edit"

    fun create(id: MixId) = "mix/${id.value}/edit"
}
