package dev.tomasflopes.musicplayer.playback

import android.graphics.Bitmap
import dev.tomasflopes.musicplayer.core.model.Song

interface CoverBitmapSource {
    suspend fun cover(
        song: Song,
        sizePx: Int,
    ): Bitmap?
}
