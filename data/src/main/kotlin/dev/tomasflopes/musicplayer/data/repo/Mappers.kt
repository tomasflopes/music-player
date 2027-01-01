package dev.tomasflopes.musicplayer.data.repo

import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverKind
import dev.tomasflopes.musicplayer.core.model.Album
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.Artist
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.search.DisplayArtist
import dev.tomasflopes.musicplayer.data.albumcover.coverFolder
import dev.tomasflopes.musicplayer.data.db.dao.AlbumRow
import dev.tomasflopes.musicplayer.data.db.dao.ArtistRow
import dev.tomasflopes.musicplayer.data.db.dao.SongRefRow
import dev.tomasflopes.musicplayer.data.db.dao.SongRow
import dev.tomasflopes.musicplayer.data.db.entity.mediaStoreContentUri

internal fun SongRow.toSong(): Song {
    val borrowed =
        donorVolume
            ?.takeUnless { song.hasCover }
            ?.let { mediaStoreContentUri(it, checkNotNull(donorMediaId)) }
    val kept =
        keptFile?.takeUnless { song.hasCover || borrowed != null }?.let { name ->
            "${coverFolder(AlbumCoverKind.valueOf(checkNotNull(keptKind)))}/$name"
        }
    return Song(
        id = SongId(song.id),
        title = song.title,
        artistId = ArtistId(song.artistId),
        artistName = DisplayArtist.of(artistName, song.fileName),
        albumId = song.albumId?.let(::AlbumId),
        albumTitle = albumTitle,
        albumArtist = song.albumArtist,
        trackNumber = countedTrack,
        discNumber = countedDisc,
        durationMs = song.durationMs,
        volumeName = song.volumeName,
        path = song.path,
        fileName = song.fileName,
        folderPath = song.folderPath,
        dateAddedEpochSec = song.dateAdded,
        contentUri = song.contentUri(),
        hasCover = song.hasCover || borrowed != null || kept != null,
        borrowedCoverUri = borrowed,
        keptCover = kept,
        tagArtistName = artistName,
        afterNumbered = afterNumbered,
    )
}

internal fun SongRefRow.toSongRef() = SongRef(SongId(id), ArtistId(artistId))

internal fun ArtistRow.toArtist() = Artist(ArtistId(id), name, songCount, albumCount)

internal fun AlbumRow.toAlbum() = Album(AlbumId(id), title, albumArtist, songCount, coverSongId?.let(::SongId))
