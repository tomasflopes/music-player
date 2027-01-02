package dev.tomasflopes.musicplayer.di

import android.content.Context
import android.util.Log
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.tomasflopes.musicplayer.core.model.lists.DynamicListProvider
import dev.tomasflopes.musicplayer.core.model.mixes.MixReader
import dev.tomasflopes.musicplayer.core.model.ports.LastPlayedMixSource
import dev.tomasflopes.musicplayer.core.model.ports.LibraryScanController
import dev.tomasflopes.musicplayer.core.model.ports.PlayHistoryReader
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.sync.SyncSettingsStore
import dev.tomasflopes.musicplayer.core.sync.SyncTokenStore
import dev.tomasflopes.musicplayer.core.taste.shortcuts.ShortcutChoices
import dev.tomasflopes.musicplayer.helper.StartHelperChoice
import dev.tomasflopes.musicplayer.radio.ShortMessages
import dev.tomasflopes.musicplayer.shortcut.AndroidShortcutSink
import dev.tomasflopes.musicplayer.shortcut.FindShortcuts
import dev.tomasflopes.musicplayer.shortcut.RunShortcut
import dev.tomasflopes.musicplayer.shortcut.ShortcutPublisher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ShortcutModule {
    @Provides fun findShortcuts(
        mixes: MixReader,
        lastPlayed: LastPlayedMixSource,
        providers: Set<@JvmSuppressWildcards DynamicListProvider>,
        songs: SongReader,
        settings: SyncSettingsStore,
        tokens: SyncTokenStore,
    ) = FindShortcuts(mixes, lastPlayed, providers, songs, ShortcutChoices(), syncSetUp(settings, tokens))

    private fun syncSetUp(
        settings: SyncSettingsStore,
        tokens: SyncTokenStore,
    ) = combine(settings.settings, tokens.hasToken) { s, hasToken ->
        s.enabled && !s.baseUrl.isNullOrBlank() && hasToken
    }.distinctUntilChanged()

    @Provides fun runShortcut(
        mixes: MixReader,
        start: StartHelperChoice,
        messages: ShortMessages,
    ) = RunShortcut(mixes, { start(it) }, messages)

    @Provides @Singleton
    fun shortcutPublisher(
        @ApplicationContext context: Context,
        find: Lazy<FindShortcuts>,
        mixes: Lazy<MixReader>,
        history: Lazy<PlayHistoryReader>,
        scanner: Lazy<LibraryScanController>,
        settings: Lazy<SyncSettingsStore>,
        tokens: Lazy<SyncTokenStore>,
    ) = ShortcutPublisher(
        changes = {
            combine(
                mixes.get().observeMixes(),
                history.get().observeCount(),
                scanner
                    .get()
                    .progress
                    .map { it.phase }
                    .distinctUntilChanged(),
                syncSetUp(settings.get(), tokens.get()),
            ) { all, rows, phase, sync -> listOf(all, rows, phase, sync) }
        },
        find = { find.get().invoke() },
        sink = AndroidShortcutSink(context),
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
        onFailure = { Log.w(TAG, "Shortcuts not updated", it) },
    )

    private const val TAG = "Shortcuts"
}
