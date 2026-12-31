package dev.tomasflopes.musicplayer.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.ui.components.ScreenTitle
import dev.tomasflopes.musicplayer.ui.library.albums.AlbumsTab
import dev.tomasflopes.musicplayer.ui.library.artists.ArtistsTab
import dev.tomasflopes.musicplayer.ui.library.playlists.PlaylistsTab
import dev.tomasflopes.musicplayer.ui.library.songs.SongsTab
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private class LibraryActions(
    val onOpenArtist: (ArtistId) -> Unit,
    val onOpenAlbum: (AlbumId) -> Unit,
    val onNavigate: (String) -> Unit,
)

private class LibraryPage(
    val title: String,
    val content: @Composable (LibraryActions) -> Unit,
)

private val pages =
    listOf(
        LibraryPage("Artists") { ArtistsTab(it.onOpenArtist) },
        LibraryPage("Albums") { AlbumsTab(it.onOpenAlbum) },
        LibraryPage("Songs") { SongsTab() },
        LibraryPage("Playlists") { PlaylistsTab(it.onNavigate) },
    )

@Composable
fun LibraryScreen(
    onOpenArtist: (ArtistId) -> Unit,
    onOpenAlbum: (AlbumId) -> Unit,
    onNavigate: (String) -> Unit,
) {
    val actions =
        remember(onOpenArtist, onOpenAlbum, onNavigate) { LibraryActions(onOpenArtist, onOpenAlbum, onNavigate) }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val stateHolder = rememberSaveableStateHolder()

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Library")
        LibraryTabs(selected, onSelect = { selected = it })
        stateHolder.SaveableStateProvider(selected) { pages[selected].content(actions) }
    }
}

@Composable
private fun LibraryTabs(
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    BoxWithConstraints(Modifier.padding(bottom = Spacing.xxs)) {
        val share = (maxWidth - Spacing.s * 2 - Spacing.xxs * (pages.size - 1)) / pages.size
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.s).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
        ) {
            pages.forEachIndexed { index, page ->
                TabPill(page.title, index == selected, share) { onSelect(index) }
            }
        }
    }
}

@Composable
private fun TabPill(
    title: String,
    selected: Boolean,
    minWidth: Dp,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .widthIn(min = minWidth)
            .heightIn(min = Spacing.xxl)
            .clip(CircleShape)
            .background(if (selected) colors.primaryContainer else colors.surfaceContainer)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = Spacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
    }
}
