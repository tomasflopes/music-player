package dev.tomasflopes.musicplayer.ui.home.sections

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.ui.components.PlaylistRow
import dev.tomasflopes.musicplayer.ui.components.SectionHeader
import dev.tomasflopes.musicplayer.ui.home.HomeSection
import dev.tomasflopes.musicplayer.ui.playlists.PlaylistNameDialog
import dev.tomasflopes.musicplayer.ui.playlists.PlaylistRoute
import dev.tomasflopes.musicplayer.ui.playlists.PlaylistsViewModel
import dev.tomasflopes.musicplayer.ui.playlists.openNewPlaylist
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import kotlinx.coroutines.launch
import javax.inject.Inject

private val PlaylistCover = 56.dp
private const val PLAYLISTS_SHOWN = 6

/** The owner's playlists as rows, most recently used first, with "New playlist" in the header (design 8.2). */
class PlaylistsSection
    @Inject
    constructor() : HomeSection {
        override val id = "playlists"
        override val order = 30

        @Composable
        override fun Content(onNavigate: (String) -> Unit) {
            val viewModel: PlaylistsViewModel = hiltViewModel()
            val items by viewModel.items.collectAsStateWithLifecycle()
            var naming by rememberSaveable { mutableStateOf(false) }
            var expanded by rememberSaveable { mutableStateOf(false) }
            val scope = rememberCoroutineScope()
            Column {
                SectionHeader(
                    title = "Playlists",
                    modifier = Modifier.padding(top = Spacing.l, bottom = Spacing.xxs),
                    onSeeAll = { naming = true },
                    actionLabel = "New playlist",
                )
                (if (expanded) items else items.take(PLAYLISTS_SHOWN)).forEach { item ->
                    PlaylistRow(
                        item = item,
                        onClick = { onNavigate(PlaylistRoute.create(item.playlist.id)) },
                        artSize = PlaylistCover,
                    )
                }
                if (!expanded && items.size > PLAYLISTS_SHOWN) {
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
                        scope.launch { viewModel.create(name)?.let(onNavigate::openNewPlaylist) }
                    },
                    onDismiss = { naming = false },
                )
            }
        }
    }
