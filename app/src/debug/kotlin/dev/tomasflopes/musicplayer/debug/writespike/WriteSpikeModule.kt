package dev.tomasflopes.musicplayer.debug.writespike

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository

/** The candidates of the write spike (debug builds only). */
@Module
@InstallIn(SingletonComponent::class)
object WriteSpikeModule {
    @Provides
    @IntoSet
    fun saf(candidate: SafCandidate): WriteCandidate = candidate

    @Provides
    @IntoSet
    fun libraryWriter(
        @ApplicationContext context: Context,
        settings: SettingsRepository,
    ): WriteCandidate = LibraryWriterCandidate(context.contentResolver, settings)
}
