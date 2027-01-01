package dev.tomasflopes.musicplayer.ui.mixes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeed
import dev.tomasflopes.musicplayer.core.model.mixes.MixSeedKind
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.taste.mix.QueueMixSeeds
import dev.tomasflopes.musicplayer.lanes.Lanes
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.ui.WhileSubscribed
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

// Read the player on the main thread only.
@HiltViewModel
class SaveAsMixViewModel
    @Inject
    constructor(
        private val playback: PlaybackController,
        private val songs: SongReader,
        private val queueSeeds: QueueMixSeeds,
        private val lanes: Lanes,
    ) : ViewModel() {
        val offered: StateFlow<Boolean> =
            playback.state
                .map { it.current != null && !playingMix() }
                .stateIn(viewModelScope, WhileSubscribed, false)

        suspend fun seeds(): List<MixSeed> {
            val now = playback.state.value
            val current = now.current ?: return emptyList()
            val mixArtist = (playback.steerSignal()?.seed as? RefillSeed.ArtistMix)?.artistId
            return if (mixArtist != null) {
                listOf(MixSeed(MixSeedKind.ARTIST, mixArtist))
            } else {
                laneSeeds()
                    .ifEmpty { queueSeeds(current, now.played) }
                    .map { MixSeed(MixSeedKind.SONG, it.value) }
            }
        }

        private suspend fun laneSeeds(): List<SongId> {
            val day = (playback.steerSignal()?.seed as? RefillSeed.Lane)?.day ?: return emptyList()
            return lanes.seeds(day).map { it.id }
        }

        private suspend fun queueSeeds(
            current: Song,
            played: List<Song>,
        ): List<SongId> {
            val solo = (playback.steerSignal()?.seed as? RefillSeed.Song)?.let { SongId(it.id) }
            val queueSeed =
                when {
                    solo != null && solo != current.id -> songs.songsByIds(listOf(solo)).firstOrNull()
                    PlaySource.RADIO in playback.queueContent().sources -> played.firstOrNull() ?: current
                    else -> null
                }
            return queueSeeds(queueSeed, current, played).map { it.id }
        }

        private fun playingMix(): Boolean =
            playback.steerSignal()?.seed is RefillSeed.Mix || PlaySource.MIX in playback.queueContent().sources
    }
