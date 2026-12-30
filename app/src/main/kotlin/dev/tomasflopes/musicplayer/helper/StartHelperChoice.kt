package dev.tomasflopes.musicplayer.helper

import dev.tomasflopes.musicplayer.core.model.lists.DynamicListProvider
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoice
import dev.tomasflopes.musicplayer.playback.PlayRequest
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.shuffle.shuffleAll
import kotlinx.coroutines.flow.first

/** Starts a choice of the card the way Home does, so the log rows carry the same source and mix id (ADR 0153). */
class StartHelperChoice(
    private val startMix: suspend (MixId) -> Unit,
    private val providers: Set<DynamicListProvider>,
    private val songs: SongReader,
    private val playback: PlaybackController,
) {
    suspend operator fun invoke(choice: HelperChoice) {
        when (choice) {
            is HelperChoice.OfMix -> startMix(choice.id)
            is HelperChoice.OfList -> playList(choice.listId)
            HelperChoice.ShuffleAll -> playback.shuffleAll(songs)
        }
    }

    /** As the list's own Play button does: in its order, from the first song. */
    private suspend fun playList(id: String) {
        val provider = providers.firstOrNull { it.id == id } ?: return
        val list = provider.songs().first()
        if (list.isEmpty()) return
        playback.play(PlayRequest(list.map { it.ref }, 0, shuffle = false, provider.playSource, picked = false))
    }
}
