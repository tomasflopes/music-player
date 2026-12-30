package dev.tomasflopes.musicplayer.ui.library

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.ui.components.ScreenTitle
import dev.tomasflopes.musicplayer.ui.library.albums.AlbumsTab
import dev.tomasflopes.musicplayer.ui.library.artists.ArtistsTab
import dev.tomasflopes.musicplayer.ui.library.playlists.PlaylistsTab
import dev.tomasflopes.musicplayer.ui.library.songs.SongsTab

/** Where Library rows lead: the artist and album pages (plan Task 26). */
private class LibraryActions(
    val onOpenArtist: (ArtistId) -> Unit,
    val onOpenAlbum: (AlbumId) -> Unit,
    val onNavigate: (String) -> Unit,
)

/** One sub-tab of Library. State inside the Library route, not a destination of its own (ADR 0016). */
private class LibraryPage(
    val title: String,
    val content: @Composable (LibraryActions) -> Unit,
)

/** In display order (design 8.2). */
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
    // Each sub-tab keeps its scroll position while another one is showing.
    val stateHolder = rememberSaveableStateHolder()

    Column(Modifier.fillMaxSize()) {
        ScreenTitle("Library")
        LibraryTabs(selected, onSelect = { selected = it })
        stateHolder.SaveableStateProvider(selected) { pages[selected].content(actions) }
    }
}

/**
 * The sub-tabs share the width while their labels fit. With large text on a narrow screen a label would break inside a
 * word, so each tab grows to its label on one line and the row scrolls.
 */
@Composable
private fun LibraryTabs(
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    BoxWithConstraints {
        PrimaryScrollableTabRow(selectedTabIndex = selected, edgePadding = 0.dp, minTabWidth = maxWidth / pages.size) {
            pages.forEachIndexed { index, page ->
                Tab(
                    selected = index == selected,
                    onClick = { onSelect(index) },
                    text = { Text(page.title, maxLines = 1, softWrap = false) },
                    selectedContentColor = MaterialTheme.colorScheme.primary,
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
