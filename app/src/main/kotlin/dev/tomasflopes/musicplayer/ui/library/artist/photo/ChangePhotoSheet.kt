package dev.tomasflopes.musicplayer.ui.library.artist.photo

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.core.model.Artist
import dev.tomasflopes.musicplayer.ui.components.ArtistAvatar
import dev.tomasflopes.musicplayer.ui.components.ChangePictureSheet
import dev.tomasflopes.musicplayer.ui.components.PictureSheetActions
import dev.tomasflopes.musicplayer.ui.components.PictureSheetTexts

private val CurrentPhoto = 72.dp

@Composable
fun ChangePhotoSheet(
    artist: Artist,
    onDismiss: () -> Unit,
    viewModel: ArtistPhotoViewModel = hiltViewModel(),
) {
    val online by viewModel.online.collectAsStateWithLifecycle()
    ChangePictureSheet(
        texts =
            PictureSheetTexts(
                title = "Change photo",
                name = artist.name,
                onlineExplanation = "Other artists with this name on Deezer",
                onlineHeading = "Photos for \"${artist.name}\"",
                offNote = "Online photos are off right now. Change this in Settings.",
                emptyNote = "No photos found for this name.",
                noneTitle = "Use generated image",
                noneExplanation = "The album covers or the artist's initials, no online photo",
                automaticExplanation = "Let the app find a photo again",
            ),
        shape = CircleShape,
        online = (online as? OnlinePhotos.Loaded)?.result,
        actions =
            PictureSheetActions(
                onLoadOnline = { viewModel.loadOnline(artist.name) },
                onClearOnline = viewModel::clearOnline,
                onOnline = { viewModel.useOnline(artist.id, it) },
                onGallery = { viewModel.useGallery(artist.id, it) },
                onNone = { viewModel.useGenerated(artist.id) },
                onAutomatic = { viewModel.useAutomatic(artist.id) },
            ),
        onDismiss = onDismiss,
    ) { ArtistAvatar(artist.id, artist.name, CurrentPhoto) }
}
