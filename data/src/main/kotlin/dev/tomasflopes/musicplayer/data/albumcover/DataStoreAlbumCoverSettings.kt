package dev.tomasflopes.musicplayer.data.albumcover

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.tomasflopes.musicplayer.core.artistimage.OnlineMode
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class DataStoreAlbumCoverSettings(
    private val store: DataStore<Preferences>,
) : AlbumCoverSettings {
    override val mode: Flow<OnlineMode> =
        store.data
            .map { preferences ->
                OnlineMode.entries.firstOrNull { it.name == preferences[MODE] } ?: OnlineMode.DEFAULT
            }.distinctUntilChanged()

    override suspend fun setMode(mode: OnlineMode) {
        store.edit { it[MODE] = mode.name }
    }

    private companion object {
        val MODE = stringPreferencesKey("album_covers_mode")
    }
}
