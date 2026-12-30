package dev.tomasflopes.musicplayer.ui.art

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val SAMPLE_PIXELS = 32

/** The tint of an artist's photo, read through the loader that shows it, so it shares its cache. `null` until known. */
@Composable
fun rememberPhotoTint(
    host: ArtistImageHost?,
    model: Any?,
): Color? {
    val context = LocalContext.current
    val tint by produceState<Color?>(initialValue = null, host, model) {
        if (host == null || model == null) return@produceState
        val request =
            ImageRequest
                .Builder(context)
                .data(model)
                .size(SAMPLE_PIXELS)
                .allowHardware(false)
                .build()
        val image = (host.imageLoader.execute(request) as? SuccessResult)?.image ?: return@produceState
        value =
            withContext(Dispatchers.Default) {
                val bitmap = image.toBitmap()
                val pixels = IntArray(bitmap.width * bitmap.height)
                bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                tintFromPixels(pixels)
            }
    }
    return tint
}
