package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue.Settled
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay

private const val RESET_AFTER_REMOVE_MS = 400L

@Composable
fun SwipeToRemove(
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val latestRemove by rememberUpdatedState(onRemove)
    val threshold = SwipeToDismissBoxDefaults.positionalThreshold
    val swipe = remember { SwipeToDismissBoxState(Settled, threshold) }
    var asked by remember { mutableStateOf(false) }

    LaunchedEffect(swipe) {
        snapshotFlow { swipe.targetValue }.collect {
            if (it != Settled && !asked) {
                asked = true
                latestRemove()
            }
        }
    }
    LaunchedEffect(swipe) {
        snapshotFlow { swipe.settledValue }.collect {
            if (it != Settled) {
                delay(RESET_AFTER_REMOVE_MS)
                swipe.snapTo(Settled)
            }
        }
    }
    SwipeToDismissBox(
        state = swipe,
        modifier =
            modifier.pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    asked = false
                }
            },
        backgroundContent = {},
    ) { content() }
}
