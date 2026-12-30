package dev.tomasflopes.musicplayer.ui.settings.sync

import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.ui.components.BackTitleRow
import dev.tomasflopes.musicplayer.ui.components.PillChip
import dev.tomasflopes.musicplayer.ui.components.SettingRow
import dev.tomasflopes.musicplayer.ui.components.SettingsCard
import dev.tomasflopes.musicplayer.ui.components.SettingsDivider
import dev.tomasflopes.musicplayer.ui.settings.review.ReviewViewModel
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private const val EXPLANATION = "Copies new and changed songs from the mini to this phone. It never deletes a song."
private const val ADDRESS_ERROR = "Enter an address like https://name.tailnet.ts.net:8443"
private const val TOKEN_ERROR = "That doesn't look like a token."

/** Library sync (ADR 0135): the switch, where the mini is, the token, the network rule and the runs. */
@Composable
fun LibrarySyncScreen(
    onBack: () -> Unit,
    onOpenReview: () -> Unit,
    viewModel: LibrarySyncViewModel = hiltViewModel(),
    review: ReviewViewModel = hiltViewModel(),
) {
    val reviewState by review.state.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var replacing by remember { mutableStateOf(false) }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            viewModel.folderPicked(uri?.toString())
        }
    LifecycleResumeEffect(viewModel) {
        viewModel.checkAccess()
        onPauseOrDispose {}
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        BackTitleRow(onBack, title = "Library sync")
        state?.let { ui ->
            SettingsCard(null) { EnableRow(ui, viewModel::setEnabled) }
            if (ui.enabled) {
                SettingsCard("Mini") { ServerSettings(ui, viewModel, replacing) { replacing = it } }
                QuestionCard(ui.question, viewModel::answer)
                WriteAndNotice(ui) { viewModel.allowWrite { picker.launch(folderDocument(it)) } }
                SettingsCard("Sync") {
                    RunSection(ui, viewModel::syncNow, viewModel::cancel) { action ->
                        when (action) {
                            MessageAction.OPEN_TAILSCALE -> viewModel.openTailscale()
                            MessageAction.REPLACE_TOKEN -> replacing = true
                        }
                    }
                    reviewState?.rowValue?.let {
                        SettingsDivider()
                        SettingRow("Only on this phone", it, onOpenReview)
                    }
                }
            }
        }
    }
}

/** The picker starts at a folder's document URI; a tree URI does not open there. */
private fun folderDocument(treeUri: String): Uri {
    val tree = Uri.parse(treeUri)
    return DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
}

@Composable
private fun QuestionCard(
    question: QuestionUi?,
    onAnswer: (QuestionUi) -> Unit,
) {
    if (question == null) return
    Card(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.s, vertical = Spacing.xs),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(question.title, style = MaterialTheme.typography.titleMedium)
            Text(question.text, style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { onAnswer(question) }) { Text(question.button) }
        }
    }
}

