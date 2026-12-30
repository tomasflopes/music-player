package dev.tomasflopes.musicplayer.ui.mixes

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import kotlinx.coroutines.launch

/** "Save as mix": opens the new-mix editor filled from the queue. Nothing is saved here. */
@Composable
fun SaveAsMixButton(
    viewModel: SaveAsMixViewModel,
    modifier: Modifier = Modifier,
) {
    val openNewMix = LocalNewMix.current
    val scope = rememberCoroutineScope()
    OutlinedButton(
        onClick = { scope.launch { openNewMix(viewModel.seeds()) } },
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.s),
    ) {
        Icon(Icons.Filled.AutoAwesome, contentDescription = null)
        Text("Save as mix", modifier = Modifier.padding(start = Spacing.xxs))
    }
}
