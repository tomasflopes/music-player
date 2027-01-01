package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.ui.art.CoverTile
import dev.tomasflopes.musicplayer.ui.art.LocalArtistImageHost
import dev.tomasflopes.musicplayer.ui.art.LocalCoverArtLoader
import dev.tomasflopes.musicplayer.ui.art.coverKey
import dev.tomasflopes.musicplayer.ui.art.coverTile

@Composable
fun AlbumArt(
    song: Song?,
    size: Dp,
    modifier: Modifier = Modifier,
    onTint: Boolean = false,
    shape: Shape? = null,
) {
    val loader = LocalCoverArtLoader.current
    val sizePx = with(LocalDensity.current) { size.roundToPx() }
    val load by produceState(CoverLoad(done = false), song?.coverKey(sizePx), loader) {
        value = CoverLoad(done = false)
        value = CoverLoad(done = true, bitmap = song?.let { loader.load(it, sizePx) })
    }
    val tile = remember(song?.albumTitle, song?.title) { song?.coverTile() }
    val coverless = song?.takeIf { !it.hasCover || (load.done && load.bitmap == null) }
    val photo = coverless?.let { rememberSongPhoto(it, mayLookUp = size > SmallCover) }
    var photoFailed by remember(photo) { mutableStateOf(false) }

    Box(
        modifier =
            modifier
                .size(size)
                .clip(shape ?: coverShape(size))
                .background(tileColor(tile, onTint)),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = load.bitmap
        when {
            bitmap != null ->
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            photo != null && !photoFailed -> SongPhoto(photo, onError = { photoFailed = true })
            !load.done -> Unit
            tile != null && tile.initials.isNotEmpty() -> Initials(tile.initials, size)
            else ->
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(size / 2),
                )
        }
    }
}

@Composable
internal fun SongPhoto(
    model: Any,
    onError: () -> Unit,
) {
    val host = LocalArtistImageHost.current ?: return
    RemotePhoto(host, model, Modifier.fillMaxSize(), onError)
}

private const val ON_TINT_LIFT = 0.14f

@Composable
private fun tileColor(
    tile: CoverTile?,
    onTint: Boolean,
): Color {
    val colour = tile?.color ?: MaterialTheme.colorScheme.surfaceContainerHigh
    return if (onTint) Color.White.copy(alpha = ON_TINT_LIFT).compositeOver(colour) else colour
}

internal class CoverLoad(
    val done: Boolean,
    val bitmap: ImageBitmap? = null,
)

private const val INITIALS_SHARE = 0.38f
private val SmallCover = 60.dp
private val MediumCover = 160.dp
private val LargeCoverShape = RoundedCornerShape(20.dp)

@Composable
internal fun coverShape(size: Dp): Shape =
    when {
        size <= SmallCover -> MaterialTheme.shapes.small
        size <= MediumCover -> MaterialTheme.shapes.medium
        else -> LargeCoverShape
    }

@Composable
private fun Initials(
    text: String,
    tileSize: Dp,
) {
    val fontSize = with(LocalDensity.current) { (tileSize * INITIALS_SHARE).toSp() }
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        fontSize = fontSize,
        lineHeight = fontSize,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.clearAndSetSemantics {},
    )
}
