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
    fun needsFill(
        mixes: List<Mix>,
        taken: Int = 0,
    ): Boolean = mixes.size < config.maxMixes - taken

    fun pick(
        mixes: List<Mix>,
        recentMixIds: List<Long>,
        fill: HelperList?,
        libraryIsEmpty: Boolean,
        taken: Int = 0,
    ): List<HelperChoice> {
        if (libraryIsEmpty) return emptyList()
        val picked =
            mixes
                .lastPlayedFirst(recentMixIds)
                .take(config.maxMixes - taken)
                .map { HelperChoice.OfMix(it.id, it.name) }
        val filler =
            fill
                ?.takeIf { needsFill(mixes, taken) && it.hasSongs }
                ?.let { HelperChoice.OfList(it.id, it.title) }
        return picked + listOfNotNull(filler) + HelperChoice.ShuffleAll
    }
}
