package dev.tomasflopes.musicplayer.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.artistimage.ArtistPhotoMode
import dev.tomasflopes.musicplayer.core.artistimage.ArtistPhotoSettings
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
    ) : ViewModel() {
        init {
            val ids = settingsEntries.map { it.id }
            require(ids.size == ids.toSet().size) { "Settings entry ids must be unique, got $ids" }
        }

        val entries: List<SettingsEntry> = settingsEntries.sortedWith(compareBy({ it.order }, { it.id }))

        val scan: StateFlow<ScanProgress> = scanner.progress

        private val daysEditor = DaysWindowEditor(settings, config, viewModelScope)

        val state: StateFlow<SettingsUiState> =
            combine(
                settings.musicRoot,
                settings.recentlyAddedDays,
                daysEditor.error,
                artistPhotos.mode,
            ) { root, days, error, photos ->
                SettingsUiState(root?.displayPath(), daysEditor.window(days, error), photos)
            }.stateIn(
                viewModelScope,
                WhileSubscribed,
                SettingsUiState(
                    musicFolder = null,
                    recentlyAdded = daysEditor.window(config.recentlyAddedDefaultDays, null),
                    artistPhotos = ArtistPhotoMode.DEFAULT,
                ),
            )

        fun onRescan() = scanner.requestScan()

        fun onQuickDays(days: Int): Boolean = daysEditor.applyDays(days)

        fun onCustomDays(text: String): Boolean = daysEditor.applyText(text)

        fun onPickerDismissed() = daysEditor.clearError()

        fun onArtistPhotoMode(mode: ArtistPhotoMode) {
            viewModelScope.launch { artistPhotos.setMode(mode) }
        }
    }
