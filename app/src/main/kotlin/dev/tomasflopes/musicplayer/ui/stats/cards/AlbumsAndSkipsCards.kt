package dev.tomasflopes.musicplayer.ui.stats.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.stats.RankedAlbum
import dev.tomasflopes.musicplayer.ui.stats.RankedSong
import dev.tomasflopes.musicplayer.ui.stats.StatsActions
import dev.tomasflopes.musicplayer.ui.stats.WrappedCard
import dev.tomasflopes.musicplayer.ui.stats.WrappedData
import dev.tomasflopes.musicplayer.ui.stats.countText
import dev.tomasflopes.musicplayer.ui.theme.ArtSize
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import javax.inject.Inject

private const val ALBUMS = 3
private val ScrollingAlbum = 140.dp
private const val SCROLL_FONT_SCALE = 1.3f

class TopAlbumsCard
    @Inject
    constructor() : WrappedCard {
        override val id = "top_albums"
        override val order = 60

        override fun hasContent(data: WrappedData) = data.topAlbums.isNotEmpty()

        @Composable
        override fun Content(
            data: WrappedData,
            actions: StatsActions,
            modifier: Modifier,
        ) {
            val large = LocalDensity.current.fontScale >= SCROLL_FONT_SCALE
            Column(modifier.fillMaxWidth()) {
                SectionTitle("Top albums")
                BoxWithConstraints {
                    val side = if (large) ScrollingAlbum else (maxWidth - Spacing.xs * (ALBUMS - 1)) / ALBUMS
                    Row(
                        if (large) Modifier.horizontalScroll(rememberScrollState()) else Modifier,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        data.topAlbums.take(ALBUMS).forEach { Album(it, side) { actions.openAlbum(it.album.id) } }
                    }
                }
            }
        }
    }

@Composable
private fun Album(
    ranked: RankedAlbum,
    side: Dp,
    onClick: () -> Unit,
) {
    Column(Modifier.width(side).clickable(onClick = onClick)) {
        AlbumArt(ranked.cover, side)
        Text(
            ranked.album.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Spacing.xxs),
        )
        Text(countText(ranked.count, "play"), style = MaterialTheme.typography.bodySmall, color = quiet())
    }
}

/** The most skipped song; a tap opens the others in place. */
class MostSkippedCard
    @Inject
    constructor() : WrappedCard {
        override val id = "most_skipped"
        override val order = 70

        override fun hasContent(data: WrappedData) = data.mostSkipped.isNotEmpty()

        @Composable
        override fun Content(
            data: WrappedData,
            actions: StatsActions,
            modifier: Modifier,
        ) {
            var open by rememberSaveable { mutableStateOf(false) }
            val more = data.mostSkipped.size > 1
            Column(
                modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .then(
                        if (more) {
                            Modifier.clickable(onClickLabel = if (open) "Show less" else "Show more") { open = !open }
                        } else {
                            Modifier
                        },
                    ).padding(Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Skipped(data.mostSkipped.first(), "Most skipped")
                if (open) data.mostSkipped.drop(1).forEach { Skipped(it, null) }
            }
        }
    }

@Composable
private fun Skipped(
    ranked: RankedSong,
    caption: String?,
) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        AlbumArt(ranked.song, ArtSize.row)
        Column(Modifier.weight(1f).padding(horizontal = Spacing.xs)) {
            caption?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = quiet()) }
            Text(
                ranked.song.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(countText(ranked.count, "skip"), style = MaterialTheme.typography.bodyMedium, color = quiet())
    }
}
