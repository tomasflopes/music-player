package dev.tomasflopes.musicplayer.ui.lanes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.components.CardCaption
import dev.tomasflopes.musicplayer.ui.theme.ArtSize

/** One lane on Home: tap to play it. Laid out as a mix card, and read by TalkBack as one item. */
@Composable
fun LaneCard(
    item: LaneItem,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .width(ArtSize.card)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onPlay)
            .semantics { contentDescription = "Play ${item.name}, ${item.artists}" },
    ) {
        Column(Modifier.clearAndSetSemantics {}) {
            AlbumArt(item.cover, ArtSize.card)
            CardCaption(item.name, item.artists)
        }
    }
}
