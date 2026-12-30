package dev.tomasflopes.musicplayer.ui.home.sections

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverProvider
import dev.tomasflopes.musicplayer.core.taste.lists.RecentlyAddedProvider
import dev.tomasflopes.musicplayer.core.taste.lists.TopHundredProvider
import dev.tomasflopes.musicplayer.ui.art.rememberCoverTint
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import javax.inject.Inject

/**
 * How one list's tile on Home looks, registered by the list's id (`@IntoSet` in `ExtensionPointsModule`). A list
 * without one gets [PlainTileLook], so a new list still needs no change on Home.
 */
interface ListTileLook {
    val listId: String

    /** Place in the row; lower comes first, lists without a look follow in their own order. */
    val position: Int

    @Composable
    fun background(card: DynamicListCard): Color

    @Composable
    fun content(): Color

    fun caption(card: DynamicListCard): String

    /** Fills the whole tile, behind its two lines of text. */
    @Composable
    fun Art(card: DynamicListCard)
}

internal fun lookFor(
    listId: String,
    looks: Set<ListTileLook>,
): ListTileLook = looks.firstOrNull { it.listId == listId } ?: PlainTileLook(listId)

/** The tiles in the order they stand in: by their look, the rest as given. */
internal fun inTileOrder(
    cards: List<DynamicListCard>,
    looks: Set<ListTileLook>,
): List<DynamicListCard> = cards.sortedBy { lookFor(it.id, looks).position }

private fun DynamicListCard.songsCaption(): String = songCount?.let(::songCountLabel).orEmpty()

internal val TileArtPadding = 12.dp
private val FrontCover = 66.dp

internal class PlainTileLook(
    override val listId: String,
) : ListTileLook {
    override val position = Int.MAX_VALUE

    @Composable
    override fun background(card: DynamicListCard): Color = MaterialTheme.colorScheme.surfaceContainerHigh

    @Composable
    override fun content(): Color = MaterialTheme.colorScheme.onSurface

    override fun caption(card: DynamicListCard) = card.songsCaption()

    @Composable
    override fun Art(card: DynamicListCard) {
        card.covers.firstOrNull()?.let {
            AlbumArt(it, FrontCover, Modifier.offset(TileArtPadding, TileArtPadding), onTint = true)
        }
    }
}

private val HundredSize = 58.dp

class TopHundredTileLook
    @Inject
    constructor() : ListTileLook {
        override val listId = TopHundredProvider.ID
        override val position = 0

        @Composable
        override fun background(card: DynamicListCard): Color = MaterialTheme.colorScheme.primary

        @Composable
        override fun content(): Color = MaterialTheme.colorScheme.onPrimary

        override fun caption(card: DynamicListCard) = "Loved now"

        @Composable
        override fun Art(card: DynamicListCard) {
            // A picture, not text: sized from the tile, not the font scale, and silent.
            val size = with(LocalDensity.current) { HundredSize.toSp() }
            Text(
                text = "100",
                style = MaterialTheme.typography.displayLarge,
                fontSize = size,
                lineHeight = size,
                softWrap = false,
                modifier = Modifier.offset(TileArtPadding, TileArtPadding).clearAndSetSemantics {},
            )
        }
    }

private val RingInset = 30.dp
private val RingCentreTop = 24.dp
private val DotRadius = 12.dp
private val RingRadii = listOf(27.dp, 46.dp, 65.dp)
private val RingAlphas = listOf(1f, 0.65f, 0.4f)
private val RingWidth = 2.dp

class DiscoverTileLook
    @Inject
    constructor() : ListTileLook {
        override val listId = DiscoverProvider.ID
        override val position = 1

        @Composable
        override fun background(card: DynamicListCard): Color = MaterialTheme.colorScheme.primaryContainer

        @Composable
        override fun content(): Color = MaterialTheme.colorScheme.onPrimaryContainer

        override fun caption(card: DynamicListCard) = card.songCount?.let { "$it for today" }.orEmpty()

        @Composable
        override fun Art(card: DynamicListCard) {
            val colour = MaterialTheme.colorScheme.primary
            Canvas(Modifier.fillMaxSize()) {
                val centre = Offset(size.width - RingInset.toPx(), RingCentreTop.toPx())
                drawCircle(colour, DotRadius.toPx(), centre)
                RingRadii.zip(RingAlphas).forEach { (radius, alpha) ->
                    drawCircle(colour, radius.toPx(), centre, alpha, Stroke(RingWidth.toPx()))
                }
            }
        }
    }

private val BackCover = 52.dp
private val BackCoverStart = 47.dp

class RecentlyAddedTileLook
    @Inject
    constructor() : ListTileLook {
        override val listId = RecentlyAddedProvider.ID
        override val position = 2

        @Composable
        override fun background(card: DynamicListCard): Color = rememberCoverTint(card.covers.firstOrNull())

        @Composable
        override fun content(): Color = MaterialTheme.colorScheme.onSurface

        override fun caption(card: DynamicListCard) = card.songsCaption()

        @Composable
        override fun Art(card: DynamicListCard) {
            Box {
                card.covers.getOrNull(1)?.let {
                    AlbumArt(it, BackCover, Modifier.offset(BackCoverStart, TileArtPadding), onTint = true)
                }
                card.covers.firstOrNull()?.let {
                    AlbumArt(it, FrontCover, Modifier.offset(TileArtPadding, TileArtPadding), onTint = true)
                }
            }
        }
    }
