package dev.tomasflopes.musicplayer.debug.writespike

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

/** The candidates of the write spike (debug builds only). */
@Module
@InstallIn(SingletonComponent::class)
object WriteSpikeModule {
    @Provides
    @IntoSet
    fun allFiles(candidate: AllFilesCandidate): WriteCandidate = candidate

    @Provides
    @IntoSet
    fun saf(candidate: SafCandidate): WriteCandidate = candidate

    @Provides
    @IntoSet
    fun mediaRequest(
        @ApplicationContext context: Context,
        folder: SpikeFolder,
        rows: MediaRows,
    ): WriteCandidate = MediaCandidate(context, folder, rows, manage = false)

    @Provides
    @IntoSet
    fun mediaManage(
        @ApplicationContext context: Context,
        folder: SpikeFolder,
        rows: MediaRows,
    ): WriteCandidate = MediaCandidate(context, folder, rows, manage = true)
}
