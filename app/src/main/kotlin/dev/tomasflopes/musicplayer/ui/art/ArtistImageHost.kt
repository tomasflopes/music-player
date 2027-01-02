package dev.tomasflopes.musicplayer.ui.art

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import coil3.ImageLoader
import dev.tomasflopes.musicplayer.core.artistimage.ArtistImageResolver
import java.io.File

class ArtistImageHost(
    val resolver: ArtistImageResolver,
    val imageLoader: ImageLoader,
    private val gallery: GalleryImageStore,
) {
    fun file(fileName: String): File = gallery.file(fileName)
}

val LocalArtistImageHost = staticCompositionLocalOf<ArtistImageHost?> { null }

val LocalArtistAnswers = compositionLocalOf { 0 }
