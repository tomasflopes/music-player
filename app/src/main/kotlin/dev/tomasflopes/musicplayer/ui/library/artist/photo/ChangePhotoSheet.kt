package dev.tomasflopes.musicplayer.ui.library.artist.photo

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.core.artistimage.ArtistImageCandidate
import dev.tomasflopes.musicplayer.core.artistimage.CandidateResult
import dev.tomasflopes.musicplayer.core.model.Artist
import dev.tomasflopes.musicplayer.ui.art.LocalArtistImageHost
import dev.tomasflopes.musicplayer.ui.components.ActionHeight
import dev.tomasflopes.musicplayer.ui.components.AppSheet
import dev.tomasflopes.musicplayer.ui.components.ArtistAvatar
import dev.tomasflopes.musicplayer.ui.components.ItemHeader
import dev.tomasflopes.musicplayer.ui.components.RemotePhoto
import dev.tomasflopes.musicplayer.ui.theme.ArtSize
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private val CurrentPhoto = 72.dp

private enum class SheetPage { MENU, ONLINE }

/**
 * The "Change photo" sheet: choose from other Deezer artists with the name, pick an image from the gallery, use the
 * generated image, or go back to automatic. The gallery picker needs no permission; the image is copied once.
 */
@Composable
fun ChangePhotoSheet(
    artist: Artist,
    onDismiss: () -> Unit,
    viewModel: ArtistPhotoViewModel = hiltViewModel(),
) {
    var page by rememberSaveable { mutableStateOf(SheetPage.MENU) }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) viewModel.useGallery(artist.id, uri)
            onDismiss()
        }
    val pickImage = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    AppSheet({
        viewModel.clearOnline()
        onDismiss()
    }) {
        when (page) {
            SheetPage.MENU ->
                PhotoMenu(
                    artist,
                    onOnline = { page = SheetPage.ONLINE },
                    onGallery = pickImage,
                    onGenerated = {
                        viewModel.useGenerated(artist.id)
                        onDismiss()
                    },
                    onAutomatic = {
                        viewModel.useAutomatic(artist.id)
                        onDismiss()
                    },
                )
            SheetPage.ONLINE ->
                OnlinePhotoPicker(artist, viewModel, onBack = { page = SheetPage.MENU }) { url ->
                    viewModel.useOnline(artist.id, url)
                    viewModel.clearOnline()
                    onDismiss()
                }
        }
    }
}

@Composable
private fun PhotoMenu(
    artist: Artist,
    onOnline: () -> Unit,
    onGallery: () -> Unit,
    onGenerated: () -> Unit,
    onAutomatic: () -> Unit,
) {
    ItemHeader("Change photo", artist.name) { ArtistAvatar(artist.id, artist.name, CurrentPhoto) }
    Choice(Icons.Default.Public, "Choose an online photo", "Other artists with this name on Deezer", onOnline)
    Choice(Icons.Default.PhotoLibrary, "Pick from gallery", "Use one of your own images", onGallery)
    Choice(
        Icons.Default.AutoAwesome,
        "Use generated image",
        "The album covers or the artist's initials, no online photo",
        onGenerated,
    )
    Choice(Icons.Default.Restore, "Reset to automatic", "Let the app find a photo again", onAutomatic)
}

@Composable
private fun Choice(
    icon: ImageVector,
    title: String,
    explanation: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = ActionHeight)
            .padding(horizontal = Spacing.l, vertical = Spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(start = Spacing.s)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                explanation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OnlinePhotoPicker(
    artist: Artist,
    viewModel: ArtistPhotoViewModel,
    onBack: () -> Unit,
    onPick: (String) -> Unit,
) {
    val state by viewModel.online.collectAsStateWithLifecycle()
    LaunchedEffect(artist.id) { viewModel.loadOnline(artist.name) }
    Row(Modifier.padding(start = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Text(
            text = "Photos for \"${artist.name}\"",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f).padding(end = Spacing.l).semantics { heading() },
        )
    }
    when (val shown = state) {
        OnlinePhotos.Idle, OnlinePhotos.Loading ->
            CircularProgressIndicator(
                Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
            )
        is OnlinePhotos.Loaded -> LoadedPhotos(shown.result, onPick, onRetry = { viewModel.loadOnline(artist.name) })
    }
}

@Composable
private fun LoadedPhotos(
    result: CandidateResult,
    onPick: (String) -> Unit,
    onRetry: () -> Unit,
) {
    when (result) {
        CandidateResult.Disabled -> Note("Online photos are off right now. Change this in Settings.")
        CandidateResult.Unavailable -> {
            Note("Could not reach Deezer.")
            TextButton(onClick = onRetry, modifier = Modifier.padding(horizontal = Spacing.s)) { Text("Try again") }
        }
        is CandidateResult.Found ->
            if (result.candidates.isEmpty()) {
                Note("No photos found for this name.")
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Spacing.l),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                ) {
                    items(result.candidates, key = { it.pictureUrl }) { Candidate(it, onPick) }
                }
            }
    }
}

@Composable
private fun Candidate(
    candidate: ArtistImageCandidate,
    onPick: (String) -> Unit,
) {
    val host = LocalArtistImageHost.current
    Column(
        modifier = Modifier.clickable { onPick(candidate.pictureUrl) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (host != null) {
            RemotePhoto(host, candidate.pictureUrl, Modifier.size(ArtSize.card).clip(CircleShape))
        }
        Text(
            text = candidate.name,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(ArtSize.card),
        )
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.xxs),
    )
}
