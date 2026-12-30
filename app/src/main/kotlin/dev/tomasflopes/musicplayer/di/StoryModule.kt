package dev.tomasflopes.musicplayer.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import dev.tomasflopes.musicplayer.ui.story.StoryPage
import dev.tomasflopes.musicplayer.ui.story.pages.MinutesPage
import dev.tomasflopes.musicplayer.ui.story.pages.OpeningPage

/** The story's pages (ADR 0168): one `@IntoSet` line per page. */
@Module
@InstallIn(SingletonComponent::class)
abstract class StoryModule {
    @Binds @IntoSet
    abstract fun opening(page: OpeningPage): StoryPage

    @Binds @IntoSet
    abstract fun minutes(page: MinutesPage): StoryPage
}
