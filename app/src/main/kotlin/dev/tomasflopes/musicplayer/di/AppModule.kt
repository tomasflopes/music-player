package dev.tomasflopes.musicplayer.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.tomasflopes.musicplayer.core.model.config.LibraryConfig
import dev.tomasflopes.musicplayer.core.model.undo.SingleUndoSlot
import dev.tomasflopes.musicplayer.core.model.undo.UndoSlot
import dev.tomasflopes.musicplayer.core.taste.config.TasteConfig
import dev.tomasflopes.musicplayer.playback.CoverBitmapSource
import dev.tomasflopes.musicplayer.ui.art.CachedCoverTints
import dev.tomasflopes.musicplayer.ui.art.CoverArtBitmapSource
import dev.tomasflopes.musicplayer.ui.art.CoverArtLoader
import dev.tomasflopes.musicplayer.ui.art.CoverTints
import dev.tomasflopes.musicplayer.ui.art.MediaStoreCoverArtLoader
import dev.tomasflopes.musicplayer.ui.search.CoreSearchEngineFactory
import dev.tomasflopes.musicplayer.ui.search.SearchEngineFactory
import dev.tomasflopes.musicplayer.ui.search.SearchWorkDispatcher
import dev.tomasflopes.musicplayer.ui.sound.SoundWorkDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.time.Clock
import javax.inject.Singleton

private const val TINT_PIXELS = 32

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun libraryConfig() = LibraryConfig()

    @Provides
    @Singleton
    fun tasteConfig() = TasteConfig()

    @Provides
    @Singleton
    fun clock(): Clock = Clock.systemUTC()

    @Provides
    @Singleton
    fun undoSlot(): UndoSlot = SingleUndoSlot()

    @Provides
    @Singleton
    fun coverArtLoader(
        @ApplicationContext context: Context,
    ): CoverArtLoader = MediaStoreCoverArtLoader(context.contentResolver, context.filesDir)

    @Provides
    @Singleton
    fun coverTints(loader: CoverArtLoader): CoverTints =
        CachedCoverTints({ song ->
            loader.load(song, TINT_PIXELS)?.let { cover ->
                IntArray(cover.width * cover.height).also { cover.readPixels(it) }
            }
        })

    @Provides
    @Singleton
    fun coverBitmapSource(loader: CoverArtLoader): CoverBitmapSource = CoverArtBitmapSource(loader)

    @Provides
    @Singleton
    fun searchEngineFactory(): SearchEngineFactory = CoreSearchEngineFactory()

    @Provides
    @SearchWorkDispatcher
    fun searchWorkDispatcher(): CoroutineDispatcher = Dispatchers.Default

    @Provides
    @SoundWorkDispatcher
    fun soundWorkDispatcher(): CoroutineDispatcher = Dispatchers.Default
}
