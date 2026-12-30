package dev.tomasflopes.musicplayer.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import dev.tomasflopes.musicplayer.ui.story.StoryPage
import dev.tomasflopes.musicplayer.ui.story.pages.ClosingPage
import dev.tomasflopes.musicplayer.ui.story.pages.HourPage
import dev.tomasflopes.musicplayer.ui.story.pages.MinutesPage
import dev.tomasflopes.musicplayer.ui.story.pages.OpeningPage
import dev.tomasflopes.musicplayer.ui.story.pages.TopArtistPage
import dev.tomasflopes.musicplayer.ui.story.pages.TopSongsPage

/** The story's pages (ADR 0168): one `@IntoSet` line per page. */
@Module
@InstallIn(SingletonComponent::class)
abstract class StoryModule {
    @Binds @IntoSet
    abstract fun opening(page: OpeningPage): StoryPage

    @Binds @IntoSet
    abstract fun minutes(page: MinutesPage): StoryPage

    @Binds @IntoSet
    abstract fun topArtist(page: TopArtistPage): StoryPage

    @Binds @IntoSet
    abstract fun topSongs(page: TopSongsPage): StoryPage

    @Binds @IntoSet
    abstract fun hour(page: HourPage): StoryPage

    @Binds @IntoSet
    abstract fun closing(page: ClosingPage): StoryPage
}
