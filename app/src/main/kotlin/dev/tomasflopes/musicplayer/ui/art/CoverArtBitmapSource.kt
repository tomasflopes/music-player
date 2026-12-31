package dev.tomasflopes.musicplayer.ui.art

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.playback.CoverBitmapSource

class CoverArtBitmapSource(
    private val loader: CoverArtLoader,
) : CoverBitmapSource {
    override suspend fun cover(
        song: Song,
        sizePx: Int,
    ): Bitmap? = loader.load(song, sizePx)?.asAndroidBitmap()
}
