package dev.tomasflopes.musicplayer.debug.writespike

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

/** Debug → Write test: the same add, replace and delete tests with each way of writing to the music folder. */
@Composable
fun WriteSpikeScreen(
    viewModel: WriteSpikeViewModel,
    grant: (AccessState.NeedsScreen) -> Unit,
) {
    val state by viewModel.state.collectAsState()
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Write test", style = MaterialTheme.typography.titleMedium)
            Text("Writes only to Music/zz-sync-spike/. Push the test files before each candidate.")
            Mono(state.access)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.candidates.forEach { id ->
                    FilterChip(selected = id == state.chosen, onClick = { viewModel.choose(id) }, label = { Text(id) })
                }
            }
            val idle = !state.running
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.needs.isNotEmpty()) {
                    Action("Grant: ${state.needs}", idle) { viewModel.needed()?.let(grant) }
                }
                Action("Scan test files", idle, viewModel::scan)
                Action("Names", idle, viewModel::names)
                Action("History", idle, viewModel::history)
                Action("Same-size replace", idle, viewModel::sameSize)
                if (state.canStop) {
                    Action("Kill test: hold", idle, viewModel::holdInside)
                    Action("Kill test: check", idle, viewModel::afterKill)
                }
                Action("Broken replace", idle, viewModel::broken)
                if (state.canProbe) Action("Rename probe", idle, viewModel::renameProbe)
                Action("100 replaces", idle, viewModel::replaceBulk)
                Action("Background: 10 replaces", idle, viewModel::background)
                Action("100 deletes", idle, viewModel::deleteBulk)
                Action("Writer contract", idle, viewModel::writerContract)
                Action("Large folder", idle, viewModel::largeFolder)
                Action("Compare listings", idle, viewModel::compareListings)
                Action("Cancel", state.running, viewModel::cancel)
                Action("Drop write access", idle, viewModel::dropWrite)
            }
            if (state.running) Text("Running ${state.progress}")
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
