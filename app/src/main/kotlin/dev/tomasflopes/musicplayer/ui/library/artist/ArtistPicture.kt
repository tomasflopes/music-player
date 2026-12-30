package dev.tomasflopes.musicplayer.ui.library.artist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import dev.tomasflopes.musicplayer.core.artistimage.ArtistImage
import dev.tomasflopes.musicplayer.core.artistimage.initialsOf
import dev.tomasflopes.musicplayer.core.model.Artist
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.ui.art.ArtistImageHost
import dev.tomasflopes.musicplayer.ui.art.LocalArtistImageHost
import dev.tomasflopes.musicplayer.ui.art.rememberCoverTint
import dev.tomasflopes.musicplayer.ui.art.rememberPhotoTint
import dev.tomasflopes.musicplayer.ui.art.tintFromPixels
import dev.tomasflopes.musicplayer.ui.components.CoverFill
import dev.tomasflopes.musicplayer.ui.components.LargeInitials
import dev.tomasflopes.musicplayer.ui.components.RemotePhoto
import dev.tomasflopes.musicplayer.ui.components.rememberArtistImage

/** What fills the top of an artist's page. */
internal sealed interface ArtistPicture {
    /** The owner's choice or a photo from the internet, as the avatar shows it. */
    data class Photo(
        val image: ArtistImage,
    ) : ArtistPicture

    data class Cover(
        val song: Song,
    ) : ArtistPicture

    data class Initials(
        val text: String,
    ) : ArtistPicture
}

/**
 * A photo when there is one; a generated picture (mosaic or letters) gives way to the cover of the first of [songs]
 * that has one, and without any to the letters.
 */
internal fun artistPicture(
    image: ArtistImage,
    name: String,
    songs: List<Song>,
): ArtistPicture =
    when (image) {
        is ArtistImage.Remote, is ArtistImage.LocalFile -> ArtistPicture.Photo(image)
        is ArtistImage.Collage, is ArtistImage.Initials ->
            songs.firstOrNull { it.hasCover }?.let(ArtistPicture::Cover) ?: ArtistPicture.Initials(initialsOf(name))
    }

/** The picture of [artist] and the tint it gives the page. */
@Composable
internal fun rememberArtistHeader(
    artist: Artist,
    songs: List<Song>,
): Pair<Color, @Composable (Modifier) -> Unit> {
    val host = LocalArtistImageHost.current
    val image = rememberArtistImage(host, artist.id, artist.name)
    val picture = remember(image, artist.name, songs) { artistPicture(image, artist.name, songs) }
    val model = (picture as? ArtistPicture.Photo)?.let { photoModel(host, it.image) }
    return tintOf(picture, host, model) to { modifier -> Picture(picture, host, model, artist.name, modifier) }
}

/** The tint of [artist]'s picture where there are only the avatar's own covers to go by, as in search. */
@Composable
internal fun rememberArtistTint(artist: Artist): Color {
    val host = LocalArtistImageHost.current
    val image = rememberArtistImage(host, artist.id, artist.name)
    val covers = (image as? ArtistImage.Collage)?.covers.orEmpty()
    val picture = remember(image, artist.name) { artistPicture(image, artist.name, covers) }
    val model = (picture as? ArtistPicture.Photo)?.let { photoModel(host, it.image) }
    return tintOf(picture, host, model)
}

@Composable
private fun tintOf(
    picture: ArtistPicture,
    host: ArtistImageHost?,
    model: Any?,
): Color {
    val orange = MaterialTheme.colorScheme.primary
    val photoTint = rememberPhotoTint(host, model)
    val coverTint = rememberCoverTint((picture as? ArtistPicture.Cover)?.song)
    return when (picture) {
        is ArtistPicture.Photo -> photoTint ?: MaterialTheme.colorScheme.surfaceContainerHigh
        is ArtistPicture.Cover -> coverTint
        is ArtistPicture.Initials -> remember(orange) { tintFromPixels(intArrayOf(orange.toArgb())) }
    }
}

private fun photoModel(
    host: ArtistImageHost?,
    image: ArtistImage,
): Any? =
    when (image) {
        is ArtistImage.Remote -> image.url
        is ArtistImage.LocalFile -> host?.file(image.fileName)
        else -> null
    }

@Composable
private fun Picture(
    picture: ArtistPicture,
    host: ArtistImageHost?,
    model: Any?,
    name: String,
    modifier: Modifier,
) {
    when (picture) {
        is ArtistPicture.Cover -> CoverFill(picture.song, modifier)
        is ArtistPicture.Initials -> LettersTile(picture.text, modifier)
        // The letters stay while the photo loads, or if it cannot be loaded.
        is ArtistPicture.Photo ->
            Box(modifier) {
                LettersTile(initialsOf(name), Modifier.fillMaxSize())
                if (host != null && model != null) RemotePhoto(host, model, Modifier.fillMaxSize())
            }
    }
}

@Composable
private fun LettersTile(
    text: String,
    modifier: Modifier,
) {
    Box(modifier.background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
        LargeInitials(text, MaterialTheme.colorScheme.onPrimary)
    }
}
