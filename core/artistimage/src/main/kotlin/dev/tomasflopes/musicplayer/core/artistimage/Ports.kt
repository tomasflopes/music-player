package dev.tomasflopes.musicplayer.core.artistimage

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import kotlinx.coroutines.flow.Flow

fun interface DeezerClient {
    suspend fun searchArtists(
        query: String,
        limit: Int,
    ): String?
}

fun interface ArtistNameMatcher {
    fun matches(
        tagName: String,
        candidateName: String,
    ): Boolean
}

fun interface OnlinePolicy {
    suspend fun allowed(): Boolean
}

fun interface TimeSource {
    fun nowMs(): Long
}

data class ArtistImageLookup(
    val pictureUrl: String?,
    val checkedAtMs: Long,
)

interface ArtistImageLookupCache {
    suspend fun get(id: ArtistId): ArtistImageLookup?

    suspend fun put(
        id: ArtistId,
        lookup: ArtistImageLookup,
    )
}

sealed interface ArtistImageChoice {
    data class Remote(
        val url: String,
    ) : ArtistImageChoice

    data class LocalFile(
        val fileName: String,
    ) : ArtistImageChoice

    data object Generated : ArtistImageChoice
}

interface ArtistImageOverrideStore {
    suspend fun get(id: ArtistId): ArtistImageChoice?

    suspend fun set(
        id: ArtistId,
        choice: ArtistImageChoice,
    )

    suspend fun clear(id: ArtistId)
}

fun interface ArtistCovers {
    suspend fun coverSongs(
        id: ArtistId,
        limit: Int,
    ): List<Song>
}

fun interface LocalImageFiles {
    suspend fun delete(fileName: String)
}

// Stored by name in the settings: never rename.
enum class OnlineMode {
    OFF,
    WIFI_ONLY,
    ALWAYS,
    ;

    companion object {
        val DEFAULT = WIFI_ONLY
    }
}

interface ArtistPhotoSettings {
    val mode: Flow<OnlineMode>

    suspend fun setMode(mode: OnlineMode)
}

enum class NetworkKind { NONE, METERED, UNMETERED }

fun OnlineMode.allowsRequest(network: NetworkKind): Boolean =
    when (this) {
        OnlineMode.OFF -> false
        OnlineMode.WIFI_ONLY -> network == NetworkKind.UNMETERED
        OnlineMode.ALWAYS -> network != NetworkKind.NONE
    }
