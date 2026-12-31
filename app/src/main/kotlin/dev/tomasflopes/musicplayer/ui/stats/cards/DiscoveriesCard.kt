package dev.tomasflopes.musicplayer.ui.stats.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.core.taste.stats.PeriodStats
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import dev.tomasflopes.musicplayer.ui.components.ArtistAvatar
import dev.tomasflopes.musicplayer.ui.components.FitText
import dev.tomasflopes.musicplayer.ui.stats.ComebackData
import dev.tomasflopes.musicplayer.ui.stats.StatsActions
import dev.tomasflopes.musicplayer.ui.stats.WrappedCard
import dev.tomasflopes.musicplayer.ui.stats.WrappedData
import dev.tomasflopes.musicplayer.ui.stats.numberText
import dev.tomasflopes.musicplayer.ui.stats.sinceText
import dev.tomasflopes.musicplayer.ui.theme.Palette
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import javax.inject.Inject

private val TileCorner = RoundedCornerShape(20.dp)

/** "New songs" says nothing when the log itself began in the period. */
internal fun showsNewSongs(stats: PeriodStats): Boolean = stats.newDiscoveries.count > 0 && !stats.logStartsHere

/** New songs and the comeback artist, side by side; one alone takes the width. */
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
    Column(
        modifier
            .clip(TileCorner)
            .background(Palette.bone)
            .padding(Spacing.s)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            FitText(
                numberText(
                    data.stats.newDiscoveries.count
                        .toLong(),
                ),
                56.dp,
                32.dp,
                color = Palette.onBone,
            )
            Text("new songs", style = MaterialTheme.typography.titleMedium, color = Palette.onBone)
            Text("Heard for the first time", style = MaterialTheme.typography.bodySmall, color = Palette.onBone)
        }
        if (data.newArtists.isNotEmpty()) MostBy(data.newArtists)
    }
}

@Composable
private fun MostBy(artists: List<String>) {
    Column(Modifier.padding(top = Spacing.s)) {
        Text("Most by", style = MaterialTheme.typography.bodySmall, color = Palette.onBone)
        artists.forEach {
            Text(
                it,
                style = MaterialTheme.typography.titleMedium,
                color = Palette.onBone,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
        // The picture goes under the word: beside it, a narrow tile broke the word.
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
