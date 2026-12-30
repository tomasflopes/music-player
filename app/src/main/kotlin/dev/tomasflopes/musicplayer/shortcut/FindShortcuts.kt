package dev.tomasflopes.musicplayer.shortcut

import dev.tomasflopes.musicplayer.core.model.lists.DynamicListProvider
import dev.tomasflopes.musicplayer.core.model.mixes.MixReader
import dev.tomasflopes.musicplayer.core.model.ports.LastPlayedMixSource
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.taste.helper.HelperChoice
import dev.tomasflopes.musicplayer.core.taste.helper.HelperList
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverProvider
import dev.tomasflopes.musicplayer.core.taste.shortcuts.ShortcutChoices
import kotlinx.coroutines.flow.first

/** Reads what [ShortcutChoices] picks from; Discover is ranked only when it has a place to fill. */
class FindShortcuts(
    private val mixes: MixReader,
    private val lastPlayed: LastPlayedMixSource,
    private val providers: Set<DynamicListProvider>,
    private val songs: SongReader,
    private val choices: ShortcutChoices,
) {
    suspend operator fun invoke(): List<HelperChoice> {
        val all = mixes.observeMixes().first()
        val libraryIsEmpty = songs.allSongRefs().isEmpty()
        val fill = if (!libraryIsEmpty && choices.needsFill(all)) discover() else null
        return choices.pick(all, lastPlayed.mixIdsByLastPlayed(), fill, libraryIsEmpty)
    }

    private suspend fun discover(): HelperList? =
        providers
            .firstOrNull { it.id == DiscoverProvider.ID }
            ?.let { HelperList(it.id, it.title, it.playSource, it.songs().first().isNotEmpty()) }
}
