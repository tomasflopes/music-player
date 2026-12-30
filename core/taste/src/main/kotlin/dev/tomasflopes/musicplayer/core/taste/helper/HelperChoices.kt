package dev.tomasflopes.musicplayer.core.taste.helper

import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.mixes.Mix
import dev.tomasflopes.musicplayer.core.model.mixes.MixId

/** One button of the card. */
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

/** A dynamic list as a candidate; an empty one is not offered. */
data class HelperList(
    val id: String,
    val title: String,
    val source: PlaySource,
    val hasSongs: Boolean,
)

/** What the choices are picked from. [lists] are in the order they are offered. */
data class HelperContext(
    val playingSource: PlaySource?,
    val playingMixId: Long?,
    val mixes: List<Mix>,
    /** Mix ids, the one played last first. */
    val recentMixIds: List<Long>,
    val lists: List<HelperList>,
    val libraryIsEmpty: Boolean,
)

/** The other mixes (last played first), then the lists, then Shuffle all; never what is playing now. */
class HelperChoices(
    private val config: HelperConfig = HelperConfig(),
) {
    fun pick(context: HelperContext): List<HelperChoice> {
        if (context.libraryIsEmpty) return emptyList()
        val shuffle = HelperChoice.ShuffleAll.takeIf { context.playingSource != PlaySource.SHUFFLE_ALL }
        return (mixes(context) + lists(context) + listOfNotNull(shuffle)).take(config.maxChoices)
    }

    private fun mixes(context: HelperContext): List<HelperChoice> {
        val rank = context.recentMixIds.withIndex().associate { (place, id) -> id to place }
        val playing = context.playingMixId.takeIf { context.playingSource == PlaySource.MIX }
        return context.mixes
            .filter { it.id.value != playing }
            .sortedBy { rank[it.id.value] ?: Int.MAX_VALUE }
            .map { HelperChoice.OfMix(it.id, it.name) }
    }

    private fun lists(context: HelperContext): List<HelperChoice> =
        context.lists
            .filter { it.hasSongs && it.source != context.playingSource }
            .map { HelperChoice.OfList(it.id, it.title) }
}
