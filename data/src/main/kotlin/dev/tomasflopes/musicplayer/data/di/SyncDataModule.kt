package dev.tomasflopes.musicplayer.data.di

import android.content.Context
import android.net.ConnectivityManager
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.work.WorkManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.tomasflopes.musicplayer.core.analysis.ProfilerVersions
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.model.styles.StyleSource
import dev.tomasflopes.musicplayer.core.sync.CurrentMusicRoot
import dev.tomasflopes.musicplayer.core.sync.FreeSpace
import dev.tomasflopes.musicplayer.core.sync.LibraryRefresh
import dev.tomasflopes.musicplayer.core.sync.LibrarySync
import dev.tomasflopes.musicplayer.core.sync.LibraryWriter
import dev.tomasflopes.musicplayer.core.sync.MediaIndexer
import dev.tomasflopes.musicplayer.core.sync.NetworkCheck
import dev.tomasflopes.musicplayer.core.sync.PartialJournal
import dev.tomasflopes.musicplayer.core.sync.PhoneInventory
import dev.tomasflopes.musicplayer.core.sync.PhoneOnlyReview
import dev.tomasflopes.musicplayer.core.sync.PhoneSongRemover
import dev.tomasflopes.musicplayer.core.sync.ProfileStaging
import dev.tomasflopes.musicplayer.core.sync.RecentlyAddedDates
import dev.tomasflopes.musicplayer.core.sync.ReviewStore
import dev.tomasflopes.musicplayer.core.sync.SongDownloader
import dev.tomasflopes.musicplayer.core.sync.SongDownloaderFactory
import dev.tomasflopes.musicplayer.core.sync.StyleStaging
import dev.tomasflopes.musicplayer.core.sync.SyncConfig
import dev.tomasflopes.musicplayer.core.sync.SyncController
import dev.tomasflopes.musicplayer.core.sync.SyncMetaStore
import dev.tomasflopes.musicplayer.core.sync.SyncPlanner
import dev.tomasflopes.musicplayer.core.sync.SyncSettingsStore
import dev.tomasflopes.musicplayer.core.sync.SyncStatusStore
import dev.tomasflopes.musicplayer.core.sync.SyncTokenStore
import dev.tomasflopes.musicplayer.core.sync.SyncedFileStore
import dev.tomasflopes.musicplayer.data.analysis.ProfileImporter
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import dev.tomasflopes.musicplayer.data.scan.WorkManagerScanController
import dev.tomasflopes.musicplayer.data.styles.RoomStyleSource
import dev.tomasflopes.musicplayer.data.styles.StyleImporter
import dev.tomasflopes.musicplayer.data.sync.AndroidMediaIndexer
import dev.tomasflopes.musicplayer.data.sync.AndroidNetworkCheck
import dev.tomasflopes.musicplayer.data.sync.DataStorePartialJournal
import dev.tomasflopes.musicplayer.data.sync.DataStoreSyncMetaStore
import dev.tomasflopes.musicplayer.data.sync.DataStoreSyncSettingsStore
import dev.tomasflopes.musicplayer.data.sync.DataStoreSyncStatusStore
import dev.tomasflopes.musicplayer.data.sync.FileProfileStaging
import dev.tomasflopes.musicplayer.data.sync.FileStyleStaging
import dev.tomasflopes.musicplayer.data.sync.KeystoreSyncTokenStore
import dev.tomasflopes.musicplayer.data.sync.MediaStoreFilesInventory
import dev.tomasflopes.musicplayer.data.sync.RoomRecentlyAddedDates
import dev.tomasflopes.musicplayer.data.sync.RoomReviewStore
import dev.tomasflopes.musicplayer.data.sync.RoomSyncedFileStore
import dev.tomasflopes.musicplayer.data.sync.SafLibraryWriter
import dev.tomasflopes.musicplayer.data.sync.StatFsFreeSpace
import dev.tomasflopes.musicplayer.data.sync.SyncPreferences
import dev.tomasflopes.musicplayer.data.sync.WorkManagerLibraryRefresh
import dev.tomasflopes.musicplayer.data.sync.WorkManagerSyncController
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
@Suppress("TooManyFunctions") // one provider per sync dependency
object SyncDataModule {
    @Provides
    fun libraryWriter(
        @ApplicationContext context: Context,
        settings: SettingsRepository,
        journal: PartialJournal,
    ): LibraryWriter = SafLibraryWriter(context.contentResolver, settings, journal)

    @Provides
    fun partialJournal(
        @SyncPreferences store: DataStore<Preferences>,
    ): PartialJournal = DataStorePartialJournal(store)

    @Provides
    fun currentMusicRoot(settings: SettingsRepository): CurrentMusicRoot =
        CurrentMusicRoot { settings.musicRoot.first()?.treeUri }

    @Provides
    fun phoneInventory(
        @ApplicationContext context: Context,
        settings: SettingsRepository,
    ): PhoneInventory = MediaStoreFilesInventory(context.contentResolver, settings)

