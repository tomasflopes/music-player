package dev.tomasflopes.musicplayer.ui.artistmix

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.artistmix.StartArtistMix
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.ports.PlayEventSource
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.taste.artistmix.ArtistMixDays
import dev.tomasflopes.musicplayer.core.taste.config.ArtistMixConfig
import dev.tomasflopes.musicplayer.core.taste.lists.DailySeed
import dev.tomasflopes.musicplayer.ui.WhileSubscribed
import dev.tomasflopes.musicplayer.ui.sound.SoundWorkDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject

data class ArtistMixItem(
    val artistId: ArtistId,
    val name: String,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ArtistMixesViewModel
    @Inject
    constructor(
        songs: SongReader,
        private val events: PlayEventSource,
        private val vectors: SoundVectorSource,
        config: ArtistMixConfig,
        private val startArtistMix: StartArtistMix,
        clock: Clock,
        @SoundWorkDispatcher private val dispatcher: CoroutineDispatcher,
    ) : ViewModel() {
        private val artistDays = ArtistMixDays(config)
        private val days = DailySeed("artist-mixes", clock)

        val items: StateFlow<List<ArtistMixItem>> =
            days
                .during { day -> songs.observeSongs().mapLatest { cards(day.date.toEpochDay(), it) } }
                .stateIn(viewModelScope, WhileSubscribed, emptyList())

        fun start(artist: ArtistId) {
            viewModelScope.launch { startArtistMix(artist) }
        }

        private suspend fun cards(
            epochDay: Long,
            library: List<Song>,
        ): List<ArtistMixItem> =
            withContext(dispatcher) {
                val log = events.observeSince(0).first()
                val artists = artistDays.artists(epochDay, ZoneId.systemDefault(), library, vectors.space(), log)
                val names = library.associate { it.artistId to it.artistName }
                artists.map { ArtistMixItem(it, names.getValue(it)) }
            }
    }
