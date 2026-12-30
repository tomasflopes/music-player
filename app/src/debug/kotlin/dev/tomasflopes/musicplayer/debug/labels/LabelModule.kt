package dev.tomasflopes.musicplayer.debug.labels

import android.content.Context
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import dev.tomasflopes.musicplayer.ui.settings.SettingsEntry

/** Debug builds only: the label screen's parts and its row in Settings. */
@Module
@InstallIn(SingletonComponent::class)
abstract class LabelModule {
    @Binds
    @IntoSet
    abstract fun entry(entry: LabelSettingsEntry): SettingsEntry

    @Binds
    abstract fun sessionSource(source: LibrarySessionSource): SessionSource

    @Binds
    abstract fun clipPlayer(player: ExoClipPlayer): ClipPlayer

    companion object {
        @Provides
        fun store(
            @ApplicationContext context: Context,
        ): LabelStore = LabelStore(context.filesDir.resolve("labels"))

        @Provides
        fun clock(): LabelClock = LabelClock(System::currentTimeMillis)

        @Provides
        fun fileSizes(db: MusicDatabase): FileSizes =
            FileSizes { db.soundProfileDao().importTargets().associate { it.id to it.fileSize } }
    }
}
