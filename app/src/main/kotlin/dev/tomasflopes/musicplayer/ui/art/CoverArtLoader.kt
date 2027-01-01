package dev.tomasflopes.musicplayer.ui.art

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import dev.tomasflopes.musicplayer.core.model.Song

interface CoverArtLoader {
    suspend fun load(
        song: Song,
        sizePx: Int,
    ): ImageBitmap?
}

object NoCoverArt : CoverArtLoader {
    override suspend fun load(
        song: Song,
        sizePx: Int,
    ): ImageBitmap? = null
}

val LocalCoverArtLoader = staticCompositionLocalOf<CoverArtLoader> { NoCoverArt }

internal enum class CoverOwner { ALBUM, SONG }

internal data class CoverKey(
    val owner: CoverOwner,
    val id: Long,
    val sizePx: Int,
    val picture: String? = null,
)

internal fun Song.coverKey(sizePx: Int): CoverKey =
    albumId?.let { CoverKey(CoverOwner.ALBUM, it.value, sizePx, keptCover) }
        ?: CoverKey(CoverOwner.SONG, id.value, sizePx)
