package dev.tomasflopes.musicplayer.core.artistimage

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song

data class ArtistRef(
    val id: ArtistId,
    val name: String,
)

sealed interface ArtistImage {
    data class Remote(
        val url: String,
    ) : ArtistImage

    data class LocalFile(
        val fileName: String,
    ) : ArtistImage

    data class Collage(
        val covers: List<Song>,
    ) : ArtistImage {
        init {
            require(covers.size == 1 || covers.size == COLLAGE_TILES) { "A collage has 1 or $COLLAGE_TILES covers" }
        }
    }

    data class Initials(
        val text: String,
    ) : ArtistImage
}

const val COLLAGE_TILES = 4

sealed interface SourceResult {
    data class Found(
        val image: ArtistImage,
    ) : SourceResult

    data object Miss : SourceResult

    data object SkipOnline : SourceResult
}

interface ArtistImageSource {
    val priority: Int

    val online: Boolean get() = false

    suspend fun find(artist: ArtistRef): SourceResult
}

object ArtistImagePriority {
    const val USER_CHOICE = 0
    const val DEEZER = 100
    const val ALBUM_COLLAGE = 200
    const val INITIALS = 300
}

fun initialsOf(name: String): String {
    val letters =
        name
            .split(' ')
            .mapNotNull { word -> word.firstOrNull(Char::isLetterOrDigit) }
            .take(2)
    return if (letters.isEmpty()) "?" else letters.joinToString("").uppercase()
}
