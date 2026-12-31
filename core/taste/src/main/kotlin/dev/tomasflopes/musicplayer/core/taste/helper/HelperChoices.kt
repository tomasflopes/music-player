package dev.tomasflopes.musicplayer.core.taste.helper

import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.mixes.Mix
import dev.tomasflopes.musicplayer.core.model.mixes.MixId

sealed interface HelperChoice {
    data class OfMix(
        val id: MixId,
        val name: String,
    ) : HelperChoice

    data class OfList(
        val listId: String,
        val title: String,
    ) : HelperChoice

    data object ShuffleAll : HelperChoice
}

data class HelperList(
    val id: String,
    val title: String,
    val source: PlaySource,
    val hasSongs: Boolean,
)

data class HelperContext(
    val playingSource: PlaySource?,
    val playingMixId: Long?,
    val mixes: List<Mix>,
    val recentMixIds: List<Long>,
    val lists: List<HelperList>,
    val libraryIsEmpty: Boolean,
)

class HelperChoices(
    private val config: HelperConfig = HelperConfig(),
) {
    fun pick(context: HelperContext): List<HelperChoice> {
        if (context.libraryIsEmpty) return emptyList()
        val shuffle = HelperChoice.ShuffleAll.takeIf { context.playingSource != PlaySource.SHUFFLE_ALL }
        return (mixes(context) + lists(context) + listOfNotNull(shuffle)).take(config.maxChoices)
    }

    private fun mixes(context: HelperContext): List<HelperChoice> {
        val playing = context.playingMixId.takeIf { context.playingSource == PlaySource.MIX }
        return context.mixes
            .filter { it.id.value != playing }
            .lastPlayedFirst(context.recentMixIds)
            .map { HelperChoice.OfMix(it.id, it.name) }
    }

    private fun lists(context: HelperContext): List<HelperChoice> =
        context.lists
            .filter { it.hasSongs && it.source != context.playingSource }
            .map { HelperChoice.OfList(it.id, it.title) }
}