    @Provides
    fun mediaIndexer(
        @ApplicationContext context: Context,
        settings: SettingsRepository,
    ): MediaIndexer = AndroidMediaIndexer(context, settings)

    @Provides
    fun songDownloaderFactory(
        writer: LibraryWriter,
        indexer: MediaIndexer,
    ): SongDownloaderFactory = SongDownloaderFactory { source -> SongDownloader(source, writer, indexer) }

    @Provides
    @Suppress("LongParameterList") // Hilt dependency list
    fun phoneOnlyReview(
        writer: LibraryWriter,
        indexer: MediaIndexer,
        reviews: ReviewStore,
        synced: SyncedFileStore,
        refresh: LibraryRefresh,
        sync: SyncController,
        meta: SyncMetaStore,
        root: CurrentMusicRoot,
    ): PhoneOnlyReview =
        PhoneOnlyReview(
            writer,
            PhoneSongRemover(writer, indexer),
            reviews,
            synced,
            refresh,
            syncRunning = { sync.status.first().running },
            otherFolder = { root.treeUri() != meta.syncedRoot() },
        )

    @Provides
    fun syncedFileStore(db: MusicDatabase): SyncedFileStore = RoomSyncedFileStore(db)

    @Provides
    fun reviewStore(db: MusicDatabase): ReviewStore = RoomReviewStore(db)

    @Provides
    fun recentlyAddedDates(
        db: MusicDatabase,
        settings: SettingsRepository,
    ): RecentlyAddedDates = RoomRecentlyAddedDates(db, settings)

    @Provides
    @Singleton
    @SyncPreferences
    fun syncPreferences(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("sync") }

    @Provides
    fun syncSettingsStore(
        @SyncPreferences store: DataStore<Preferences>,
    ): SyncSettingsStore = DataStoreSyncSettingsStore(store)

    @Provides
    fun syncMetaStore(
        @SyncPreferences store: DataStore<Preferences>,
    ): SyncMetaStore = DataStoreSyncMetaStore(store)

    @Provides
    fun syncStatusStore(
        @SyncPreferences store: DataStore<Preferences>,
    ): SyncStatusStore = DataStoreSyncStatusStore(store)

    @Provides
    fun syncTokenStore(
        @SyncPreferences store: DataStore<Preferences>,
    ): SyncTokenStore = KeystoreSyncTokenStore(store)

    @Provides
    fun networkCheck(
        @ApplicationContext context: Context,
    ): NetworkCheck = AndroidNetworkCheck(context.getSystemService(ConnectivityManager::class.java))

    @Provides
    fun freeSpace(
        @ApplicationContext context: Context,
        settings: SettingsRepository,
    ): FreeSpace = StatFsFreeSpace(context, settings)

    @Provides
    fun libraryRefresh(controller: WorkManagerScanController): LibraryRefresh = WorkManagerLibraryRefresh(controller)

    @Provides
    fun profileStaging(
        @ApplicationContext context: Context,
        importer: ProfileImporter,
    ): ProfileStaging = FileProfileStaging(context.filesDir, importer)

    @Provides
    fun styleStaging(
        @ApplicationContext context: Context,
        importer: StyleImporter,
    ): StyleStaging = FileStyleStaging(context.filesDir, importer)

    @Provides
    fun styleSource(db: MusicDatabase): StyleSource = RoomStyleSource(db)

    @Provides
    fun syncConfig(): SyncConfig = SyncConfig()

    @Provides
    @Suppress("LongParameterList") // Hilt dependency list
    fun librarySync(
        writer: LibraryWriter,
        inventory: PhoneInventory,
        downloaders: SongDownloaderFactory,
        config: SyncConfig,
        store: SyncedFileStore,
        reviews: ReviewStore,
        dates: RecentlyAddedDates,
        refresh: LibraryRefresh,
        staging: ProfileStaging,
        styles: StyleStaging,
        meta: SyncMetaStore,
        freeSpace: FreeSpace,
        musicRoot: CurrentMusicRoot,
        profilers: ProfilerVersions,
    ): LibrarySync =
        LibrarySync(
            writer,
            inventory,
            downloaders,
            SyncPlanner(config),
            config,
            store,
            reviews,
            dates,
            refresh,
            staging,
            styles,
            meta,
            freeSpace,
            musicRoot,
            profilers.readable,
            System::currentTimeMillis,
        )

    @Provides
    @Singleton
    fun syncController(
        @ApplicationContext context: Context,
        settings: SyncSettingsStore,
        tokens: SyncTokenStore,
        network: NetworkCheck,
        status: SyncStatusStore,
        library: SettingsRepository,
    ): SyncController =
        WorkManagerSyncController(
            WorkManager.getInstance(context),
            settings,
            tokens,
            network,
            status,
            library.musicRoot.map { it?.treeUri },
        )
}
