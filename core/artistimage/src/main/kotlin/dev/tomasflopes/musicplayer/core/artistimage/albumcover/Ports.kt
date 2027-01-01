package dev.tomasflopes.musicplayer.core.artistimage.albumcover

import dev.tomasflopes.musicplayer.core.artistimage.DeezerClient
import dev.tomasflopes.musicplayer.core.artistimage.OnlineMode
import dev.tomasflopes.musicplayer.core.model.AlbumId
import kotlinx.coroutines.flow.Flow

// Stored by name in the database: never rename.
enum class AlbumCoverKind { FETCHED, CHOSEN, NONE_FOUND, HIDDEN }

data class AlbumCover(
    val kind: AlbumCoverKind,
    val fileName: String?,
    val checkedAtMs: Long,
)

data class CoverlessAlbum(
    val id: AlbumId,
    val title: String,
    val albumArtist: String,
    val songArtists: List<String>,
    val cover: AlbumCover?,
) {
    val artists: List<String> get() = (listOf(albumArtist) + songArtists).filter { it.isNotBlank() }.distinct()
}

interface AlbumCoverStore {
    suspend fun coverlessAlbums(): List<CoverlessAlbum>

    suspend fun get(id: AlbumId): AlbumCover?

    suspend fun put(
        id: AlbumId,
        cover: AlbumCover,
    )

    suspend fun putUnlessChosen(covers: Map<AlbumId, AlbumCover>): List<AlbumCover>

    suspend fun remove(id: AlbumId)

    suspend fun all(): List<AlbumCover>

    suspend fun forgetDeparted()

    fun observeChanges(): Flow<Unit>

    fun observeProgress(): Flow<AlbumCoverProgress>
}

data class AlbumCoverProgress(
    val total: Int,
    val checked: Int,
    val found: Int,
)

interface AlbumCoverFiles {
    suspend fun save(
        bytes: ByteArray,
        kind: AlbumCoverKind,
    ): String?

    fun exists(
        kind: AlbumCoverKind,
        fileName: String,
    ): Boolean

    fun delete(
        kind: AlbumCoverKind,
        fileName: String,
    )

    fun olderThan(
        kind: AlbumCoverKind,
        ageMs: Long,
    ): List<String>
}

interface DeezerAlbumClient : DeezerClient {
    suspend fun searchAlbums(
        query: String,
        limit: Int,
    ): String?

    suspend fun artistAlbums(
        artistId: Long,
        limit: Int,
    ): String?

    suspend fun albumTracks(
        albumId: Long,
        limit: Int,
        index: Int,
    ): String?
}

fun interface ImageDownloader {
    suspend fun download(url: String): ByteArray?
}

interface AlbumCoverSettings {
    val mode: Flow<OnlineMode>

    suspend fun setMode(mode: OnlineMode)
}

interface AlbumCoverScheduler {
    val running: Flow<Boolean>

    suspend fun request()

    suspend fun settingChanged()
}
