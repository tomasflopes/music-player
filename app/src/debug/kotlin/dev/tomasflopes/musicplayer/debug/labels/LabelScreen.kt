package dev.tomasflopes.musicplayer.debug.labels

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Debug → Label songs: two questions per clip, and nothing that names the song (ADR 0148). */
@Composable
fun LabelScreen(viewModel: LabelViewModel) {
    val state by viewModel.state.collectAsState()
    val message by viewModel.message.collectAsState()
    val resolver = LocalContext.current.contentResolver
    val export =
        rememberLauncherForActivityResult(CreateDocument("application/octet-stream")) { uri ->
            if (uri != null) viewModel.onExport { resolver.openOutputStream(uri, "wt") }
        }
    var confirmStartOver by rememberSaveable { mutableStateOf(false) }

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Label songs", style = MaterialTheme.typography.titleLarge)
            when (val shown = state) {
                LabelUiState.Loading -> Text("Choosing the songs")
                is LabelUiState.TooFewSongs ->
                    Text(
                        "This needs ${LabelConfig.SONGS} different songs with a sound profile; " +
                            "there are ${shown.profiled}. Run the sound analysis or import profiles, " +
                            "then open this screen again.",
                    )
                LabelUiState.BrokenFile ->
                    Text("The saved session cannot be read. Start over keeps it under another name.")
                is LabelUiState.Item -> Item(shown, viewModel)
                is LabelUiState.Done -> Text("All done: ${shown.rated} rated, ${shown.skipped} skipped.")
            }
            if (message.isNotEmpty()) Text(message)
            if (state is LabelUiState.Done) {
                OutlinedButton(onClick = viewModel::onBack) { Text("Back") }
            }
            if (state is LabelUiState.Item || state is LabelUiState.Done) {
                FilledTonalButton(onClick = { export.launch("labels.jsonl") }) { Text("Export") }
            }
            if (state !is LabelUiState.Loading && state !is LabelUiState.TooFewSongs) {
                TextButton(onClick = { confirmStartOver = true }) { Text("Start over") }
            }
        }
    }
    if (confirmStartOver) {
        AlertDialog(
            onDismissRequest = { confirmStartOver = false },
            title = { Text("Start over?") },
            text = { Text("A new set of songs is chosen. The answers so far are kept in a file of their own.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmStartOver = false
                        viewModel.onStartOver()
                    },
                ) { Text("Start over") }
            },
            dismissButton = { TextButton(onClick = { confirmStartOver = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Item(
    item: LabelUiState.Item,
    viewModel: LabelViewModel,
) {
    Text("${item.number} of ${item.total}", style = MaterialTheme.typography.headlineMedium)
    Question("Energy", "1 calm, 5 intense", item.energy, viewModel::onEnergy)
    Question("Mood", "1 dark, 5 bright", item.mood, viewModel::onMood)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = viewModel::onPlayAgain, Modifier.weight(1f)) { Text("Play again") }
        OutlinedButton(onClick = viewModel::onSkip, Modifier.weight(1f)) { Text("Skip song") }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = viewModel::onBack, Modifier.weight(1f), enabled = item.number > 1) {
            Text("Back")
        }
        Button(onClick = viewModel::onNext, Modifier.weight(1f), enabled = item.canGoOn) { Text("Next") }
    }
}

@Composable
private fun Question(
    title: String,
    scale: String,
    chosen: Int?,
    onChoose: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("$title: $scale", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (value in LabelConfig.LOWEST..LabelConfig.HIGHEST) {
                if (value == chosen) {
                    Button(onClick = { onChoose(value) }, Modifier.weight(1f)) { Text("$value") }
                } else {
                    OutlinedButton(onClick = { onChoose(value) }, Modifier.weight(1f)) { Text("$value") }
                }
            }
        }
    }
}
