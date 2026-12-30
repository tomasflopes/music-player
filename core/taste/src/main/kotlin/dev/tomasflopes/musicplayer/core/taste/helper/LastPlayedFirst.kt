package dev.tomasflopes.musicplayer.core.taste.helper

import dev.tomasflopes.musicplayer.core.model.mixes.Mix

/** The mix played last first; mixes never played follow in their own order. [recentMixIds] is newest first. */
internal fun List<Mix>.lastPlayedFirst(recentMixIds: List<Long>): List<Mix> {
    val rank = recentMixIds.withIndex().associate { (place, id) -> id to place }
    return sortedBy { rank[it.id.value] ?: Int.MAX_VALUE }
}