@Composable
private fun WriteAndNotice(
    ui: LibrarySyncUiState,
    onAllow: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.s)) {
        if (ui.needsWriteGrant) {
            Text("Allow the app to write to your music folder.", style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onAllow) { Text("Allow") }
        }
        ui.notice?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
private fun EnableRow(
    ui: LibrarySyncUiState,
    onEnabled: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(ui.enabled, enabled = !ui.running, role = Role.Switch, onValueChange = onEnabled)
            .padding(horizontal = Spacing.s, vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Library sync", style = MaterialTheme.typography.titleMedium)
            Note(EXPLANATION)
        }
        Switch(checked = ui.enabled, onCheckedChange = null, enabled = !ui.running)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ServerSettings(
    ui: LibrarySyncUiState,
    viewModel: LibrarySyncViewModel,
    replacing: Boolean,
    onReplacing: (Boolean) -> Unit,
) {
    var addressOpen by rememberSaveable { mutableStateOf(false) }
    SettingRow("Server address", ui.address ?: "Not set", { addressOpen = true }, enabled = !ui.running)
    if (addressOpen && !ui.running) {
        AddressDialog(ui.address.orEmpty(), viewModel::saveAddress) { addressOpen = false }
    }
    SettingsDivider()
    TokenSection(ui, replacing, onReplacing, viewModel::saveToken, viewModel::clearToken)
    SettingsDivider()
    FlowRow(
        Modifier.padding(horizontal = Spacing.s, vertical = Spacing.xxs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        PillChip(ui.wifiOnly, { viewModel.setWifiOnly(true) }, "Wi-Fi only", enabled = !ui.running)
        PillChip(!ui.wifiOnly, { viewModel.setWifiOnly(false) }, "Any network", enabled = !ui.running)
    }
}

@Composable
private fun AddressDialog(
    current: String,
    onSave: (String) -> Boolean,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(current) }
    var error by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Server address") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = {
                    text = it
                    error = false
                },
                placeholder = { Text("https://name.tailnet.ts.net:8443") },
                isError = error,
                supportingText = if (error) ({ Text(ADDRESS_ERROR) }) else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { if (onSave(text)) onDismiss() else error = true }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun TokenSection(
    ui: LibrarySyncUiState,
    replacing: Boolean,
    onReplacing: (Boolean) -> Unit,
    onSave: (String) -> Boolean,
    onClear: () -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.s, vertical = Spacing.xs)) {
        Text("Token", style = MaterialTheme.typography.titleMedium)
        if (ui.hasToken && !replacing) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Note("Token saved", Modifier.weight(1f))
                TextButton(onClick = { onReplacing(true) }, enabled = !ui.running) { Text("Replace") }
                TextButton(onClick = { asking = true }, enabled = !ui.running) { Text("Clear") }
            }
        } else {
            val cancel = if (ui.hasToken) ({ onReplacing(false) }) else null
            TokenField(!ui.running, cancel) { typed -> onSave(typed).also { if (it) onReplacing(false) } }
        }
    }
    if (asking && !ui.running) {
        AlertDialog(
            onDismissRequest = { asking = false },
            text = { Text("Clear the token? You need to paste it again to sync.") },
            confirmButton = {
                TextButton(onClick = {
                    onClear()
                    asking = false
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text("Cancel") } },
        )
    }
}

/** The typed token lives only in this `remember`: never in saved state (ADR 0135). */
@Composable
private fun TokenField(
    enabled: Boolean,
    onCancel: (() -> Unit)?,
    onSave: (String) -> Boolean,
) {
    var typed by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = typed,
            onValueChange = {
                typed = it
                error = false
            },
            modifier = Modifier.weight(1f),
            enabled = enabled,
            placeholder = { Text("Paste the token") },
            isError = error,
            supportingText = if (error) ({ Text(TOKEN_ERROR) }) else null,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
            singleLine = true,
        )
        TextButton(
            onClick = { if (onSave(typed)) typed = "" else error = true },
            enabled = enabled,
        ) { Text("Save") }
        onCancel?.let { cancel ->
            TextButton(onClick = {
                typed = ""
                cancel()
            }) { Text("Cancel") }
        }
    }
}

@Composable
private fun RunSection(
    ui: LibrarySyncUiState,
    onSync: () -> Unit,
    onCancel: () -> Unit,
    onAction: (MessageAction) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.s, vertical = Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Button(onClick = onSync, enabled = ui.canSync) { Text("Sync now") }
        ui.blocked?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        val progress = ui.progress
        if (progress != null) {
            val fraction = progress.fraction
            if (fraction == null) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
            }
            Note(progress.text)
            TextButton(onClick = onCancel) { Text("Cancel") }
        } else {
            ui.lastRun?.let { Note(it) }
        }
        ui.action?.let { action ->
            val label =
                when (action) {
                    MessageAction.OPEN_TAILSCALE -> "Open Tailscale"
                    MessageAction.REPLACE_TOKEN -> "Replace token"
                }
            TextButton(onClick = { onAction(action) }) { Text(label) }
        }
    }
}

@Composable
private fun Note(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
