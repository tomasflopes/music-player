package dev.tomasflopes.musicplayer.data.sync

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.tomasflopes.musicplayer.core.sync.LastRun
import dev.tomasflopes.musicplayer.core.sync.PendingDecision
import dev.tomasflopes.musicplayer.core.sync.SyncMetaStore
import dev.tomasflopes.musicplayer.core.sync.SyncReportCodec
import dev.tomasflopes.musicplayer.core.sync.SyncSettings
import dev.tomasflopes.musicplayer.core.sync.SyncSettingsStore
import dev.tomasflopes.musicplayer.core.sync.SyncStatusStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Qualifier

/** The `sync` DataStore file: sync keeps its state out of `settings`. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class SyncPreferences

internal val SYNC_ENABLED = booleanPreferencesKey("sync_enabled")
internal val SYNC_BASE_URL = stringPreferencesKey("sync_base_url")
internal val SYNC_WIFI_ONLY = booleanPreferencesKey("sync_wifi_only")
internal val PROFILES_ETAG = stringPreferencesKey("profiles_etag")
internal val LAST_RUN = stringPreferencesKey("last_run")
internal val PENDING = stringPreferencesKey("pending")

class DataStoreSyncSettingsStore(
    private val store: DataStore<Preferences>,
) : SyncSettingsStore {
    override val settings: Flow<SyncSettings> =
        store.data
            .map {
                SyncSettings(
                    enabled = it[SYNC_ENABLED] ?: false,
                    baseUrl = it[SYNC_BASE_URL],
                    wifiOnly = it[SYNC_WIFI_ONLY] ?: true,
                )
            }.distinctUntilChanged()

    override suspend fun setEnabled(enabled: Boolean) {
        store.edit { it[SYNC_ENABLED] = enabled }
    }

    override suspend fun setBaseUrl(baseUrl: String?) {
        store.edit { prefs ->
            val url = baseUrl?.trim()?.takeIf { it.isNotEmpty() }
            if (url == null) prefs.remove(SYNC_BASE_URL) else prefs[SYNC_BASE_URL] = url
        }
    }

    override suspend fun setWifiOnly(wifiOnly: Boolean) {
        store.edit { it[SYNC_WIFI_ONLY] = wifiOnly }
    }
}

class DataStoreSyncMetaStore(
    private val store: DataStore<Preferences>,
) : SyncMetaStore {
    override suspend fun profilesEtag(): String? = store.data.first()[PROFILES_ETAG]

    override suspend fun setProfilesEtag(etag: String?) {
        store.edit { if (etag == null) it.remove(PROFILES_ETAG) else it[PROFILES_ETAG] = etag }
    }
}

/** The last run and the pending decision, as JSON from [SyncReportCodec]. Unreadable text reads as none. */
class DataStoreSyncStatusStore(
    private val store: DataStore<Preferences>,
) : SyncStatusStore {
    override val last: Flow<LastRun?> =
        store.data.map { prefs -> prefs[LAST_RUN]?.let(SyncReportCodec::decodeLastRun) }.distinctUntilChanged()

    override val pending: Flow<PendingDecision?> =
        store.data.map { prefs -> prefs[PENDING]?.let(SyncReportCodec::decodePending) }.distinctUntilChanged()

    override suspend fun save(
        last: LastRun,
        pending: PendingDecision?,
    ) {
        store.edit {
            it[LAST_RUN] = SyncReportCodec.encode(last)
            if (pending == null) it.remove(PENDING) else it[PENDING] = SyncReportCodec.encode(pending)
        }
    }
}
