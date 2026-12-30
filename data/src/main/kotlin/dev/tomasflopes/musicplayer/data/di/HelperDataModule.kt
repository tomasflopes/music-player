package dev.tomasflopes.musicplayer.data.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tomasflopes.musicplayer.core.model.ports.LastPlayedMixSource
import dev.tomasflopes.musicplayer.core.taste.helper.HelperCloses
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import dev.tomasflopes.musicplayer.data.repo.RoomPlayHistory
import dev.tomasflopes.musicplayer.data.settings.DataStoreHelperCloses

/** The ports of the "Looking for something else?" card (ADR 0153). */
@Module
@InstallIn(SingletonComponent::class)
object HelperDataModule {
    @Provides fun lastPlayedMixes(db: MusicDatabase): LastPlayedMixSource = RoomPlayHistory(db)

    @Provides fun helperCloses(store: DataStore<Preferences>): HelperCloses = DataStoreHelperCloses(store)
}
