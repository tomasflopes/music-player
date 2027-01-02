package dev.tomasflopes.musicplayer.shortcut

import dev.tomasflopes.musicplayer.core.model.lists.DynamicListProvider
import dev.tomasflopes.musicplayer.core.model.mixes.MixReader
import dev.tomasflopes.musicplayer.core.model.ports.LastPlayedMixSource
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.taste.helper.HelperList
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverProvider
import dev.tomasflopes.musicplayer.core.taste.shortcuts.ShortcutChoices
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class FindShortcuts(
    private val mixes: MixReader,
    private val lastPlayed: LastPlayedMixSource,
    private val providers: Set<DynamicListProvider>,
    private val songs: SongReader,
    private val choices: ShortcutChoices,
    private val syncSetUp: Flow<Boolean>,
) {
    suspend operator fun invoke(): Shortcuts {
        val syncNow = syncSetUp.first()
        val taken = if (syncNow) 1 else 0
        val all = mixes.observeMixes().first()
        val libraryIsEmpty = songs.allSongRefs().isEmpty()
        val fill = if (!libraryIsEmpty && choices.needsFill(all, taken)) discover() else null
        val plays = choices.pick(all, lastPlayed.mixIdsByLastPlayed(), fill, libraryIsEmpty, taken)
        return Shortcuts(plays, syncNow)
    }

    private suspend fun discover(): HelperList? =
        providers
            .firstOrNull { it.id == DiscoverProvider.ID }
            ?.let { HelperList(it.id, it.title, it.playSource, it.songs().first().isNotEmpty()) }
}
