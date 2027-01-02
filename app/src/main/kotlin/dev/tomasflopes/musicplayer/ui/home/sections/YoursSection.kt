package dev.tomasflopes.musicplayer.ui.home.sections

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.ui.components.SectionHeader
import dev.tomasflopes.musicplayer.ui.home.HomeSection
import dev.tomasflopes.musicplayer.ui.home.dynamiclist.DynamicListRoute
import dev.tomasflopes.musicplayer.ui.mixes.EditMixRoute
import dev.tomasflopes.musicplayer.ui.mixes.MixesViewModel
import dev.tomasflopes.musicplayer.ui.mixes.NewMixRoute
import dev.tomasflopes.musicplayer.ui.playlists.PlaylistNameDialog
import dev.tomasflopes.musicplayer.ui.playlists.PlaylistRoute
import dev.tomasflopes.musicplayer.ui.playlists.PlaylistsViewModel
import dev.tomasflopes.musicplayer.ui.playlists.openNewPlaylist
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import kotlinx.coroutines.launch
import javax.inject.Inject

class YoursSection
    @Inject
    constructor(
        private val looks: Set<@JvmSuppressWildcards ListTileLook>,
    ) : HomeSection {
        override val id = "yours"
        override val order = 30

        @Composable
        override fun Content(onNavigate: (String) -> Unit) {
            val mixesModel: MixesViewModel = hiltViewModel()
            val playlistsModel: PlaylistsViewModel = hiltViewModel()
            val lists: DynamicListsViewModel = hiltViewModel()
            val mixes by mixesModel.items.collectAsStateWithLifecycle()
            val playlists by playlistsModel.items.collectAsStateWithLifecycle()
            val cards by lists.cards.collectAsStateWithLifecycle()
            var expanded by rememberSaveable { mutableStateOf(false) }
            var naming by rememberSaveable { mutableStateOf(false) }
            val scope = rememberCoroutineScope()
            val own = mixes ?: return
            val rows = yoursRows(smallTiles(cards, looks), own, playlists)
            Column {
                YoursHeader(onNewMix = { onNavigate(NewMixRoute.create()) }, onNewPlaylist = { naming = true })
                rows.shown(expanded).forEach { row ->
                    when (row) {
                        is YoursRow.OfList ->
                            ListRow(row, onClick = { onNavigate(DynamicListRoute.create(row.card.id)) })
                        is YoursRow.OfMix ->
                            MixRow(
                                item = row.item,
                                onPlay = { mixesModel.start(row.item.mix.id) },
                                onEdit = { onNavigate(EditMixRoute.create(row.item.mix.id)) },
                            )
                        is YoursRow.OfPlaylist ->
                            PlaylistItemRow(
                                item = row.item,
                                onClick = { onNavigate(PlaylistRoute.create(row.item.playlist.id)) },
                            )
                    }
                }
                if (own.isEmpty() && playlists.isEmpty()) {
                    Text(
                        "Save a mix or a playlist and it shows up here",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xxs),
                    )
                }
                if (!expanded && rows.size > YOURS_SHOWN) {
                    TextButton(onClick = { expanded = true }, Modifier.padding(horizontal = Spacing.xxs)) {
                        Text("Show all")
                    }
                }
            }
            if (naming) {
                PlaylistNameDialog(
                    title = "New playlist",
                    confirmLabel = "Create",
                    onConfirm = { name ->
                        naming = false
                        scope.launch { playlistsModel.create(name)?.let(onNavigate::openNewPlaylist) }
                    },
                    onDismiss = { naming = false },
                )
            }
        }
    }

@Composable
private fun YoursHeader(
    onNewMix: () -> Unit,
    onNewPlaylist: () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }

    fun choose(action: () -> Unit) {
        open = false
        action()
    }
    Box(Modifier.padding(top = Spacing.l, bottom = Spacing.xxs)) {
        SectionHeader("Yours", onSeeAll = { open = true }, actionLabel = "New")
        Box(Modifier.align(Alignment.BottomEnd).padding(end = Spacing.xxs)) {
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                DropdownMenuItem(text = { Text("New mix") }, onClick = { choose(onNewMix) })
                DropdownMenuItem(text = { Text("New playlist") }, onClick = { choose(onNewPlaylist) })
            }
        }
    }
}
