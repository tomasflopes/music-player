package dev.tomasflopes.musicplayer.core.taste.shortcuts

import dev.tomasflopes.musicplayer.core.model.mixes.Mix
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoice
import dev.tomasflopes.musicplayer.core.taste.helper.HelperList
import dev.tomasflopes.musicplayer.core.taste.helper.lastPlayedFirst

data class ShortcutConfig(
    val maxMixes: Int = 3,
)

class ShortcutChoices(
    private val config: ShortcutConfig = ShortcutConfig(),
) {
    fun needsFill(mixes: List<Mix>): Boolean = mixes.size < config.maxMixes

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
