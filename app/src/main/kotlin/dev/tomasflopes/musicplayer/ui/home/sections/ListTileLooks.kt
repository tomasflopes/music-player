package dev.tomasflopes.musicplayer.ui.home.sections

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.core.taste.lists.DiscoverProvider
import dev.tomasflopes.musicplayer.core.taste.lists.RecentlyAddedProvider
import dev.tomasflopes.musicplayer.core.taste.lists.RewindProvider
import dev.tomasflopes.musicplayer.core.taste.lists.TopHundredProvider
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.components.songCountLabel
import dev.tomasflopes.musicplayer.ui.theme.ArtSize
import dev.tomasflopes.musicplayer.ui.theme.Palette
import javax.inject.Inject
import kotlin.math.min

sealed interface ListTileLook {
    val listId: String
}

interface LargeTileLook : ListTileLook {
    val position: Int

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
): List<YoursRow.OfList> = cards.mapNotNull { card -> smallLookFor(card.id, looks)?.let { YoursRow.OfList(card, it) } }

private fun DynamicListCard.songsCaption(): String = songCount?.let(::songCountLabel).orEmpty()

internal val TileArtRoom = 84.dp
private val ArtStart = 12.dp
private val ArtTop = 12.dp
private val FrontCover = 58.dp
private val CoverShape = RoundedCornerShape(8.dp)

internal class PlainTileLook(
    override val listId: String,
) : LargeTileLook {
    override val position = Int.MAX_VALUE

    override fun caption(card: DynamicListCard) = card.songsCaption()

    @Composable
    override fun Art(card: DynamicListCard) {
        card.covers.firstOrNull()?.let {
            AlbumArt(it, FrontCover, Modifier.offset(ArtStart, ArtTop), shape = CoverShape)
        }
    }
}

private val HundredHeight = 44.dp
private val HundredTop = 18.dp
private val BarTop = 72.dp
private val BarSize = DpSize(32.dp, 4.dp)

class TopHundredTileLook
    @Inject
    constructor() : LargeTileLook {
        override val listId = TopHundredProvider.ID
        override val position = 0

        override fun caption(card: DynamicListCard) = "Loved now"

        @Composable
        override fun Art(card: DynamicListCard) {
            val measurer = rememberTextMeasurer()
            val style = MaterialTheme.typography.displayLarge.copy(color = Palette.bone)
            val bar = MaterialTheme.colorScheme.primary
            Canvas(Modifier.fillMaxSize()) {
                val hundred = measurer.measure("100", style, softWrap = false, density = Density(density))
                val start = ArtStart.toPx()
                val factor =
                    min(
                        (size.width - 2 * start) / hundred.size.width,
                        HundredHeight.toPx() / (hundred.firstBaseline * DIGIT_SHARE),
                    )
                val digitTop = hundred.firstBaseline * (1 - DIGIT_SHARE)
                val topLeft = Offset(start, HundredTop.toPx() - digitTop)
                scale(factor, pivot = Offset(start, HundredTop.toPx())) { drawText(hundred, topLeft = topLeft) }
                drawRoundRect(
                    bar,
                    Offset(start, BarTop.toPx()),
                    BarSize.toSize(),
                    CornerRadius(
                        BarSize.height.toPx() / 2,
                    ),
                )
            }
        }

        private companion object {
            const val DIGIT_SHARE = 0.73f
        }
    }

private val RingCentre = DpOffset(36.dp, 44.dp)
private val DotRadius = 9.dp
private val RingRadii = listOf(27.dp, 47.dp, 66.dp)
private val RingAlphas = listOf(1f, 0.5f, 0.3f)
private val RingWidth = 3.dp

class DiscoverTileLook
    @Inject
    constructor() : LargeTileLook {
        override val listId = DiscoverProvider.ID
        override val position = 1

        override fun caption(card: DynamicListCard) = card.songCount?.let { "$it for today" }.orEmpty()

        @Composable
        override fun Art(card: DynamicListCard) {
            val dot = MaterialTheme.colorScheme.primary
            Canvas(Modifier.fillMaxSize().clipToBounds()) {
                val centre = Offset(RingCentre.x.toPx(), RingCentre.y.toPx())
                drawCircle(dot, DotRadius.toPx(), centre)
                RingRadii.zip(RingAlphas).forEach { (radius, alpha) ->
                    drawCircle(Palette.bone, radius.toPx(), centre, alpha, Stroke(RingWidth.toPx()))
                }
            }
        }
    }

private val BackCover = 50.dp
private val NewDot = 15.dp
private val NewDotRing = 3.dp

class RecentlyAddedTileLook
    @Inject
    constructor() : LargeTileLook {
        override val listId = RecentlyAddedProvider.ID
        override val position = 2

        override fun caption(card: DynamicListCard) = card.songsCaption()

        @Composable
        override fun Art(card: DynamicListCard) {
            Box(Modifier.fillMaxSize()) {
                card.covers.getOrNull(1)?.let {
                    val end = Modifier.align(Alignment.TopEnd).offset(-ArtStart, ArtTop)
                    AlbumArt(it, BackCover, end, shape = CoverShape)
                }
                card.covers.firstOrNull()?.let {
                    AlbumArt(it, FrontCover, Modifier.offset(ArtStart, ArtTop), shape = CoverShape)
                    val corner = FrontCover - NewDot / 2 - NewDotRing
                    Box(
                        Modifier
                            .offset(ArtStart + corner, ArtTop + corner)
                            .size(NewDot + NewDotRing * 2)
                            .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                            .padding(NewDotRing)
                            .background(MaterialTheme.colorScheme.primary, CircleShape),
                    )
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
            Box(
                Modifier.size(ArtSize.row).clip(MaterialTheme.shapes.small).background(Palette.bone),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.FastRewind, contentDescription = null, tint = Palette.onBone)
            }
        }
    }
