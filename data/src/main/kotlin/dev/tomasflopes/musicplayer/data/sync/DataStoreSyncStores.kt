package dev.tomasflopes.musicplayer.data.sync

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import dev.tomasflopes.musicplayer.core.sync.LastRun
import dev.tomasflopes.musicplayer.core.sync.PartialEntry
import dev.tomasflopes.musicplayer.core.sync.PartialJournal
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
import org.json.JSONException
import org.json.JSONObject
import javax.inject.Qualifier

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class SyncPreferences

internal val SYNC_ENABLED = booleanPreferencesKey("sync_enabled")
internal val SYNC_BASE_URL = stringPreferencesKey("sync_base_url")
internal val SYNC_WIFI_ONLY = booleanPreferencesKey("sync_wifi_only")
internal val SYNC_ADD_MUSIC_PAGE = stringPreferencesKey("sync_add_music_page")
internal val PROFILES_ETAG = stringPreferencesKey("profiles_etag")
internal val STYLES_ETAG = stringPreferencesKey("styles_etag")
internal val LAST_RUN = stringPreferencesKey("last_run")
internal val PENDING = stringPreferencesKey("pending")
internal val SYNCED_ROOT = stringPreferencesKey("synced_root")
internal val PARTIALS = stringSetPreferencesKey("partials")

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
                    addMusicPage = it[SYNC_ADD_MUSIC_PAGE],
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

    override suspend fun setAddMusicPage(page: String?) {
        store.edit { prefs ->
            val url = page?.trim()?.takeIf { it.isNotEmpty() }
            if (url == null) prefs.remove(SYNC_ADD_MUSIC_PAGE) else prefs[SYNC_ADD_MUSIC_PAGE] = url
        }
    }
}

class DataStoreSyncMetaStore(
    private val store: DataStore<Preferences>,
) : SyncMetaStore {
    override suspend fun profilesEtag(): String? = store.data.first()[PROFILES_ETAG]

    override suspend fun setProfilesEtag(etag: String?) {
        store.edit { if (etag == null) it.remove(PROFILES_ETAG) else it[PROFILES_ETAG] = etag }
    }

    override suspend fun stylesEtag(): String? = store.data.first()[STYLES_ETAG]

    override suspend fun setStylesEtag(etag: String?) {
        store.edit { if (etag == null) it.remove(STYLES_ETAG) else it[STYLES_ETAG] = etag }
    }

    override suspend fun syncedRoot(): String? = store.data.first()[SYNCED_ROOT]

    override suspend fun setSyncedRoot(root: String) {
        store.edit { it[SYNCED_ROOT] = root }
    }
}

class DataStorePartialJournal(
    private val store: DataStore<Preferences>,
) : PartialJournal {
    override suspend fun all(root: String): List<PartialEntry> =
        store.data
            .first()[PARTIALS]
            .orEmpty()
            .mapNotNull(::decode)
            .filter { it.first == root }
            .map { it.second }

    override suspend fun add(
        root: String,
        path: String,
        version: Long,
    ) = change { it + (root to PartialEntry(path, version)) }

    override suspend fun remove(
        root: String,
        path: String,
        version: Long,
    ) = change { it - (root to PartialEntry(path, version)) }

    private suspend fun change(edit: (Set<Pair<String, PartialEntry>>) -> Set<Pair<String, PartialEntry>>) {
        store.edit { prefs ->
            val now = prefs[PARTIALS].orEmpty().mapNotNullTo(LinkedHashSet(), ::decode)
            prefs[PARTIALS] = edit(now).mapTo(LinkedHashSet(), ::encode)
        }
    }

    private fun encode(entry: Pair<String, PartialEntry>): String =
        JSONObject()
            .put("root", entry.first)
            .put("path", entry.second.path)
            .put("version", entry.second.version)
            .toString()

    private fun decode(text: String): Pair<String, PartialEntry>? =
        try {
            JSONObject(text).let { it.getString("root") to PartialEntry(it.getString("path"), it.getLong("version")) }
        } catch (ignored: JSONException) {
            null
        }
}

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
