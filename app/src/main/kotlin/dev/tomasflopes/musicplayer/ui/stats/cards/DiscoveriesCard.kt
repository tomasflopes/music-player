package dev.tomasflopes.musicplayer.ui.stats.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodStats
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import dev.tomasflopes.musicplayer.ui.components.ArtistAvatar
import dev.tomasflopes.musicplayer.ui.components.FitText
import dev.tomasflopes.musicplayer.ui.stats.ComebackData
import dev.tomasflopes.musicplayer.ui.stats.RankedArtist
import dev.tomasflopes.musicplayer.ui.stats.StatsActions
import dev.tomasflopes.musicplayer.ui.stats.WrappedCard
import dev.tomasflopes.musicplayer.ui.stats.WrappedData
import dev.tomasflopes.musicplayer.ui.stats.newSongsDescription
import dev.tomasflopes.musicplayer.ui.stats.numberText
import dev.tomasflopes.musicplayer.ui.stats.sinceText
import dev.tomasflopes.musicplayer.ui.theme.Palette
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import javax.inject.Inject

private val TileCorner = RoundedCornerShape(20.dp)
private val PictureSize = 52.dp
private val PictureOverlap = 14.dp
private val PictureBorder = 3.dp

internal fun showsNewSongs(stats: PeriodStats): Boolean = stats.newDiscoveries.count > 0 && !stats.logStartsHere

class DiscoveriesCard
    @Inject
    constructor() : WrappedCard {
        override val id = "new_and_comeback"
        override val order = 40

        override fun hasContent(data: WrappedData) = showsNewSongs(data.stats) || data.comeback != null

        @Composable
        override fun Content(
            data: WrappedData,
            actions: StatsActions,
            modifier: Modifier,
        ) {
            Row(
                modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                if (showsNewSongs(data.stats)) NewSongs(data, Modifier.weight(1f).fillMaxHeight())
                data.comeback?.let { Comeback(it, data.stats.period, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }

@Composable
private fun NewSongs(
    data: WrappedData,
    modifier: Modifier,
) {
    val count = data.stats.newDiscoveries.count
    val description = newSongsDescription(count, data.newArtists.map { it.name })
    Column(
        modifier
            .clip(TileCorner)
            .background(Palette.bone)
            .padding(start = Spacing.s, top = Spacing.s, bottom = Spacing.s)
            .clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.padding(end = Spacing.s)) {
            FitText(numberText(count.toLong()), 56.dp, 32.dp, color = Palette.onBone)
            Text(
                if (count == 1) "new song" else "new songs",
                style = MaterialTheme.typography.titleMedium,
                color = Palette.onBone,
            )
        }
        if (data.newArtists.isNotEmpty()) MostBy(data.newArtists)
    }
}

@Composable
private fun MostBy(artists: List<RankedArtist>) {
    Column(Modifier.padding(top = Spacing.s)) {
        OverlappingRow(PictureOverlap, Modifier.padding(end = Spacing.xxs, bottom = Spacing.xs)) {
            artists.forEach {
                Box(Modifier.size(PictureSize).background(Palette.bone, CircleShape).padding(PictureBorder)) {
                    ArtistAvatar(it.artistId, it.name, PictureSize - PictureBorder * 2)
                }
            }
        }
        Text("Most by", style = MaterialTheme.typography.bodySmall, color = Palette.onBone)
        Text(
            artists.first().name,
            style = MaterialTheme.typography.titleMedium,
            color = Palette.onBone,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(end = Spacing.s),
        )
    }
}

@Composable
private fun OverlappingRow(
    overlap: Dp,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier) { measurables, constraints ->
        val items = measurables.map { it.measure(Constraints()) }
        val step = (items.first().width - overlap.roundToPx()).coerceAtLeast(1)
        val fitting = 1 + (constraints.maxWidth - items.first().width).coerceAtLeast(0) / step
        val shown = items.take(fitting)
        layout(step * (shown.size - 1) + items.first().width, shown.maxOf { it.height }) {
            shown.forEachIndexed { index, item -> item.placeRelative(index * step, 0) }
        }
    }
}

@Composable
private fun Comeback(
    comeback: ComebackData,
    period: StatsPeriod,
    modifier: Modifier,
) {
    val colour = MaterialTheme.colorScheme.onPrimaryContainer
    Column(
        modifier
            .clip(TileCorner)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(Spacing.s)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
            modifier = Modifier.padding(bottom = Spacing.s),
        ) {
            Text("Comeback", style = MaterialTheme.typography.labelLarge, color = colour)
            ArtistAvatar(comeback.artist.artistId, comeback.artist.name, 56.dp)
        }
        Column {
            FitText(comeback.artist.name, 22.dp, 16.dp, color = colour, wrapAtMin = true)
            FitText("${comeback.previousPlays} to ${comeback.artist.count}", 36.dp, 24.dp, color = colour)
            Text("plays ${sinceText(period)}", style = MaterialTheme.typography.bodySmall, color = colour)
        }
    }
}
