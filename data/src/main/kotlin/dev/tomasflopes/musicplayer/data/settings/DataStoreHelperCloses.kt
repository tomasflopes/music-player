package dev.tomasflopes.musicplayer.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import dev.tomasflopes.musicplayer.core.taste.helper.HelperCloses
import kotlinx.coroutines.flow.first

/** The closes of the latest day, in the same Preferences DataStore as the other settings. */
class DataStoreHelperCloses(
    private val store: DataStore<Preferences>,
) : HelperCloses {
    override suspend fun closesOn(epochDay: Long): Int = store.data.first().closesOn(epochDay)

    override suspend fun addClose(epochDay: Long) {
        store.edit {
            it[COUNT] = it.closesOn(epochDay) + 1
            it[DAY] = epochDay
        }
    }

    private fun Preferences.closesOn(epochDay: Long): Int = if (this[DAY] == epochDay) this[COUNT] ?: 0 else 0

    private companion object {
        val DAY = longPreferencesKey("helper_closes_day")
        val COUNT = intPreferencesKey("helper_closes_count")
    }
}
