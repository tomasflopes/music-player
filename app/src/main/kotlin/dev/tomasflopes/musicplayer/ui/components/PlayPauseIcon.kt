package dev.tomasflopes.musicplayer.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val SWAP_MS = 200

@Composable
fun PlayPauseIcon(
    playing: Boolean,
    size: Dp = 24.dp,
) {
    AnimatedContent(
        targetState = playing,
        modifier = Modifier.size(size).semantics { contentDescription = if (playing) "Pause" else "Play" },
        transitionSpec = {
            (fadeIn(tween(SWAP_MS)) + scaleIn(tween(SWAP_MS))) togetherWith
                (fadeOut(tween(SWAP_MS)) + scaleOut(tween(SWAP_MS)))
        },
        label = "play pause",
    ) { shown ->
        Icon(
            imageVector = if (shown) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
