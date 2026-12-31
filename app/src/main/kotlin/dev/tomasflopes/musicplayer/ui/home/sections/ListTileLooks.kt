package dev.tomasflopes.musicplayer.ui.home.sections

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverProvider
import dev.tomasflopes.musicplayer.core.taste.lists.RecentlyAddedProvider
import dev.tomasflopes.musicplayer.core.taste.lists.RewindProvider
import dev.tomasflopes.musicplayer.core.taste.lists.TopHundredProvider
import dev.tomasflopes.musicplayer.ui.art.rememberCoverTint
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.components.songCountLabel
import dev.tomasflopes.musicplayer.ui.mixes.QuickTileHeight
import dev.tomasflopes.musicplayer.ui.theme.Palette
import javax.inject.Inject
import kotlin.math.min

sealed interface ListTileLook {
    val listId: String
}

interface LargeTileLook : ListTileLook {
    val position: Int

    @Composable
    fun background(card: DynamicListCard): Color

    @Composable
    fun content(): Color

    fun caption(card: DynamicListCard): String

    @Composable
    fun Art(card: DynamicListCard)
}

interface SmallTileLook : ListTileLook {
    @Composable
    fun Leading()
}

internal fun lookFor(
    listId: String,
    looks: Set<ListTileLook>,
): LargeTileLook = looks.filterIsInstance<LargeTileLook>().firstOrNull { it.listId == listId } ?: PlainTileLook(listId)

private fun smallLookFor(
    listId: String,
    looks: Set<ListTileLook>,
): SmallTileLook? = looks.filterIsInstance<SmallTileLook>().firstOrNull { it.listId == listId }

internal fun largeTiles(
    cards: List<DynamicListCard>,
    looks: Set<ListTileLook>,
): List<DynamicListCard> =
    cards.filter { smallLookFor(it.id, looks) == null }.sortedBy { lookFor(it.id, looks).position }

internal fun smallTiles(
    cards: List<DynamicListCard>,
    looks: Set<ListTileLook>,
): List<QuickTile.OfList> =
    cards.mapNotNull { card -> smallLookFor(card.id, looks)?.let { QuickTile.OfList(card, it) } }

private fun DynamicListCard.songsCaption(): String = songCount?.let(::songCountLabel).orEmpty()

internal val TileArtPadding = 12.dp
private val FrontCover = 66.dp

internal class PlainTileLook(
    override val listId: String,
) : LargeTileLook {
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

private val HundredHeight = 72.dp

class TopHundredTileLook
    @Inject
    constructor() : LargeTileLook {
        override val listId = TopHundredProvider.ID
        override val position = 0

        @Composable
        override fun background(card: DynamicListCard): Color = MaterialTheme.colorScheme.primary

        @Composable
        override fun content(): Color = MaterialTheme.colorScheme.onPrimary

        override fun caption(card: DynamicListCard) = "Loved now"

        @Composable
        override fun Art(card: DynamicListCard) {
            val measurer = rememberTextMeasurer()
            val style = MaterialTheme.typography.displayLarge.copy(color = LocalContentColor.current)
            Canvas(Modifier.fillMaxSize()) {
                val hundred = measurer.measure("100", style, softWrap = false)
                val margin = TileArtPadding.toPx()
                val factor =
                    min((size.width - 2 * margin) / hundred.size.width, HundredHeight.toPx() / hundred.size.height)
                val topLeft = Offset((size.width - hundred.size.width * factor) / 2, margin)
                scale(factor, pivot = topLeft) { drawText(hundred, topLeft = topLeft) }
            }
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
    constructor() : LargeTileLook {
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
    constructor() : LargeTileLook {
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

class RewindTileLook
    @Inject
    constructor() : SmallTileLook {
        override val listId = RewindProvider.ID

        @Composable
        override fun Leading() {
            Box(Modifier.size(QuickTileHeight).background(Palette.bone), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.FastRewind, contentDescription = null, tint = Palette.onBone)
            }
        }
    }
