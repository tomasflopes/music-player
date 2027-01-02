package dev.tomasflopes.musicplayer.ui.settings.sync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.sync.LibraryWriter
import dev.tomasflopes.musicplayer.core.sync.ServerUrl
import dev.tomasflopes.musicplayer.core.sync.StartResult
import dev.tomasflopes.musicplayer.core.sync.SyncController
import dev.tomasflopes.musicplayer.core.sync.SyncSettingsStore
import dev.tomasflopes.musicplayer.core.sync.SyncTokenStore
import dev.tomasflopes.musicplayer.core.sync.WriteAccess
import dev.tomasflopes.musicplayer.ui.WhileSubscribed
import dev.tomasflopes.musicplayer.ui.settings.displayPath
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject

private val TOKEN = Regex("[!-~]+")
private const val GRANTED = "Write access allowed. Tap Sync now."
private const val NO_TAILSCALE = "Tailscale isn't installed on this phone."

@HiltViewModel
class LibrarySyncViewModel
    @Inject
    constructor(
        private val settings: SyncSettingsStore,
        private val tokens: SyncTokenStore,
        private val controller: SyncController,
        private val clock: Clock,
        private val writer: LibraryWriter,
        private val library: SettingsRepository,
        private val writeGrant: WriteGrant,
        private val tailscale: TailscaleLauncher,
    ) : ViewModel() {
        private val notes = MutableStateFlow(ScreenNotes())

        val state: StateFlow<LibrarySyncUiState?> =
            combine(settings.settings, tokens.hasToken, controller.status, notes) { s, hasToken, status, note ->
                if (status.running && (note.blocked != null || note.notice != null)) forgetMessages()
                val shown = if (status.running) note.copy(blocked = null, notice = null) else note
                librarySyncUi(s, hasToken, status, shown, clock.instant(), zone())
            }.stateIn(viewModelScope, WhileSubscribed, null)

        init {
            viewModelScope.launch {
                controller.status
                    .map { it.last?.atMs }
                    .distinctUntilChanged()
                    .drop(1)
                    .collect { checkAccess() }
            }
        }

        private fun zone() = ZoneId.systemDefault()

        fun setEnabled(enabled: Boolean) = change { settings.setEnabled(enabled) }

        fun setWifiOnly(wifiOnly: Boolean) = change { settings.setWifiOnly(wifiOnly) }

        fun saveAddress(input: String): Boolean {
            val url = ServerUrl.normalize(input) ?: return false
            change { settings.setBaseUrl(url) }
            return true
        }

        fun saveAddMusicPage(input: String): Boolean {
            val page = if (input.isBlank()) null else ServerUrl.normalizePage(input) ?: return false
            change { settings.setAddMusicPage(page) }
            return true
        }

        fun saveToken(input: String): Boolean {
            val token = input.trim()
            if (!TOKEN.matches(token)) return false
            change { tokens.save(token) }
            return true
        }

        fun clearToken() = change { tokens.clear() }

        fun syncNow() {
            forgetMessages()
            viewModelScope.launch {
                val report = (controller.syncNow() as? StartResult.Blocked)?.report
                notes.update { it.copy(blocked = report) }
            }
        }

        fun cancel() = controller.cancel()

        fun answer(question: QuestionUi) {
            forgetMessages()
            viewModelScope.launch {
                if (question.allowsShrink) {
                    controller.allowShrink(question.key)
                } else {
                    controller.confirm(question.key)
                }
            }
        }

        fun openTailscale() {
            if (!tailscale.open()) notes.update { it.copy(notice = NO_TAILSCALE) }
        }

        fun checkAccess() {
            viewModelScope.launch { refreshAccess() }
        }

        fun allowWrite(openPicker: (String) -> Unit) {
            forgetMessages()
            viewModelScope.launch {
                val folder = library.musicRoot.first() ?: return@launch
                if (!takeAndCheck(folder.treeUri)) openPicker(folder.treeUri)
            }
        }

        fun folderPicked(treeUri: String?) {
            if (treeUri == null) return
            viewModelScope.launch {
                val folder = library.musicRoot.first() ?: return@launch
                if (treeUri == folder.treeUri) {
                    takeAndCheck(treeUri)
                } else {
                    val wrong = "That is a different folder. Choose ${folder.displayPath()}."
                    notes.update { it.copy(notice = wrong) }
                }
            }
        }

        private suspend fun takeAndCheck(treeUri: String): Boolean {
            val granted = writeGrant.take(treeUri) && refreshAccess() == WriteAccess.Ready
            if (granted) notes.update { it.copy(notice = GRANTED) }
            return granted
        }

        private suspend fun refreshAccess(): WriteAccess {
            val access = writer.access()
            notes.update { it.copy(access = access) }
            return access
        }

        private fun forgetMessages() = notes.update { it.copy(blocked = null, notice = null) }

        private fun change(save: suspend () -> Unit) {
            forgetMessages()
            viewModelScope.launch { save() }
        }
    }
