package dev.tomasflopes.musicplayer.core.taste.shortcuts

import dev.tomasflopes.musicplayer.core.model.mixes.Mix
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoice
import dev.tomasflopes.musicplayer.core.taste.helper.HelperList
import dev.tomasflopes.musicplayer.core.taste.helper.lastPlayedFirst

/** How many mixes the app icon offers; with Shuffle all that makes the 4 rows launchers show (ADR 0154). */
data class ShortcutConfig(
    val maxMixes: Int = 3,
)

/**
 * What a long press on the app icon offers: the mixes played last, Discover when there are too few of them, then
 * Shuffle all. Nothing while the library is empty.
 */
class ShortcutChoices(
    private val config: ShortcutConfig = ShortcutConfig(),
) {
    /** Whether [pick] would use a list to fill up, so the caller reads it only then. */
    fun needsFill(mixes: List<Mix>): Boolean = mixes.size < config.maxMixes

    /**
     * @param recentMixIds mix ids, the one played last first.
     * @param fill the list that takes a free place (Discover), if it can be read.
     */
    fun pick(
        mixes: List<Mix>,
        recentMixIds: List<Long>,
        fill: HelperList?,
        libraryIsEmpty: Boolean,
    ): List<HelperChoice> {
        if (libraryIsEmpty) return emptyList()
        val picked =
            mixes
                .lastPlayedFirst(recentMixIds)
                .take(config.maxMixes)
                .map { HelperChoice.OfMix(it.id, it.name) }
        val filler =
            fill
                ?.takeIf { needsFill(mixes) && it.hasSongs }
                ?.let { HelperChoice.OfList(it.id, it.title) }
        return picked + listOfNotNull(filler) + HelperChoice.ShuffleAll
    }
}
