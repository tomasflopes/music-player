package dev.tomasflopes.musicplayer.debug.synctest

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

/** Debug → Sync test: download, resume and delete against a fake or the real server, in Music/zz-sync-spike. */
@Composable
fun SyncTestScreen(
    viewModel: SyncTestViewModel,
    grant: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val worker by viewModel.worker.collectAsState()
    val idle = !state.running
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Sync test", style = MaterialTheme.typography.titleMedium)
            Text("Writes only to Music/zz-sync-spike/. Each button adds a run to files/sync-test/report.md.")
            Mono(state.access)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TargetKind.entries.forEach {
                    FilterChip(
                        selected = it == state.target,
                        onClick = { viewModel.choose(it) },
                        label = { Text(if (it == TargetKind.FAKE) "Fake server" else "Server") },
                    )
                }
            }
            if (state.target == TargetKind.SERVER) {
                OutlinedTextField(
                    value = state.serverUrl,
                    onValueChange = viewModel::serverUrl,
                    label = { Text("Address") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Token (files/sync-test/token): ${state.token}")
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.needsGrant) Action("Grant: Write access to Music", idle, grant)
                Action("Manifest", idle, viewModel::manifest)
                Action("Download 5", idle, viewModel::download)
                Action("Resume", idle, viewModel::resume)
                Action("Kill test: hold", idle, viewModel::hold)
                Action("Kill test: check", idle, viewModel::check)
                Action("Changed on server", idle, viewModel::changed)
                Action("Wrong token", idle, viewModel::wrongToken)
                Action("Unreachable", idle, viewModel::unreachable)
                Action("Delete downloaded", idle, viewModel::deleteDownloaded)
                Action("Local network", idle, viewModel::localNetwork)
                Action("Cancel", state.running, viewModel::cancel)
            }
            Text("Worker", style = MaterialTheme.typography.titleSmall)
            Text("Token saved: ${if (worker.tokenSaved) "yes" else "no"}")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Action("Use for Library sync", true, viewModel::useForSync)
                Action("Wi-Fi only: ${if (worker.wifiOnly) "on" else "off"}", true, viewModel::toggleWifiOnly)
                Action("Sync now", !worker.running, viewModel::syncNow)
                Action("Confirm", worker.canConfirm && !worker.running, viewModel::confirmPending)
                Action("Allow shrink", worker.canAllowShrink && !worker.running, viewModel::allowShrinkPending)
                Action("Cancel", worker.running, viewModel::cancelSync)
            }
            Text(worker.message)
            if (worker.progress.isNotEmpty()) Text(worker.progress)
            if (worker.lastRun.isNotEmpty()) Text("Last run: ${worker.lastRun}")
            if (state.running) Text("Running")
            Mono(state.report)
        }
    }
}

@Composable
private fun Action(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Button(onClick = onClick, enabled = enabled) { Text(label) }
}

@Composable
private fun Mono(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        fontFamily = FontFamily.Monospace,
        modifier = Modifier.horizontalScroll(rememberScrollState()),
    )
}
