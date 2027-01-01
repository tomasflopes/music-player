package dev.tomasflopes.musicplayer.ui.art

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.util.LruCache
import android.util.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.net.toUri
import dev.tomasflopes.musicplayer.core.model.Song
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.roundToInt

class MediaStoreCoverArtLoader(
    private val resolver: ContentResolver,
    private val filesDir: File,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : CoverArtLoader {
    private val cache =
        object : LruCache<CoverKey, Bitmap>(CACHE_BYTES) {
            override fun sizeOf(
                key: CoverKey,
                value: Bitmap,
            ): Int = value.byteCount
        }

    override suspend fun load(
        song: Song,
        sizePx: Int,
    ): ImageBitmap? {
        if (!song.hasCover) return null
        val key = song.coverKey(sizePx)
        val cached = cache.get(key) ?: readAndCache(key, song, sizePx)
        return cached?.asImageBitmap()
    }

    private suspend fun readAndCache(
        key: CoverKey,
        song: Song,
        sizePx: Int,
    ): Bitmap? =
        withContext(io) {
            val kept = song.keptCover
            if (kept != null) {
                decode(File(filesDir, kept), sizePx)
            } else {
                readThumbnail(song.borrowedCoverUri ?: song.contentUri, sizePx)
            }
        }?.also { cache.put(key, it) }

    private fun readThumbnail(
        contentUri: String,
        sizePx: Int,
    ): Bitmap? =
        try {
            resolver.loadThumbnail(contentUri.toUri(), Size(sizePx, sizePx), null)
        } catch (ignored: IOException) {
            null
        }

    private fun decode(
        file: File,
        sizePx: Int,
    ): Bitmap? =
        try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val scale = sizePx.toFloat() / minOf(info.size.width, info.size.height)
                if (sizePx > 0 && scale < 1) {
                    decoder.setTargetSize(
                        (info.size.width * scale).roundToInt(),
                        (info.size.height * scale).roundToInt(),
                    )
                }
            }
        } catch (ignored: IOException) {
            null
        }

    private companion object {
        const val CACHE_BYTES = 16 * 1024 * 1024
    }
}
