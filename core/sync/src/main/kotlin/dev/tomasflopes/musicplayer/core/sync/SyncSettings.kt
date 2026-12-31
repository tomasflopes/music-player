package dev.tomasflopes.musicplayer.core.sync

import kotlinx.coroutines.flow.Flow

data class SyncSettings(
    val enabled: Boolean = false,
    val baseUrl: String? = null,
    val wifiOnly: Boolean = true,
)

interface SyncSettingsStore {
    val settings: Flow<SyncSettings>

    suspend fun setEnabled(enabled: Boolean)

    suspend fun setBaseUrl(baseUrl: String?)

    suspend fun setWifiOnly(wifiOnly: Boolean)
}

/** The server's bearer token. Implementations keep it encrypted; it is never shown or logged. */
interface SyncTokenStore {
    val hasToken: Flow<Boolean>

    /** Null when none is saved or it cannot be decrypted. */
    suspend fun read(): String?

    /** Trims [token] before saving. */
    suspend fun save(token: String)

    suspend fun clear()
}

enum class NetworkState { NONE, METERED, UNMETERED }

fun interface NetworkCheck {
    fun current(): NetworkState
}
