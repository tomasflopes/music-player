package dev.tomasflopes.musicplayer.data.di

import android.content.Context
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.work.WorkManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.tomasflopes.musicplayer.core.artistimage.ArtistNameMatcher
import dev.tomasflopes.musicplayer.core.artistimage.ModeOnlinePolicy
import dev.tomasflopes.musicplayer.core.artistimage.TimeSource
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverCandidates
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverEditor
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverFetcher
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverFiles
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverRequests
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverScheduler
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverSettings
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverStore
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumMatch
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.DeezerAlbumClient
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.ImageDownloader
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.RequestPacer
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.AlbumTrackFetcher
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.AlbumTrackStore
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.MissingSongStore
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.MissingSongs
import dev.tomasflopes.musicplayer.core.artistimage.albumtrack.TrackMatch
import dev.tomasflopes.musicplayer.core.search.TextNormalizer
import dev.tomasflopes.musicplayer.core.search.artistKey
import dev.tomasflopes.musicplayer.data.albumcover.AlbumCoverFileStore
import dev.tomasflopes.musicplayer.data.albumcover.AlbumTrackRequest
import dev.tomasflopes.musicplayer.data.albumcover.DataStoreAlbumCoverSettings
import dev.tomasflopes.musicplayer.data.albumcover.RoomAlbumCoverStore
import dev.tomasflopes.musicplayer.data.albumcover.RoomAlbumTrackStore
import dev.tomasflopes.musicplayer.data.albumcover.RoomMissingSongStore
import dev.tomasflopes.musicplayer.data.albumcover.SchedulingAlbumCoverSettings
import dev.tomasflopes.musicplayer.data.albumcover.WorkManagerAlbumCoverScheduler
import dev.tomasflopes.musicplayer.data.artistimage.HttpUrlDeezerClient
import dev.tomasflopes.musicplayer.data.artistimage.networkKind
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import javax.inject.Singleton

private fun decodesAsImage(bytes: ByteArray): Boolean {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    return bounds.outWidth > 0 && bounds.outHeight > 0
}

private fun artistKeys(name: String): Set<String> = setOf(artistKey(name), artistKey(name.replace('$', 's'))) - ""

@Module
@InstallIn(SingletonComponent::class)
object AlbumCoverDataModule {
    @Provides
    fun albumClient(client: HttpUrlDeezerClient): DeezerAlbumClient = client

    @Provides
    fun imageDownloader(client: HttpUrlDeezerClient): ImageDownloader = client

    @Provides
    @Singleton
    fun store(db: MusicDatabase): AlbumCoverStore = RoomAlbumCoverStore(db.albumCoverDao())

    @Provides
    @Singleton
    fun fileStore(
        @ApplicationContext context: Context,
    ): AlbumCoverFileStore = AlbumCoverFileStore(context.filesDir, ::decodesAsImage)

    @Provides
    fun files(store: AlbumCoverFileStore): AlbumCoverFiles = store

    @Provides
    @Singleton
    fun workScheduler(
        workManager: WorkManager,
        store: DataStore<Preferences>,
    ) = WorkManagerAlbumCoverScheduler(workManager, DataStoreAlbumCoverSettings(store).mode)

    @Provides
    fun scheduler(work: WorkManagerAlbumCoverScheduler): AlbumCoverScheduler = work

    @Provides
    fun trackRequest(work: WorkManagerAlbumCoverScheduler): AlbumTrackRequest = work.tracks

    @Provides
    @Singleton
    fun trackStore(db: MusicDatabase): AlbumTrackStore = RoomAlbumTrackStore(db.albumTrackDao(), db.albumCoverDao())

    @Provides
    @Singleton
    fun missingStore(db: MusicDatabase): MissingSongStore = RoomMissingSongStore(db.albumTrackDao(), ::artistKeys)

    @Provides
    @Singleton
    fun missingSongs(
        store: MissingSongStore,
        matcher: ArtistNameMatcher,
    ) = MissingSongs(store, ::artistKeys, TrackMatch(matcher, TextNormalizer::variants))

    @Provides
    @Singleton
    fun trackFetcher(
        store: AlbumTrackStore,
        client: DeezerAlbumClient,
        matcher: ArtistNameMatcher,
        requests: AlbumCoverRequests,
        time: TimeSource,
    ) = AlbumTrackFetcher(
        store,
        client,
        AlbumMatch(matcher, TextNormalizer::variants),
        TrackMatch(matcher, TextNormalizer::variants),
        requests,
        time,
    )

    @Provides
    @Singleton
    fun settings(
        store: DataStore<Preferences>,
        scheduler: AlbumCoverScheduler,
    ): AlbumCoverSettings = SchedulingAlbumCoverSettings(DataStoreAlbumCoverSettings(store), scheduler)

    @Provides
    @Singleton
    fun pacer(time: TimeSource): RequestPacer = RequestPacer(time)

    @Provides
    @Singleton
    fun requests(
        @ApplicationContext context: Context,
        settings: AlbumCoverSettings,
        pacer: RequestPacer,
    ): AlbumCoverRequests {
        val connectivity = checkNotNull(context.getSystemService(ConnectivityManager::class.java))
        return AlbumCoverRequests(ModeOnlinePolicy(settings.mode) { connectivity.networkKind() }, pacer)
    }

    @Provides
    fun candidates(
        client: DeezerAlbumClient,
        requests: AlbumCoverRequests,
        matcher: ArtistNameMatcher,
    ) = AlbumCoverCandidates(client, requests, AlbumMatch(matcher, TextNormalizer::variants))

    @Provides
    fun editor(
        store: AlbumCoverStore,
        files: AlbumCoverFiles,
        images: ImageDownloader,
        requests: AlbumCoverRequests,
        time: TimeSource,
        scheduler: AlbumCoverScheduler,
    ) = AlbumCoverEditor(store, files, images, requests, time, scheduler)

    @Provides
    @Singleton
    fun fetcher(
        store: AlbumCoverStore,
        files: AlbumCoverFiles,
        client: DeezerAlbumClient,
        images: ImageDownloader,
        matcher: ArtistNameMatcher,
        requests: AlbumCoverRequests,
        time: TimeSource,
    ) = AlbumCoverFetcher(
        store,
        files,
        client,
        images,
        AlbumMatch(matcher, TextNormalizer::variants),
        requests,
        time,
    )
}
