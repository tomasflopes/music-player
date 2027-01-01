package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.ui.art.LocalCoverArtLoader
import dev.tomasflopes.musicplayer.ui.art.coverKey
import dev.tomasflopes.musicplayer.ui.art.coverTile

private val InitialsSize = 72.dp

@Composable
fun CoverFill(
    song: Song?,
    modifier: Modifier = Modifier,
) {
    val loader = LocalCoverArtLoader.current
    val widthPx = LocalWindowInfo.current.containerSize.width
    val load by produceState(CoverLoad(done = false), song?.coverKey(widthPx), loader) {
        value = CoverLoad(done = false)
        value = CoverLoad(done = true, bitmap = song?.let { loader.load(it, widthPx) })
    }
    val tile = song?.coverTile()
    val coverless = song?.takeIf { !it.hasCover || (load.done && load.bitmap == null) }
    val photo = coverless?.let { rememberSongPhoto(it, mayLookUp = true) }
    var photoFailed by remember(photo) { mutableStateOf(false) }
    Box(
        modifier.background(tile?.color ?: MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        val shown = load.bitmap
        if (shown != null) {
            Image(shown, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else if (photo != null && !photoFailed) {
            SongPhoto(photo, onError = { photoFailed = true })
        } else if (song?.hasCover == false) {
            LargeInitials(tile?.initials.orEmpty())
        }
    }
}

@Composable
internal fun LargeInitials(
    text: String,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    val size = with(LocalDensity.current) { InitialsSize.toSp() }
    Text(
        text = text,
        style = MaterialTheme.typography.displayLarge,
        fontSize = size,
        lineHeight = size,
        color = color,
        maxLines = 1,
        modifier = Modifier.clearAndSetSemantics {},
    )
}
