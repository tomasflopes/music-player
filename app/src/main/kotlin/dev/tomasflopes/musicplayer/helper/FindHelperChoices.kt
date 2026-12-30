package dev.tomasflopes.musicplayer.helper

import dev.tomasflopes.musicplayer.core.model.lists.DynamicListProvider
import dev.tomasflopes.musicplayer.core.model.mixes.MixReader
import dev.tomasflopes.musicplayer.core.model.ports.LastPlayedMixSource
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoice
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoices
import dev.tomasflopes.musicplayer.core.taste.helper.HelperContext
import dev.tomasflopes.musicplayer.core.taste.helper.HelperList
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverProvider
import dev.tomasflopes.musicplayer.core.taste.lists.RewindProvider
import dev.tomasflopes.musicplayer.playback.PlaybackState
import kotlinx.coroutines.flow.first

/** Reads what [HelperChoices] picks from; only when a card is about to show. */
class FindHelperChoices(
    private val mixes: MixReader,
    private val lastPlayed: LastPlayedMixSource,
    private val providers: Set<DynamicListProvider>,
    private val songs: SongReader,
    private val choices: HelperChoices,
) {
    suspend operator fun invoke(playing: PlaybackState): List<HelperChoice> =
        choices.pick(
            HelperContext(
                playingSource = playing.source,
                playingMixId = playing.mixId,
                mixes = mixes.observeMixes().first(),
                recentMixIds = lastPlayed.mixIdsByLastPlayed(),
                lists = lists(),
                libraryIsEmpty = songs.allSongRefs().isEmpty(),
            ),
        )

    private suspend fun lists(): List<HelperList> =
        OFFERED_LISTS
            .mapNotNull { id -> providers.firstOrNull { it.id == id } }
            .map { HelperList(it.id, it.title, it.playSource, it.songs().first().isNotEmpty()) }

    private companion object {
        /** The lists the card offers, in order (ADR 0153). */
        val OFFERED_LISTS = listOf(DiscoverProvider.ID, RewindProvider.ID)
    }
}
