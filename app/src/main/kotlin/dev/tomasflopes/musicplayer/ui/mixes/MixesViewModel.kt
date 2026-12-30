package dev.tomasflopes.musicplayer.ui.mixes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.mixes.Mix
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.core.model.mixes.MixReader
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeedKind
import dev.tomasflopes.musicplayer.core.model.ports.LastPlayedMixSource
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.mix.StartMix
import dev.tomasflopes.musicplayer.ui.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What a mix card shows: the mix and the cover of its first song seed, if it has one. */
data class MixItem(
    val mix: Mix,
    val cover: Song?,
)

/** Never played ones keep their order, after the played ones (as the app icon's shortcuts, ADR 0154). */
internal fun byLastPlayed(
    mixes: List<Mix>,
    playedIds: List<Long>,
): List<Mix> {
    val places = playedIds.withIndex().associate { (place, id) -> id to place }
    return mixes.sortedBy { places[it.id.value] ?: Int.MAX_VALUE }
}

/** The mixes as tiles for Home, last played first (`null` while loading), and the call that starts one (ADR 0076). */
@HiltViewModel
class MixesViewModel
    @Inject
    constructor(
        reader: MixReader,
        private val songs: SongReader,
        private val startMix: StartMix,
        private val lastPlayed: LastPlayedMixSource,
    ) : ViewModel() {
        val items: StateFlow<List<MixItem>?> =
            reader
                .observeMixes()
                .map { mixes ->
                    val firstSongs =
                        mixes.mapNotNull { mix -> mix.seeds.firstOrNull { it.kind == MixSeedKind.SONG }?.refId }
                    val covers = songs.songsByIds(firstSongs.map(::SongId)).associateBy { it.id.value }
                    byLastPlayed(mixes, lastPlayed.mixIdsByLastPlayed()).map { mix ->
                        val first = mix.seeds.firstOrNull { it.kind == MixSeedKind.SONG }?.refId
                        MixItem(mix, covers[first])
                    }
                }.stateIn(viewModelScope, WhileSubscribed, null)

        fun start(id: MixId) {
            viewModelScope.launch { startMix(id) }
        }
    }
