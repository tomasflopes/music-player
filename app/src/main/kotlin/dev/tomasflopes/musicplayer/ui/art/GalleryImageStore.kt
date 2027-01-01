package dev.tomasflopes.musicplayer.ui.art

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import dev.tomasflopes.musicplayer.core.artistimage.LocalImageFiles
import dev.tomasflopes.musicplayer.core.model.ArtistId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.time.Clock
import kotlin.math.roundToInt

class GalleryImageStore(
    private val context: Context,
    private val clock: Clock,
) : LocalImageFiles {
    private val directory = File(context.filesDir, DIRECTORY)

    fun file(fileName: String): File = File(directory, fileName)

    @Suppress("SwallowedException") // an unreadable image answers null
    suspend fun copy(
        artistId: ArtistId,
        source: Uri,
    ): String? =
        withContext(Dispatchers.IO) {
            val name = "${artistId.value}-${clock.millis()}.img"
            try {
                directory.mkdirs()
                val input = context.contentResolver.openInputStream(source)
                input?.use { stream -> file(name).outputStream().use { stream.copyTo(it) } }
                if (input == null) null else name
            } catch (e: IOException) {
                file(name).delete()
                null
            }
        }

    @Suppress("SwallowedException") // an unreadable image answers null
    suspend fun readCover(source: Uri): ByteArray? =
        withContext(Dispatchers.IO) {
            try {
                val picture =
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, source)) {
                        decoder,
                        info,
                        _,
                        ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        val scale = COVER_PX.toFloat() / maxOf(info.size.width, info.size.height)
                        if (scale < 1) {
                            decoder.setTargetSize(
                                (info.size.width * scale).roundToInt(),
                                (info.size.height * scale).roundToInt(),
                            )
                        }
                    }
                ByteArrayOutputStream()
                    .also { picture.compress(Bitmap.CompressFormat.JPEG, COVER_QUALITY, it) }
                    .toByteArray()
            } catch (e: IOException) {
                null
            }
        }

    override suspend fun delete(fileName: String) {
        if (File(fileName).name == fileName) withContext(Dispatchers.IO) { file(fileName).delete() }
    }

    private companion object {
        const val DIRECTORY = "artist_images"
        const val COVER_PX = 1000
        const val COVER_QUALITY = 90
    }
}
