package dev.tomasflopes.musicplayer.ui.components

import android.net.Uri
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import dev.tomasflopes.musicplayer.core.artistimage.ArtistImageCandidate
import dev.tomasflopes.musicplayer.core.artistimage.CandidateResult
import dev.tomasflopes.musicplayer.ui.art.LocalArtistImageHost
import dev.tomasflopes.musicplayer.ui.theme.ArtSize
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private enum class SheetPage { MENU, ONLINE }

data class PictureSheetTexts(
    val title: String,
    val name: String,
    val onlineExplanation: String,
    val onlineHeading: String,
    val offNote: String,
    val emptyNote: String,
    val noneTitle: String,
    val noneExplanation: String,
    val automaticExplanation: String,
)

class PictureSheetActions(
    val onLoadOnline: () -> Unit,
    val onClearOnline: () -> Unit,
    val onOnline: (String) -> Unit,
    val onGallery: (Uri) -> Unit,
    val onNone: () -> Unit,
    val onAutomatic: () -> Unit,
)

@Composable
fun ChangePictureSheet(
    texts: PictureSheetTexts,
    shape: Shape,
    online: CandidateResult?,
    actions: PictureSheetActions,
    onDismiss: () -> Unit,
    current: @Composable () -> Unit,
) {
    var page by rememberSaveable { mutableStateOf(SheetPage.MENU) }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) actions.onGallery(uri)
            onDismiss()
        }
    val pickImage = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    AppSheet({
        actions.onClearOnline()
        onDismiss()
    }) {
        when (page) {
            SheetPage.MENU -> {
                ItemHeader(texts.title, texts.name, current)
                Choice(
                    Icons.Default.Public,
                    "Choose an online ${texts.title.substringAfter(' ')}",
                    texts.onlineExplanation,
                ) {
                    page = SheetPage.ONLINE
                }
                Choice(Icons.Default.PhotoLibrary, "Pick from gallery", "Use one of your own images", pickImage)
                Choice(Icons.Default.AutoAwesome, texts.noneTitle, texts.noneExplanation) {
                    actions.onNone()
                    onDismiss()
                }
                Choice(Icons.Default.Restore, "Reset to automatic", texts.automaticExplanation) {
                    actions.onAutomatic()
                    onDismiss()
                }
            }
            SheetPage.ONLINE -> {
                LaunchedEffect(texts.name) { actions.onLoadOnline() }
                PickerHeading(texts.onlineHeading) { page = SheetPage.MENU }
                if (online == null) {
                    CircularProgressIndicator(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s))
                } else {
                    Loaded(texts, shape, online, actions.onLoadOnline) { url ->
                        actions.onOnline(url)
                        actions.onClearOnline()
                        onDismiss()
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerHeading(
    text: String,
    onBack: () -> Unit,
) {
    Row(Modifier.padding(start = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f).padding(end = Spacing.l).semantics { heading() },
        )
    }
}

@Composable
private fun Loaded(
    texts: PictureSheetTexts,
    shape: Shape,
    result: CandidateResult,
    onRetry: () -> Unit,
    onPick: (String) -> Unit,
) {
    when (result) {
        CandidateResult.Disabled -> Note(texts.offNote)
        CandidateResult.Unavailable -> {
            Note("Could not reach Deezer.")
            TextButton(onClick = onRetry, modifier = Modifier.padding(horizontal = Spacing.s)) { Text("Try again") }
        }
        is CandidateResult.Found ->
            if (result.candidates.isEmpty()) {
                Note(texts.emptyNote)
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Spacing.l),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                ) {
                    items(result.candidates, key = { it.pictureUrl }) { Candidate(it, shape, onPick) }
                }
            }
    }
}

@Composable
private fun Candidate(
    candidate: ArtistImageCandidate,
    shape: Shape,
    onPick: (String) -> Unit,
) {
    val host = LocalArtistImageHost.current
    Column(
        modifier = Modifier.clickable { onPick(candidate.pictureUrl) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (host != null) {
            RemotePhoto(host, candidate.pictureUrl, Modifier.size(ArtSize.card).clip(shape))
        }
        candidate.name.split('\n').forEach {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(ArtSize.card),
            )
        }
    }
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
private fun Note(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.xxs),
    )
}
