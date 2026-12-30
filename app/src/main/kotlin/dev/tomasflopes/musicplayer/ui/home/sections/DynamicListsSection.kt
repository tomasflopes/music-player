package dev.tomasflopes.musicplayer.ui.home.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.core.taste.lists.RewindProvider
import dev.tomasflopes.musicplayer.ui.components.WholeWordsText
import dev.tomasflopes.musicplayer.ui.home.HomeSection
import dev.tomasflopes.musicplayer.ui.home.dynamiclist.DynamicListRoute
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import javax.inject.Inject

private val TileHeight = 150.dp
private val TileTextSidePadding = 6.dp

/** Room the art takes above the text, so large text grows the tile instead of covering the picture. */
private val ArtRoom = 84.dp

/**
 * One tile per dynamic list, side by side and of one width. Rewind is not among them: it stands with the owner's
 * mixes (ADR 0161).
 */
class DynamicListsSection
    @Inject
    constructor(
        private val looks: Set<@JvmSuppressWildcards ListTileLook>,
    ) : HomeSection {
        override val id = "dynamic_lists"
        override val order = 10

        @Composable
        override fun Content(onNavigate: (String) -> Unit) {
            val viewModel: DynamicListsViewModel = hiltViewModel()
            val cards by viewModel.cards.collectAsStateWithLifecycle()
            val tiles = inTileOrder(cards.filterNot { it.id == RewindProvider.ID }, looks)
            if (tiles.isEmpty()) return
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.s).height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
            ) {
                tiles.forEach { card ->
                    ListTile(
                        card = card,
                        look = lookFor(card.id, looks),
                        onClick = { onNavigate(DynamicListRoute.create(card.id)) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        }
    }

@Composable
private fun ListTile(
    card: DynamicListCard,
    look: ListTileLook,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = TileHeight),
        shape = MaterialTheme.shapes.large,
        color = look.background(card),
        contentColor = look.content(),
    ) {
        Box {
            look.Art(card)
            // Narrower at the sides than the art, so a long word fits a third of a 360 dp screen.
            Column(Modifier.fillMaxHeight().padding(horizontal = TileTextSidePadding, vertical = TileArtPadding)) {
                Spacer(Modifier.height(ArtRoom))
                Spacer(Modifier.weight(1f))
                WholeWordsText(card.title, MaterialTheme.typography.titleMedium, maxLines = 3)
                Text(look.caption(card), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

internal fun songCountLabel(count: Int): String = if (count == 1) "1 song" else "$count songs"
