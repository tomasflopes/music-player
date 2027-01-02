package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.tomasflopes.musicplayer.core.artistimage.ArtistRef
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.ui.art.LocalArtistAnswers
import dev.tomasflopes.musicplayer.ui.art.LocalArtistImageHost
import dev.tomasflopes.musicplayer.ui.library.artist.photoModel

@Composable
internal fun rememberSongPhoto(
    song: Song,
    mayLookUp: Boolean,
): Any? {
    val host = LocalArtistImageHost.current ?: return null
    val answers = LocalArtistAnswers.current
    var image by remember(host, song.artistId, answers) { mutableStateOf(host.resolver.peek(song.artistId)) }
    if (mayLookUp) {
        LaunchedEffect(host, song.artistId, answers) {
            if (image == null) image = host.resolver.resolve(ArtistRef(song.artistId, song.artistName))
        }
    }
    return image?.let { photoModel(host, it) }
}
