package dev.tomasflopes.musicplayer.ui.home.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.core.taste.lists.RewindProvider
import dev.tomasflopes.musicplayer.ui.components.SectionHeader
import dev.tomasflopes.musicplayer.ui.home.HomeSection
import dev.tomasflopes.musicplayer.ui.home.dynamiclist.DynamicListRoute
import dev.tomasflopes.musicplayer.ui.mixes.EditMixRoute
import dev.tomasflopes.musicplayer.ui.mixes.FirstMixTile
import dev.tomasflopes.musicplayer.ui.mixes.MixTile
import dev.tomasflopes.musicplayer.ui.mixes.MixesViewModel
import dev.tomasflopes.musicplayer.ui.mixes.NewMixRoute
import dev.tomasflopes.musicplayer.ui.mixes.RewindTile
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import javax.inject.Inject

private const val COLUMNS = 2

/** "Your mixes" (design 7.6, ADR 0161): Rewind and the owner's mixes as small tiles in two columns. */
class MixesSection
    @Inject
    constructor() : HomeSection {
        override val id = "mixes"
        override val order = 20

        @Composable
        override fun Content(onNavigate: (String) -> Unit) {
            val viewModel: MixesViewModel = hiltViewModel()
            val lists: DynamicListsViewModel = hiltViewModel()
            val mixes by viewModel.items.collectAsStateWithLifecycle()
            val cards by lists.cards.collectAsStateWithLifecycle()
            val items = mixes ?: return
            var expanded by rememberSaveable { mutableStateOf(false) }
            val tiles = quickTiles(cards.firstOrNull { it.id == RewindProvider.ID }, items)
            val newMix = { onNavigate(NewMixRoute.create()) }
            Column {
                SectionHeader(
                    title = "Your mixes",
                    modifier = Modifier.padding(top = Spacing.l, bottom = Spacing.xxs),
                    onSeeAll = newMix.takeIf { items.isNotEmpty() },
                    actionLabel = "New mix",
                )
                QuickTileGrid(tiles.shown(expanded), viewModel, onNavigate)
                if (items.isEmpty()) {
                    if (tiles.isNotEmpty()) Spacer(Modifier.height(Spacing.xxs))
                    FirstMixTile(newMix, Modifier.fillMaxWidth().padding(horizontal = Spacing.s))
                }
                if (!expanded && tiles.size > QUICK_TILES_SHOWN) {
                    TextButton(onClick = { expanded = true }, Modifier.padding(horizontal = Spacing.xxs)) {
                        Text("Show all")
                    }
                }
            }
        }
    }

@Composable
private fun QuickTileGrid(
    tiles: List<QuickTile>,
    viewModel: MixesViewModel,
    onNavigate: (String) -> Unit,
) {
    Column(Modifier.padding(horizontal = Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        tiles.chunked(COLUMNS).forEach { pair ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                pair.forEach { tile ->
                    val modifier = Modifier.weight(1f).fillMaxHeight()
                    when (tile) {
                        is QuickTile.Rewind ->
                            RewindTile(
                                name = tile.card.title,
                                onClick = { onNavigate(DynamicListRoute.create(tile.card.id)) },
                                modifier = modifier,
                            )
                        is QuickTile.OfMix ->
                            MixTile(
                                item = tile.item,
                                onPlay = { viewModel.start(tile.item.mix.id) },
                                onEdit = { onNavigate(EditMixRoute.create(tile.item.mix.id)) },
                                modifier = modifier,
                            )
                    }
                }
                if (pair.size < COLUMNS) Spacer(Modifier.weight(1f))
            }
        }
    }
}
