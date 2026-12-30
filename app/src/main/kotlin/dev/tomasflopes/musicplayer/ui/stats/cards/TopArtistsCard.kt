package dev.tomasflopes.musicplayer.ui.stats.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.ui.art.rememberCoverTint
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.components.ArtistAvatar
import dev.tomasflopes.musicplayer.ui.components.FitText
import dev.tomasflopes.musicplayer.ui.stats.RankedArtist
import dev.tomasflopes.musicplayer.ui.stats.StatsActions
import dev.tomasflopes.musicplayer.ui.stats.WrappedCard
import dev.tomasflopes.musicplayer.ui.stats.WrappedData
import dev.tomasflopes.musicplayer.ui.stats.countText
import dev.tomasflopes.musicplayer.ui.theme.Palette
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import dev.tomasflopes.musicplayer.ui.theme.tabular
import javax.inject.Inject

private val CardHeight = 232.dp
private val CardCorner = RoundedCornerShape(20.dp)
private val RowPicture = 40.dp

class TopArtistsCard
    @Inject
    constructor() : WrappedCard {
        override val id = "top_artists"
        override val order = 20

        override fun hasContent(data: WrappedData) = data.topArtists.isNotEmpty()

        @Composable
        override fun Content(
            data: WrappedData,
            actions: StatsActions,
            modifier: Modifier,
        ) {
            val first = data.topArtists.first()
            Column(modifier.fillMaxWidth()) {
                SectionTitle("Top artists")
                FirstArtist(first, data, onClick = { actions.openArtist(first.artistId) })
                data.topArtists.drop(1).forEachIndexed { index, artist ->
                    ArtistLine(index + 2, artist, first.count) { actions.openArtist(artist.artistId) }
                }
            }
        }
    }

/** A large card: the number one, its cover fading into the cover's tint, the name and its plays. */
@Composable
private fun FirstArtist(
    artist: RankedArtist,
    data: WrappedData,
    onClick: () -> Unit,
) {
    val tint = rememberCoverTint(data.artistCover)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(CardCorner)
            .background(tint)
            .clickable(onClick = onClick),
    ) {
        AlbumArt(data.artistCover, CardHeight, Modifier.align(Alignment.CenterEnd), shape = RectangleShape)
        Box(
            Modifier.matchParentSize().drawBehind {
                val coverStart = (size.width - CardHeight.toPx()).coerceAtLeast(0f)
                drawRect(
                    Brush.horizontalGradient(
                        listOf(tint, tint.copy(alpha = 0f)),
                        startX = coverStart,
                        endX = coverStart + CardHeight.toPx() / 2,
                    ),
                )
                drawRect(Brush.verticalGradient(0.45f to tint.copy(alpha = 0f), 0.95f to tint.copy(alpha = 0.92f)))
            },
        )
        Column(
            Modifier.fillMaxWidth().heightIn(min = CardHeight).padding(Spacing.m),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            FitText("1", max = 84.dp, min = 84.dp, color = Palette.bone)
            Column {
                FitText(artist.name, max = 36.dp, min = 24.dp, wrapAtMin = true)
                Text(countText(artist.count, "play"), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun ArtistLine(
    rank: Int,
    artist: RankedArtist,
    most: Int,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(vertical = Spacing.xxxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            rank.toString(),
            style = MaterialTheme.typography.bodyMedium.tabular(),
            color = quiet(),
            modifier = Modifier.widthIn(min = 26.dp),
        )
        ArtistAvatar(artist.artistId, artist.name, RowPicture)
        Column(Modifier.weight(1f).padding(start = Spacing.xs)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    artist.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = Spacing.xxs),
                )
                Text(countText(artist.count, "play"), style = MaterialTheme.typography.bodySmall, color = quiet())
            }
            Box(
                Modifier
                    .padding(top = Spacing.xxs)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(artist.count.toFloat() / most)
                        .fillMaxHeight()
                        .background(Palette.bone, CircleShape),
                )
            }
        }
    }
}
