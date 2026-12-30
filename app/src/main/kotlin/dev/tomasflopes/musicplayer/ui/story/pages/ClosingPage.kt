package dev.tomasflopes.musicplayer.ui.story.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.core.taste.stats.StatsPeriod
import dev.tomasflopes.musicplayer.ui.art.rememberCoverTint
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.components.ArtistAvatar
import dev.tomasflopes.musicplayer.ui.components.FitText
import dev.tomasflopes.musicplayer.ui.stats.WrappedData
import dev.tomasflopes.musicplayer.ui.stats.monthName
import dev.tomasflopes.musicplayer.ui.stats.numberText
import dev.tomasflopes.musicplayer.ui.stats.sinceText
import dev.tomasflopes.musicplayer.ui.story.Closing
import dev.tomasflopes.musicplayer.ui.story.PageLayout
import dev.tomasflopes.musicplayer.ui.story.StoryActions
import dev.tomasflopes.musicplayer.ui.story.StoryData
import dev.tomasflopes.musicplayer.ui.story.StoryPage
import dev.tomasflopes.musicplayer.ui.story.closingOf
import dev.tomasflopes.musicplayer.ui.story.pulledUp
import dev.tomasflopes.musicplayer.ui.theme.Palette
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import javax.inject.Inject

private val MinComeback = 220.dp
private val CoverSide = 60.dp
private val Portrait = 132.dp
private val ButtonHeight = 56.dp
private const val COVERS = 4

/** New songs and the comeback, or a goodbye; "Play your top songs" is always at the bottom. */
class ClosingPage
    @Inject
    constructor() : StoryPage {
        override val id = "closing"
        override val order = 60

        override fun hasContent(data: WrappedData) = true

        override fun onLight(data: WrappedData) = closingOf(data) != Closing.COMEBACK

        @Composable
        override fun Content(
            data: StoryData,
            actions: StoryActions,
            safe: PaddingValues,
        ) {
            val closing = closingOf(data.wrapped)
            val tint = rememberCoverTint(data.comebackCover)
            val tinted = closing == Closing.BOTH || closing == Closing.COMEBACK
            Column(Modifier.fillMaxSize().background(if (tinted) tint else Palette.bone)) {
                // The header's room, in the colour of what stands under it.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(safe.calculateTopPadding())
                        .background(if (closing == Closing.COMEBACK) tint else Palette.bone),
                )
                Box(Modifier.weight(1f)) { Body(closing, data.wrapped) }
                Button(
                    onClick = actions.playTop,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.l)
                            .padding(bottom = safe.calculateBottomPadding() + Spacing.s, top = Spacing.xs)
                            .heightIn(min = ButtonHeight),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Text(
                        "Play your top songs",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(start = Spacing.xxs),
                    )
                }
            }
        }
    }

@Composable
private fun Body(
    closing: Closing,
    data: WrappedData,
) {
    val none = PaddingValues()
    when (closing) {
        Closing.BOTH ->
            PageLayout(
                none,
                MinComeback,
                wordsBackground = Palette.bone,
                words = { NewSongs(data) },
                picture = { Comeback(data) },
            )
        Closing.NEW_SONGS -> Centred { NewSongs(data, Modifier.padding(Spacing.l)) }
        Closing.COMEBACK -> Centred { Comeback(data) }
        Closing.FAREWELL ->
            Centred {
                val period = data.stats.period
                val name =
                    when (period) {
                        is StatsPeriod.Month -> monthName(period.value.month)
                        is StatsPeriod.Year -> period.key
                    }
                Text(
                    "That was your",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Palette.onBone,
                    modifier = Modifier.padding(horizontal = Spacing.l),
                )
                FitText(name, 76.dp, 44.dp, Modifier.padding(horizontal = Spacing.l), color = Palette.onBone)
            }
    }
}

/** In the middle of the height, scrolling when there is not enough of it. */
@Composable
private fun Centred(content: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).fillMaxWidth().heightIn(min = maxHeight),
            verticalArrangement = Arrangement.Center,
            content = content,
        )
    }
}

@Composable
private fun NewSongs(
    data: WrappedData,
    modifier: Modifier = Modifier,
) {
    val period = data.stats.period
    val within =
        when (period) {
            is StatsPeriod.Month -> monthName(period.value.month)
            is StatsPeriod.Year -> period.key
        }
    Column(modifier) {
        val count = data.stats.newDiscoveries.count
        FitText(numberText(count.toLong()), max = 146.dp, min = 64.dp, color = Palette.onBone)
        FitText(
            if (count == 1) "new song" else "new songs",
            max = 44.dp,
            min = 30.dp,
            modifier = Modifier.pulledUp(),
            color = Palette.onBone,
        )
        Text(
            "Heard for the first time in $within.",
            style = MaterialTheme.typography.titleMedium,
            color = Palette.onBone,
        )
        Row(
            Modifier.padding(top = Spacing.m),
            horizontalArrangement = Arrangement.spacedBy((-10).dp),
        ) {
            val shape = MaterialTheme.shapes.medium
            data.discoveries.take(COVERS).forEach {
                AlbumArt(it, CoverSide, Modifier.border(2.dp, Palette.bone, shape), shape = shape)
            }
        }
    }
}

@Composable
private fun Comeback(data: WrappedData) {
    val comeback = data.comeback ?: return
    Box(Modifier.fillMaxWidth().padding(Spacing.l), contentAlignment = Alignment.Center) {
        Row(Modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = Spacing.s)) {
                Text("Comeback", style = MaterialTheme.typography.labelLarge)
                FitText(comeback.artist.name, max = 34.dp, min = 22.dp, wrapAtMin = true)
                Text(
                    "${comeback.previousPlays} to ${comeback.artist.count} plays\n${sinceText(data.stats.period)}",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = Spacing.s),
                )
            }
            ArtistAvatar(comeback.artist.artistId, comeback.artist.name, Portrait)
        }
    }
}
