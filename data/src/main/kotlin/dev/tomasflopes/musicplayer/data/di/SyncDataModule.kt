package dev.tomasflopes.musicplayer.data.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.sync.LibraryWriter
import dev.tomasflopes.musicplayer.core.sync.PhoneInventory
import dev.tomasflopes.musicplayer.data.sync.MediaStoreFilesInventory
import dev.tomasflopes.musicplayer.data.sync.SafLibraryWriter

/** Phone side of sync (ADRs 0121, 0123). Nothing in `:app` main injects these yet. */
@Module
@InstallIn(SingletonComponent::class)
object SyncDataModule {
    @Provides
    fun libraryWriter(
        @ApplicationContext context: Context,
        settings: SettingsRepository,
    ): LibraryWriter = SafLibraryWriter(context.contentResolver, settings)

    @Provides
    fun phoneInventory(
        @ApplicationContext context: Context,
        settings: SettingsRepository,
    ): PhoneInventory = MediaStoreFilesInventory(context.contentResolver, settings)
}
