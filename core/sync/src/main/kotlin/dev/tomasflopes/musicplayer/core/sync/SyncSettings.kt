package dev.tomasflopes.musicplayer.core.sync

import kotlinx.coroutines.flow.Flow

data class SyncSettings(
    val enabled: Boolean = false,
    val baseUrl: String? = null,
    val wifiOnly: Boolean = true,
    val addMusicPage: String? = null,
)

interface SyncSettingsStore {
    val settings: Flow<SyncSettings>

    suspend fun setEnabled(enabled: Boolean)

    suspend fun setBaseUrl(baseUrl: String?)

    suspend fun setWifiOnly(wifiOnly: Boolean)

    suspend fun setAddMusicPage(page: String?)
}

interface SyncTokenStore {
    val hasToken: Flow<Boolean>

    suspend fun read(): String?

    suspend fun save(token: String)

    suspend fun clear()
}

enum class NetworkState { NONE, METERED, UNMETERED }

fun interface NetworkCheck {
    fun current(): NetworkState
}
