package dev.tomasflopes.musicplayer.ui.nowplaying

import androidx.compose.animation.Crossfade
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.tomasflopes.musicplayer.core.model.Song

private const val NEW_SONG_MS = 300

@OptIn(ExperimentalAnimationApi::class)
@Composable
internal fun SongCrossfade(
    song: Song,
    changesWhen: (Song) -> Any?,
    modifier: Modifier = Modifier,
    content: @Composable (Song) -> Unit,
) {
    updateTransition(song, label = "song")
        .Crossfade(modifier, tween(NEW_SONG_MS), contentKey = changesWhen) { content(it) }
}
