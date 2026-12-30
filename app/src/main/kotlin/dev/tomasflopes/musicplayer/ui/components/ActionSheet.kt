package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import dev.tomasflopes.musicplayer.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * The app's "More options" sheet: [header], a thin line, then rows. [content] gets `choose`, which runs a row's
 * action and then slides the sheet away before it leaves the composition.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionSheet(
    onDismiss: () -> Unit,
    header: @Composable () -> Unit,
    content: @Composable (choose: (() -> Unit) -> Unit) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    AppSheet(onDismiss, sheetState) {
        header()
        HorizontalDivider(Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.xxs))
        content { action ->
            action()
            scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
        }
    }
}

/** A sheet's header for a page: just its name. */
@Composable
fun SheetTitle(name: String) {
    Text(
        text = name,
        style = MaterialTheme.typography.headlineSmall,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.xxs),
    )
}
