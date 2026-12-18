package dev.tomasflopes.musicplayer.debug

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import dev.tomasflopes.musicplayer.debug.synctest.SyncTestSettingsEntry
import dev.tomasflopes.musicplayer.debug.writespike.WriteSpikeSettingsEntry
import dev.tomasflopes.musicplayer.ui.settings.SettingsEntry

/** Debug builds only: puts the debug entries in the set Settings draws (ADR 0019). Release has no such module. */
@Module
@InstallIn(SingletonComponent::class)
abstract class DebugModule {
    @Binds
    @IntoSet
    abstract fun debugSettingsEntry(entry: DebugSettingsEntry): SettingsEntry

    @Binds
    @IntoSet
    abstract fun analysisBenchmarkEntry(entry: AnalysisBenchmarkSettingsEntry): SettingsEntry

    @Binds
    @IntoSet
    abstract fun consistencyReportEntry(entry: ConsistencyReportSettingsEntry): SettingsEntry

    @Binds
    @IntoSet
    abstract fun soundNeighboursEntry(entry: SoundNeighboursSettingsEntry): SettingsEntry

    @Binds
    @IntoSet
    abstract fun transitionLabEntry(entry: TransitionLabSettingsEntry): SettingsEntry

    @Binds
    @IntoSet
    abstract fun writeSpikeEntry(entry: WriteSpikeSettingsEntry): SettingsEntry

    @Binds
    @IntoSet
    abstract fun syncTestEntry(entry: SyncTestSettingsEntry): SettingsEntry
}
