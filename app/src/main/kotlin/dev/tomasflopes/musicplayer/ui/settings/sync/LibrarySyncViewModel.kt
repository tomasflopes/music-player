package dev.tomasflopes.musicplayer.ui.settings.sync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.sync.ServerUrl
import dev.tomasflopes.musicplayer.core.sync.StartResult
import dev.tomasflopes.musicplayer.core.sync.SyncController
import dev.tomasflopes.musicplayer.core.sync.SyncReport
import dev.tomasflopes.musicplayer.core.sync.SyncSettingsStore
import dev.tomasflopes.musicplayer.core.sync.SyncTokenStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject

private const val STOP_MS = 5_000L

/** Visible ASCII, 0x21 to 0x7E. */
private val TOKEN = Regex("[!-~]+")

@HiltViewModel
class LibrarySyncViewModel
    @Inject
    constructor(
        private val settings: SyncSettingsStore,
        private val tokens: SyncTokenStore,
        private val controller: SyncController,
        private val clock: Clock,
    ) : ViewModel() {
        private val blocked = MutableStateFlow<SyncReport?>(null)

        /** Null until the saved settings are read. */
        val state: StateFlow<LibrarySyncUiState?> =
            combine(settings.settings, tokens.hasToken, controller.status, blocked) { s, hasToken, status, note ->
                // A run that started for any reason makes an old "could not start" message stale.
                if (status.running) blocked.value = null
                librarySyncUi(s, hasToken, status, note.takeUnless { status.running }, clock.instant(), zone())
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), null)

        private fun zone() = ZoneId.systemDefault()

        fun setEnabled(enabled: Boolean) = change { settings.setEnabled(enabled) }

        fun setWifiOnly(wifiOnly: Boolean) = change { settings.setWifiOnly(wifiOnly) }

        /** False when [input] is not an address; nothing is saved then. */
        fun saveAddress(input: String): Boolean {
            val url = ServerUrl.normalize(input) ?: return false
            change { settings.setBaseUrl(url) }
            return true
        }

        /** False when [input] cannot be a token; nothing is saved then. */
        fun saveToken(input: String): Boolean {
            val token = input.trim()
            if (!TOKEN.matches(token)) return false
            change { tokens.save(token) }
            return true
        }

        fun clearToken() = change { tokens.clear() }

        fun syncNow() {
            viewModelScope.launch {
                blocked.value = (controller.syncNow() as? StartResult.Blocked)?.report
            }
        }

        fun cancel() = controller.cancel()

        private fun change(save: suspend () -> Unit) {
            blocked.value = null
            viewModelScope.launch { save() }
        }
    }
