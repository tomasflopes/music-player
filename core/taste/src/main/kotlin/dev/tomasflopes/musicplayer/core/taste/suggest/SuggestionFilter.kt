package dev.tomasflopes.musicplayer.core.taste.suggest

import dev.tomasflopes.musicplayer.core.model.Song

interface SuggestionFilter {
    val id: String

    val isRelevanceCheck: Boolean

    fun points(
        candidate: Song,
        context: SuggestionContext,
    ): Double
}
