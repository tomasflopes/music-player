package dev.tomasflopes.musicplayer.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import dagger.multibindings.Multibinds
import dev.tomasflopes.musicplayer.core.model.lists.DynamicListProvider
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverProvider
import dev.tomasflopes.musicplayer.core.taste.lists.RecentlyAddedProvider
import dev.tomasflopes.musicplayer.core.taste.lists.RewindProvider
import dev.tomasflopes.musicplayer.core.taste.lists.TopHundredProvider
import dev.tomasflopes.musicplayer.ui.home.HomeSection
import dev.tomasflopes.musicplayer.ui.home.sections.AnalysisHintSection
import dev.tomasflopes.musicplayer.ui.home.sections.ArtistMixesSection
import dev.tomasflopes.musicplayer.ui.home.sections.DiscoverTileLook
import dev.tomasflopes.musicplayer.ui.home.sections.DynamicListsSection
import dev.tomasflopes.musicplayer.ui.home.sections.JustAddedSection
import dev.tomasflopes.musicplayer.ui.home.sections.LanesSection
import dev.tomasflopes.musicplayer.ui.home.sections.ListTileLook
import dev.tomasflopes.musicplayer.ui.home.sections.RecentlyAddedTileLook
import dev.tomasflopes.musicplayer.ui.home.sections.RewindTileLook
import dev.tomasflopes.musicplayer.ui.home.sections.StyleMixesSection
import dev.tomasflopes.musicplayer.ui.home.sections.TopHundredTileLook
import dev.tomasflopes.musicplayer.ui.home.sections.YoursSection
import dev.tomasflopes.musicplayer.ui.settings.CrossfadeSettingsEntry
import dev.tomasflopes.musicplayer.ui.settings.ExtendSingleSongsSettingsEntry
import dev.tomasflopes.musicplayer.ui.settings.SettingsEntry
import dev.tomasflopes.musicplayer.ui.settings.analysis.AnalysisImportSettingsEntry
import dev.tomasflopes.musicplayer.ui.settings.sync.LibrarySyncSettingsEntry

@Module
@InstallIn(SingletonComponent::class)
abstract class ExtensionPointsModule {
    @Binds
    @IntoSet
    abstract fun justAddedSection(section: JustAddedSection): HomeSection

    @Binds
    @IntoSet
    abstract fun topHundredTileLook(look: TopHundredTileLook): ListTileLook

    @Binds
    @IntoSet
    abstract fun discoverTileLook(look: DiscoverTileLook): ListTileLook

    @Binds
    @IntoSet
    abstract fun recentlyAddedTileLook(look: RecentlyAddedTileLook): ListTileLook

    @Binds
    @IntoSet
    abstract fun rewindTileLook(look: RewindTileLook): ListTileLook

    @Binds
    @IntoSet
    abstract fun analysisHintSection(section: AnalysisHintSection): HomeSection

    @Binds
    @IntoSet
    abstract fun lanesSection(section: LanesSection): HomeSection

    @Binds
    @IntoSet
    abstract fun artistMixesSection(section: ArtistMixesSection): HomeSection

    @Binds
    @IntoSet
    abstract fun styleMixesSection(section: StyleMixesSection): HomeSection

    @Binds
    @IntoSet
    abstract fun yoursSection(section: YoursSection): HomeSection

    @Binds
    @IntoSet
    abstract fun dynamicListsSection(section: DynamicListsSection): HomeSection

    @Multibinds
    abstract fun settingsEntries(): Set<SettingsEntry>

    @Binds
    @IntoSet
    abstract fun crossfadeEntry(entry: CrossfadeSettingsEntry): SettingsEntry

    @Binds
    @IntoSet
    abstract fun extendSingleSongsEntry(entry: ExtendSingleSongsSettingsEntry): SettingsEntry

    @Binds
    @IntoSet
    abstract fun analysisImportEntry(entry: AnalysisImportSettingsEntry): SettingsEntry

    @Binds
    @IntoSet
    abstract fun librarySyncEntry(entry: LibrarySyncSettingsEntry): SettingsEntry

    @Binds
    @IntoSet
    abstract fun recentlyAdded(provider: RecentlyAddedProvider): DynamicListProvider

    @Binds
    @IntoSet
    abstract fun topHundred(provider: TopHundredProvider): DynamicListProvider

    @Binds
    @IntoSet
    abstract fun discover(provider: DiscoverProvider): DynamicListProvider

    @Binds
    @IntoSet
    abstract fun rewind(provider: RewindProvider): DynamicListProvider
}
