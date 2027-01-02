package dev.tomasflopes.musicplayer.ui.library.albums

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.ui.components.AlbumRow
import dev.tomasflopes.musicplayer.ui.components.EmptyState
import dev.tomasflopes.musicplayer.ui.components.PillChip
import dev.tomasflopes.musicplayer.ui.library.IndexedLazyList
import dev.tomasflopes.musicplayer.ui.theme.Spacing

@Composable
fun AlbumsTab(
    onOpenAlbum: (AlbumId) -> Unit,
    viewModel: AlbumsViewModel = hiltViewModel(),
) {
    var onlyMissing by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        FlowRow(
            Modifier.padding(horizontal = Spacing.s).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
        ) {
            PillChip(!onlyMissing, { onlyMissing = false }, "All")
            PillChip(onlyMissing, { onlyMissing = true }, "With missing songs")
        }
        if (onlyMissing) MissingAlbums(onOpenAlbum, viewModel) else AllAlbums(onOpenAlbum, viewModel)
    }
}

@Composable
private fun AllAlbums(
    onOpenAlbum: (AlbumId) -> Unit,
    viewModel: AlbumsViewModel,
) {
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val list = albums
    when {
        list == null -> Unit
        list.items.isEmpty() -> EmptyState("No albums yet. They appear here once the scan finds tagged MP3s.")
        else ->
            IndexedLazyList(list, key = { it.album.id.value }) { _, item ->
                AlbumRow(item.album, item.cover, onClick = { onOpenAlbum(item.album.id) })
            }
    }
}

@Composable
private fun MissingAlbums(
    onOpenAlbum: (AlbumId) -> Unit,
    viewModel: AlbumsViewModel,
) {
    val albums by viewModel.withMissing.collectAsStateWithLifecycle()
    val list = albums
    when {
        list == null -> Unit
        list.isEmpty() -> EmptyState("No album is known to miss songs.")
        else ->
            LazyColumn(Modifier.fillMaxSize()) {
                items(list, key = { it.item.album.id.value }) { (item, missing) ->
                    AlbumRow(
                        item.album,
                        item.cover,
                        onClick = { onOpenAlbum(item.album.id) },
                        detail = "$missing missing · ${item.album.albumArtist}",
                    )
                }
            }
    }
}
