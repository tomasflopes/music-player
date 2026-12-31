package dev.tomasflopes.musicplayer.ui.navigation

import androidx.compose.runtime.staticCompositionLocalOf
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.ui.library.album.AlbumRoute
import dev.tomasflopes.musicplayer.ui.library.artist.ArtistRoute

sealed interface SongPage {
    val route: String
    val pattern: String
    val argument: String
    val id: Long

    data class Album(
        val album: AlbumId,
    ) : SongPage {
        override val route get() = AlbumRoute.create(album)
        override val pattern get() = AlbumRoute.PATTERN
        override val argument get() = AlbumRoute.ARG_ID
        override val id get() = album.value
    }

    data class Artist(
        val artist: ArtistId,
    ) : SongPage {
        override val route get() = ArtistRoute.create(artist)
        override val pattern get() = ArtistRoute.PATTERN
        override val argument get() = ArtistRoute.ARG_ID
        override val id get() = artist.value
    }
}

fun Song.titlePage(): SongPage = albumId?.let { SongPage.Album(it) } ?: SongPage.Artist(artistId)

fun SongPage.isShowing(
    shownPattern: String?,
    shownId: Long?,
): Boolean = shownPattern == pattern && shownId == id

val LocalOpenPage = staticCompositionLocalOf<(SongPage) -> Unit> { {} }
