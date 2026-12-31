package dev.tomasflopes.musicplayer.core.model.ports

import dev.tomasflopes.musicplayer.core.model.Album
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.Artist
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Folder
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.SongRef
import kotlinx.coroutines.flow.Flow

interface SongReader {
    fun observeSongs(): Flow<List<Song>>

    fun observeAddedSince(epochSec: Long): Flow<List<Song>>

    fun observeAlbumSongs(id: AlbumId): Flow<List<Song>>

    fun observeArtistSongs(id: ArtistId): Flow<List<Song>>

    fun observeFeaturedOn(id: ArtistId): Flow<List<Song>>

    fun observeFolderSongs(folderPath: String): Flow<List<Song>>

    suspend fun songsByIds(ids: List<SongId>): List<Song>

    suspend fun allSongRefs(): List<SongRef>
}

interface ArtistReader {
    fun observeArtists(): Flow<List<Artist>>

    fun observeArtist(id: ArtistId): Flow<Artist?>
}

interface AlbumReader {
    fun observeAlbums(): Flow<List<Album>>

    fun observeAlbum(id: AlbumId): Flow<Album?>

    fun observeArtistAlbums(id: ArtistId): Flow<List<Album>>
}

interface FolderReader {
    fun observeChildren(parentPath: String?): Flow<List<Folder>>
}
