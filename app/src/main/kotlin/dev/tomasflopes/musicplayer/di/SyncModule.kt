package dev.tomasflopes.musicplayer.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tomasflopes.musicplayer.core.sync.LibrarySourceFactory
import dev.tomasflopes.musicplayer.sync.HttpLibrarySourceFactory
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

private const val CONNECT_TIMEOUT_S = 5L
private const val READ_TIMEOUT_S = 30L

/** The OkHttp client of sync only, so no other `OkHttpClient` injection can pick it up. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class SyncHttp

/** The network side of sync (ADR 0127). Separate from Coil's client: no cache, no redirects. */
@Module
@InstallIn(SingletonComponent::class)
object SyncModule {
    @Provides
    @Singleton
    @SyncHttp
    fun syncHttpClient(): OkHttpClient =
        OkHttpClient
            .Builder()
            .cache(null)
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(CONNECT_TIMEOUT_S, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT_S, TimeUnit.SECONDS)
            .build()

    @Provides
    @Singleton
    fun librarySourceFactory(
        @SyncHttp client: OkHttpClient,
    ): LibrarySourceFactory = HttpLibrarySourceFactory(client)
}
