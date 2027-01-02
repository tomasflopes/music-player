package dev.tomasflopes.musicplayer.ui.mixes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.model.mixes.Mix
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.core.model.mixes.MixReader
import dev.tomasflopes.musicplayer.core.model.ports.LastPlayedMixSource
import dev.tomasflopes.musicplayer.mix.StartMix
import dev.tomasflopes.musicplayer.ui.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MixItem(
    val mix: Mix,
)

internal fun byLastPlayed(
    mixes: List<Mix>,
    playedIds: List<Long>,
): List<Mix> {
    val places = playedIds.withIndex().associate { (place, id) -> id to place }
    return mixes.sortedBy { places[it.id.value] ?: Int.MAX_VALUE }
}

@HiltViewModel
class MixesViewModel
    @Inject
    constructor(
        reader: MixReader,
        private val startMix: StartMix,
        private val lastPlayed: LastPlayedMixSource,
    ) : ViewModel() {
        val items: StateFlow<List<MixItem>?> =
            reader
                .observeMixes()
                .map { mixes ->
                    byLastPlayed(mixes, lastPlayed.mixIdsByLastPlayed()).map(::MixItem)
                }.stateIn(viewModelScope, WhileSubscribed, null)

        fun start(id: MixId) {
            viewModelScope.launch { startMix(id) }
        }
    }
