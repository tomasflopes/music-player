package dev.tomasflopes.musicplayer.ui.settings.sync

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.FilterChip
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tomasflopes.musicplayer.ui.components.BackTitleRow
import dev.tomasflopes.musicplayer.ui.components.SettingRow
import dev.tomasflopes.musicplayer.ui.theme.Spacing

private const val EXPLANATION = "Copies new and changed songs from the mini to this phone. It never deletes a song."
private const val ADDRESS_ERROR = "Enter an address like https://name.tailnet.ts.net:8443"
private const val TOKEN_ERROR = "That doesn't look like a token."

/** Library sync (ADR 0135): the switch, where the mini is, the token, the network rule and the runs. */
@Composable
fun LibrarySyncScreen(
    onBack: () -> Unit,
    viewModel: LibrarySyncViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        BackTitleRow(onBack, title = "Library sync")
        state?.let { ui ->
            EnableRow(ui, viewModel::setEnabled)
            if (ui.enabled) {
                ServerSettings(ui, viewModel)
                RunSection(ui, viewModel::syncNow, viewModel::cancel)
            }
        }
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

@Composable
private fun ServerSettings(
    ui: LibrarySyncUiState,
    viewModel: LibrarySyncViewModel,
) {
    var addressOpen by rememberSaveable { mutableStateOf(false) }
    SettingRow("Server address", ui.address ?: "Not set", { addressOpen = true }, enabled = !ui.running)
    if (addressOpen && !ui.running) {
        AddressDialog(ui.address.orEmpty(), viewModel::saveAddress) { addressOpen = false }
    }
    TokenSection(ui, viewModel::saveToken, viewModel::clearToken)
    Row(
        Modifier.padding(horizontal = Spacing.s),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        FilterChip(
            selected = ui.wifiOnly,
            onClick = { viewModel.setWifiOnly(true) },
            label = { Text("Wi-Fi only") },
            enabled = !ui.running,
        )
        FilterChip(
            selected = !ui.wifiOnly,
            onClick = { viewModel.setWifiOnly(false) },
            label = { Text("Any network") },
            enabled = !ui.running,
        )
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
    onSave: (String) -> Boolean,
    onClear: () -> Unit,
) {
    var replacing by remember { mutableStateOf(false) }
    var asking by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.s, vertical = Spacing.xs)) {
        Text("Token", style = MaterialTheme.typography.titleMedium)
        if (ui.hasToken && !replacing) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Note("Token saved", Modifier.weight(1f))
                TextButton(onClick = { replacing = true }, enabled = !ui.running) { Text("Replace") }
                TextButton(onClick = { asking = true }, enabled = !ui.running) { Text("Clear") }
            }
        } else {
            TokenField(!ui.running) { typed -> onSave(typed).also { if (it) replacing = false } }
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
    }
}

@Composable
private fun RunSection(
    ui: LibrarySyncUiState,
    onSync: () -> Unit,
    onCancel: () -> Unit,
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
