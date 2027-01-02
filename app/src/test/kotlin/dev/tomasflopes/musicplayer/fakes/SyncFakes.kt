package dev.tomasflopes.musicplayer.fakes

import dev.tomasflopes.musicplayer.core.sync.StartResult
import dev.tomasflopes.musicplayer.core.sync.SyncController
import dev.tomasflopes.musicplayer.core.sync.SyncSettings
import dev.tomasflopes.musicplayer.core.sync.SyncSettingsStore
import dev.tomasflopes.musicplayer.core.sync.SyncStatus
import dev.tomasflopes.musicplayer.core.sync.SyncTokenStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeSyncSettingsStore(
    initial: SyncSettings = SyncSettings(),
) : SyncSettingsStore {
    override val settings = MutableStateFlow(initial)

    override suspend fun setEnabled(enabled: Boolean) = settings.update { it.copy(enabled = enabled) }

    override suspend fun setBaseUrl(baseUrl: String?) = settings.update { it.copy(baseUrl = baseUrl) }

    override suspend fun setWifiOnly(wifiOnly: Boolean) = settings.update { it.copy(wifiOnly = wifiOnly) }

    override suspend fun setAddMusicPage(page: String?) = settings.update { it.copy(addMusicPage = page) }
}

class FakeSyncTokenStore : SyncTokenStore {
    var saved: String? = null
    override val hasToken = MutableStateFlow(false)

    override suspend fun read() = saved

    override suspend fun save(token: String) {
        saved = token.trim()
        hasToken.value = true
    }

    override suspend fun clear() {
        saved = null
        hasToken.value = false
    }
}

class FakeSyncController : SyncController {
    override val status = MutableStateFlow(SyncStatus())
    var result: StartResult = StartResult.Started
    val confirmed = mutableListOf<String>()
    val shrinkAllowed = mutableListOf<String>()
    var cancelled = 0

    override suspend fun syncNow() = result

    override suspend fun confirm(manifestKey: String) {
        confirmed += manifestKey
    }

    override suspend fun allowShrink(manifestKey: String) {
        shrinkAllowed += manifestKey
    }

    override fun cancel() {
        cancelled++
    }
}
