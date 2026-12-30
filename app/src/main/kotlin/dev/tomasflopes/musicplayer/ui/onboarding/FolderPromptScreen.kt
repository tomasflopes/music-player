package dev.tomasflopes.musicplayer.ui.onboarding

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.tomasflopes.musicplayer.ui.components.record
import dev.tomasflopes.musicplayer.ui.theme.Palette
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private val ButtonHeight = 56.dp

/** The record's radius and how much of it stays on screen to the right of its centre, as shares. */
private const val RADIUS_OF_WIDTH = 0.55f
private const val SHOWN_RIGHT = 0.6f

/** The line above the button when audio access was [refused], else none. */
internal fun accessLine(refused: Boolean): String? =
    "Music Player can't see your songs without access to audio.".takeIf { refused }

/** The first run: until the owner picks a music folder there is nothing to show. */
@Composable
fun FolderPromptScreen(
    audioRefused: Boolean,
    onPickFolder: () -> Unit,
) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = Spacing.l, vertical = Spacing.s)) {
        Column(Modifier.weight(1f)) {
            // Weighted, so the record gives up its height before the text has to scroll.
            Record(Modifier.weight(1f).fillMaxWidth())
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(vertical = Spacing.s),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(
                    "Your music, on your phone",
                    style = MaterialTheme.typography.displayMedium,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    "Choose the folder that holds your MP3s. Folders inside it count too. Nothing leaves your phone.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        accessLine(audioRefused)?.let { NoAccess(it) }
        Button(onPickFolder, Modifier.fillMaxWidth().heightIn(min = ButtonHeight)) {
            Text("Choose folder", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun NoAccess(line: String) {
    val context = LocalContext.current
    Column(Modifier.padding(bottom = Spacing.xs)) {
        Text(line, style = MaterialTheme.typography.bodyMedium)
        TextButton(
            contentPadding = PaddingValues(0.dp),
            onClick = {
                val app = Uri.fromParts("package", context.packageName, null)
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app))
            },
        ) { Text("Open settings") }
    }
}

@Composable
private fun Record(modifier: Modifier) {
    val disc = MaterialTheme.colorScheme.surfaceContainerHigh
    val label = MaterialTheme.colorScheme.primaryContainer
    Canvas(modifier) {
        val radius = minOf(size.width * RADIUS_OF_WIDTH, size.height / 2)
        record(Offset(size.width - radius * SHOWN_RIGHT, size.height / 2), radius, disc, Palette.bone, label, false)
    }
}
