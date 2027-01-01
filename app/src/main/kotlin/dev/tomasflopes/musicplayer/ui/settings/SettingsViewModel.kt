package dev.tomasflopes.musicplayer.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.artistimage.ArtistPhotoSettings
import dev.tomasflopes.musicplayer.core.artistimage.OnlineMode
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverScheduler
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverSettings
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverStore
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.AlbumTrackStore
import dev.tomasflopes.musicplayer.core.model.config.LibraryConfig
import dev.tomasflopes.musicplayer.core.model.ports.LibraryScanController
import dev.tomasflopes.musicplayer.core.model.ports.ScanProgress
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.ui.WhileSubscribed
import dev.tomasflopes.musicplayer.ui.home.dynamiclist.DaysWindowEditor
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        settings: SettingsRepository,
        private val artistPhotos: ArtistPhotoSettings,
        config: LibraryConfig,
        private val scanner: LibraryScanController,
        settingsEntries: Set<@JvmSuppressWildcards SettingsEntry>,
        private val albumCovers: AlbumCoverSettings,
        coverStore: AlbumCoverStore,
        coverScheduler: AlbumCoverScheduler,
        trackStore: AlbumTrackStore,
    ) : ViewModel() {
        init {
            val ids = settingsEntries.map { it.id }
            require(ids.size == ids.toSet().size) { "Settings entry ids must be unique, got $ids" }
        }

        val entries: List<SettingsEntry> = settingsEntries.sortedWith(compareBy({ it.order }, { it.id }))

        val scan: StateFlow<ScanProgress> = scanner.progress

        private val daysEditor = DaysWindowEditor(settings, config, viewModelScope)

        private val covers =
            combine(
                albumCovers.mode,
                coverStore.observeProgress(),
                trackStore.observeProgress(),
                coverScheduler.running,
            ) { mode, covers, tracks, running ->
                mode to albumCoverStatus(covers, tracks, running)
            }

        private val basics =
            combine(
                settings.musicRoot,
                settings.recentlyAddedDays,
                daysEditor.error,
                artistPhotos.mode,
            ) { root, days, error, photos ->
                SettingsUiState(root?.displayPath(), daysEditor.window(days, error), photos)
            }

        val state: StateFlow<SettingsUiState> =
            combine(basics, covers) { state, (mode, status) ->
                state.copy(albumCovers = mode, albumCoverStatus = status)
            }.stateIn(
                viewModelScope,
                WhileSubscribed,
                SettingsUiState(
                    musicFolder = null,
                    recentlyAdded = daysEditor.window(config.recentlyAddedDefaultDays, null),
                    artistPhotos = OnlineMode.DEFAULT,
                ),
            )

        fun onRescan() = scanner.requestScan()

        fun onQuickDays(days: Int): Boolean = daysEditor.applyDays(days)

        fun onCustomDays(text: String): Boolean = daysEditor.applyText(text)

        fun onPickerDismissed() = daysEditor.clearError()

        fun onAlbumCoverMode(mode: OnlineMode) {
            viewModelScope.launch { albumCovers.setMode(mode) }
        }

        fun onArtistPhotoMode(mode: OnlineMode) {
            viewModelScope.launch { artistPhotos.setMode(mode) }
        }
    }
