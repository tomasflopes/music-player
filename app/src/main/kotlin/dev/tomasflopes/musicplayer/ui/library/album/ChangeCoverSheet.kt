package dev.tomasflopes.musicplayer.ui.library.album

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.core.model.Album
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.ui.components.AlbumArt
import dev.tomasflopes.musicplayer.ui.components.ChangePictureSheet
import dev.tomasflopes.musicplayer.ui.components.PictureSheetActions
import dev.tomasflopes.musicplayer.ui.components.PictureSheetTexts
import dev.tomasflopes.musicplayer.ui.components.coverShape

private val CurrentCover = 72.dp

@Composable
fun ChangeCoverSheet(
    album: Album,
    picture: Song?,
    onDismiss: () -> Unit,
    viewModel: AlbumCoverViewModel = hiltViewModel(),
) {
    val online by viewModel.online.collectAsStateWithLifecycle()
    ChangePictureSheet(
        texts =
            PictureSheetTexts(
                title = "Change cover",
                name = album.title,
                onlineExplanation = "Other covers found on Deezer",
                onlineHeading = "Covers for \"${album.title}\"",
                offNote = "Online covers are off right now. Change this in Settings.",
                emptyNote = "No covers found for this album.",
                noneTitle = "No cover",
                noneExplanation = "Show the letters instead",
                automaticExplanation = "Let the app find a cover again",
            ),
        shape = coverShape(CurrentCover),
        online = online,
        actions =
            PictureSheetActions(
                onLoadOnline = { viewModel.loadOnline(album) },
                onClearOnline = viewModel::clearOnline,
                onOnline = { viewModel.useOnline(album.id, it) },
                onGallery = { viewModel.useGallery(album.id, it) },
                onNone = { viewModel.useNone(album.id) },
                onAutomatic = { viewModel.useAutomatic(album.id) },
            ),
        onDismiss = onDismiss,
    ) { AlbumArt(picture, CurrentCover) }
}
