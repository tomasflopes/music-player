package dev.tomasflopes.musicplayer.ui.story.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.components.FitText
import dev.tomasflopes.musicplayer.ui.stats.RankedSong
import dev.tomasflopes.musicplayer.ui.stats.WrappedData
import dev.tomasflopes.musicplayer.ui.stats.countText
import dev.tomasflopes.musicplayer.ui.story.StoryActions
import dev.tomasflopes.musicplayer.ui.story.StoryData
import dev.tomasflopes.musicplayer.ui.story.StoryPage
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import javax.inject.Inject

private val LargestCover = 230.dp
private const val COVER_SHARE = 0.27f
private val RowCovers = listOf(64.dp, 56.dp, 48.dp, 40.dp)
private val Edge = Color.White.copy(alpha = 0.14f)
private const val SHOWN = 5

class TopSongsPage
    @Inject
    constructor() : StoryPage {
        override val id = "top_songs"
        override val order = 40

        override fun hasContent(data: WrappedData) = data.stats.topSongs.isNotEmpty()

        @Composable
        override fun Content(
            data: StoryData,
            actions: StoryActions,
            safe: PaddingValues,
        ) {
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    // Both outside the scroll, so no row is ever drawn under a system bar.
                    .padding(top = safe.calculateTopPadding(), bottom = safe.calculateBottomPadding()),
            ) {
                // The first cover gives way first on a short page.
                val side = min(LargestCover, maxHeight * COVER_SHARE)
                Column(
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = Spacing.s),
                ) {
                    Text(
                        "The songs you played most",
                        style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
                    )
                    data.top.firstOrNull()?.let { First(it, side) }
                    data.top
                        .take(SHOWN)
                        .drop(1)
                        .forEachIndexed { index, ranked -> Line(ranked, RowCovers[index]) }
                }
            }
        }
    }

@Composable
private fun First(
    ranked: RankedSong,
    side: Dp,
) {
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Flush with the left edge, so only the right corners are round.
            AlbumArt(ranked.song, side, shape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { FitText("1", max = side, min = 80.dp) }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.s),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(Modifier.weight(1f).padding(end = Spacing.s)) {
                FitText(ranked.song.title, max = 28.dp, min = 20.dp, wrapAtMin = true)
                Text(
                    ranked.song.artistName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                countText(ranked.count, "play"),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun Line(
    ranked: RankedSong,
    cover: Dp,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.l, vertical = Spacing.xxxs)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // One width for all, so the titles share a left edge.
        Box(Modifier.width(RowCovers.first()), contentAlignment = Alignment.Center) {
            val shape = RoundedCornerShape(cover / 5)
            AlbumArt(ranked.song, cover, Modifier.border(1.dp, Edge, shape), shape = shape)
        }
        Column(Modifier.weight(1f).padding(horizontal = Spacing.s)) {
            Text(
                ranked.song.title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                ranked.song.artistName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            countText(ranked.count, "play"),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
