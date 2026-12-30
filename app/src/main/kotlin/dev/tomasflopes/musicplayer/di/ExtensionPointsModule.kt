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
import dev.tomasflopes.musicplayer.ui.home.sections.DiscoverTileLook
import dev.tomasflopes.musicplayer.ui.home.sections.DynamicListsSection
import dev.tomasflopes.musicplayer.ui.home.sections.JustAddedSection
import dev.tomasflopes.musicplayer.ui.home.sections.LanesSection
import dev.tomasflopes.musicplayer.ui.home.sections.ListTileLook
import dev.tomasflopes.musicplayer.ui.home.sections.MixesSection
import dev.tomasflopes.musicplayer.ui.home.sections.PlaylistsSection
import dev.tomasflopes.musicplayer.ui.home.sections.RecentlyAddedTileLook
import dev.tomasflopes.musicplayer.ui.home.sections.TopHundredTileLook
import dev.tomasflopes.musicplayer.ui.settings.CrossfadeSettingsEntry
import dev.tomasflopes.musicplayer.ui.settings.ExtendSingleSongsSettingsEntry
import dev.tomasflopes.musicplayer.ui.settings.SettingsEntry
import dev.tomasflopes.musicplayer.ui.settings.analysis.AnalysisImportSettingsEntry
import dev.tomasflopes.musicplayer.ui.settings.sync.LibrarySyncSettingsEntry

/**
 * Where the extension points get their implementations: one `@IntoSet` line per new Home section or dynamic list
 * (core classes stay free of annotations, plan D5). Home and its cards read these sets and never name a member.
 */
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
    abstract fun analysisHintSection(section: AnalysisHintSection): HomeSection

    @Binds
    @IntoSet
    abstract fun lanesSection(section: LanesSection): HomeSection

    @Binds
    @IntoSet
    abstract fun mixesSection(section: MixesSection): HomeSection

    @Binds
    @IntoSet
    abstract fun dynamicListsSection(section: DynamicListsSection): HomeSection

    @Binds
    @IntoSet
    abstract fun playlistsSection(section: PlaylistsSection): HomeSection

    /** Empty in release; the debug source set adds its link with an `@IntoSet` binding (ADR 0019). */
    @Multibinds
    abstract fun settingsEntries(): Set<SettingsEntry>

    /** Crossfade: a switch and a length, below the built-in rows (phase 6). */
    @Binds
    @IntoSet
    abstract fun crossfadeEntry(entry: CrossfadeSettingsEntry): SettingsEntry

    /** Extend single songs: a switch, below Crossfade (ADR 0080). */
    @Binds
    @IntoSet
    abstract fun extendSingleSongsEntry(entry: ExtendSingleSongsSettingsEntry): SettingsEntry

    @Binds
    @IntoSet
    abstract fun analysisImportEntry(entry: AnalysisImportSettingsEntry): SettingsEntry

    /** Library sync: one row that opens its own screen (ADR 0135). */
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
