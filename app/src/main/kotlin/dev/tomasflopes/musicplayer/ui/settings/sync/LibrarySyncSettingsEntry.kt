package dev.tomasflopes.musicplayer.ui.settings.sync

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.ui.components.SettingRow
import dev.tomasflopes.musicplayer.ui.settings.SettingsEntry
import dev.tomasflopes.musicplayer.ui.settings.SettingsGroup
import javax.inject.Inject

object LibrarySyncRoute {
    const val ROUTE = "settings/library-sync"
    const val REVIEW = "settings/library-sync/review"
}

class LibrarySyncSettingsEntry
    @Inject
    constructor() : SettingsEntry {
        override val id = "library-sync"
        override val group = SettingsGroup.SOUND_AND_SYNC
        override val order = ORDER

        @Composable
        override fun Content(onNavigate: (String) -> Unit) {
            val viewModel: LibrarySyncViewModel = hiltViewModel()
            val state by viewModel.state.collectAsStateWithLifecycle()
            SettingRow("Library sync", state?.rowValue.orEmpty(), { onNavigate(LibrarySyncRoute.ROUTE) })
        }

        private companion object {
            const val ORDER = 120
        }
    }
