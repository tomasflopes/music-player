package dev.tomasflopes.musicplayer.ui.story.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.ui.art.quietOnTint
import dev.tomasflopes.musicplayer.ui.art.rememberCoverTint
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.components.FitText
import dev.tomasflopes.musicplayer.ui.stats.RankedArtist
import dev.tomasflopes.musicplayer.ui.stats.WrappedData
import dev.tomasflopes.musicplayer.ui.stats.countText
import dev.tomasflopes.musicplayer.ui.story.StoryActions
import dev.tomasflopes.musicplayer.ui.story.StoryData
import dev.tomasflopes.musicplayer.ui.story.StoryPage
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import javax.inject.Inject

private val MinCover = 220.dp
private val Overlap = 32.dp
private val ScrimFade = 72.dp

/** Dark enough that the header's light text keeps its contrast over a white cover. */
private const val SCRIM = 0.62f
private const val FADE_FROM = 0.5f

class TopArtistPage
    @Inject
    constructor() : StoryPage {
        override val id = "top_artist"
        override val order = 30

        override fun hasContent(data: WrappedData) = data.topArtists.isNotEmpty()

        @Composable
        override fun Content(
            data: StoryData,
            actions: StoryActions,
            safe: PaddingValues,
        ) {
            val song = data.wrapped.artistCover
            val tint = rememberCoverTint(song)
            val scroll = rememberScrollState()
            val header = safe.calculateTopPadding()
            BoxWithConstraints(Modifier.fillMaxSize().background(tint)) {
                val width = maxWidth
                val viewport = constraints.maxHeight
                Layout(
                    contents =
                        listOf<@Composable () -> Unit>(
                            { Cover(song, width, tint) },
                            { Words(data.wrapped.topArtists, safe) },
                        ),
                    modifier = Modifier.verticalScroll(scroll),
                ) { (coverIn, wordsIn), constraints ->
                    val words = wordsIn.first().measure(constraints.copy(minHeight = 0))
                    val overlap = Overlap.roundToPx()
                    val tall =
                        (viewport - words.height + overlap).coerceIn(MinCover.roundToPx(), constraints.maxWidth)
                    val cover = coverIn.first().measure(Constraints.fixed(constraints.maxWidth, tall))
                    layout(constraints.maxWidth, tall - overlap + words.height) {
                        cover.place(0, 0)
                        words.place(0, tall - overlap)
                    }
                }
                // Stays put: a scrim over the cover, and the plain tint once words scroll up under it.
                val scrim =
                    if (scroll.value > 0) {
                        Brush.verticalGradient(listOf(tint, tint))
                    } else {
                        val dark = Color.Black.copy(alpha = SCRIM)
                        Brush.verticalGradient(
                            0f to dark,
                            header / (header + ScrimFade) to dark,
                            1f to Color.Transparent,
                        )
                    }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(if (scroll.value > 0) header else header + ScrimFade)
                        .background(scrim),
                )
            }
        }
    }

/** The cover at full width, cut from below when the page is short, fading into its tint. */
@Composable
private fun Cover(
    song: Song?,
    width: Dp,
    tint: Color,
) {
    Box(Modifier.fillMaxSize().clipToBounds()) {
        AlbumArt(song, width, Modifier.align(Alignment.TopCenter), shape = RectangleShape)
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(FADE_FROM to tint.copy(alpha = 0f), 1f to tint)),
        )
    }
}

@Composable
private fun Words(
    artists: List<RankedArtist>,
    safe: PaddingValues,
) {
    val first = artists.firstOrNull() ?: return
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.l)
            .padding(bottom = safe.calculateBottomPadding() + Spacing.l),
    ) {
        Text("You kept coming back to", style = MaterialTheme.typography.titleLarge)
        FitText(first.name, max = 72.dp, min = 34.dp, wrapAtMin = true)
        Text(countText(first.count, "play"), style = MaterialTheme.typography.headlineSmall)
        Column(Modifier.padding(top = Spacing.xl)) {
            artists.drop(1).forEachIndexed { index, artist ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${index + 2}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = quietOnTint(),
                        modifier = Modifier.widthIn(min = 32.dp),
                    )
                    Text(
                        artist.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = Spacing.xs),
                    )
                    Text(
                        countText(artist.count, "play"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = quietOnTint(),
                    )
                }
            }
        }
    }
}
