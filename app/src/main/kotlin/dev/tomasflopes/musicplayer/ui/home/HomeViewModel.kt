package dev.tomasflopes.musicplayer.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.model.ports.LibraryScanController
import dev.tomasflopes.musicplayer.core.model.ports.ScanProgress
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.shuffle.shuffleAll
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel
    @Inject
    constructor(
        private val playback: PlaybackController,
        private val songs: SongReader,
        private val scanner: LibraryScanController,
        homeSections: Set<@JvmSuppressWildcards HomeSection>,
    ) : ViewModel() {
        init {
            val ids = homeSections.map { it.id }
            require(ids.size == ids.toSet().size) { "Home section ids must be unique, got $ids" }
        }

        val sections: List<HomeSection> = homeSections.sortedWith(compareBy({ it.order }, { it.id }))

        val scan: StateFlow<ScanProgress> = scanner.progress

        fun shuffleAll() {
            viewModelScope.launch { playback.shuffleAll(songs) }
        }
    }
