package dev.tomasflopes.musicplayer.data.analysis

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class ProfileRolloutStore
    @Inject
    constructor(
        private val store: DataStore<Preferences>,
    ) {
        val completeImports: Flow<Set<Int>> =
            store.data
                .map { prefs -> prefs[COMPLETE].orEmpty().map { it.toInt() }.toSet() }
                .distinctUntilChanged()

        suspend fun completeImport(version: Int) {
            store.edit { it[COMPLETE] = it[COMPLETE].orEmpty() + version.toString() }
        }

        suspend fun switchedTo(): Int = store.data.first()[SWITCHED] ?: 0

        suspend fun switched(version: Int) {
            store.edit { it[SWITCHED] = maxOf(version, it[SWITCHED] ?: 0) }
        }

        private companion object {
            val COMPLETE = stringSetPreferencesKey("profile_complete_imports")
            val SWITCHED = intPreferencesKey("profile_switched_to")
        }
    }
