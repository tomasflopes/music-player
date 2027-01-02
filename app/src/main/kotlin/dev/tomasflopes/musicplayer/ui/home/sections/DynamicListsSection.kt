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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.ui.components.WholeWordsText
import dev.tomasflopes.musicplayer.ui.home.HomeSection
import dev.tomasflopes.musicplayer.ui.home.dynamiclist.DynamicListRoute
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import javax.inject.Inject

private val TileHeight = 148.dp
private val TileShape = RoundedCornerShape(20.dp)
private val TileTextStart = 10.dp
private val TileTextEnd = 2.dp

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
            val tiles = largeTiles(cards, looks)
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
    look: LargeTileLook,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = TileHeight),
        shape = TileShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Box {
            Box(Modifier.fillMaxWidth().height(TileArtRoom)) { look.Art(card) }
            Column(
                Modifier.fillMaxHeight().padding(
                    start = TileTextStart,
                    end = TileTextEnd,
                    bottom = Spacing.xs,
                ),
            ) {
                Spacer(Modifier.height(TileArtRoom))
                Spacer(Modifier.weight(1f))
                WholeWordsText(card.title, tileNameStyle(), maxLines = 2)
                Text(
                    look.caption(card),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun tileNameStyle() = MaterialTheme.typography.titleSmall.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
