package dev.tomasflopes.musicplayer.ui.story

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.ui.stats.RankedSong
import dev.tomasflopes.musicplayer.ui.stats.WrappedData

data class StoryData(
    val wrapped: WrappedData,
    val top: List<RankedSong>,
    val comebackCover: Song? = null,
)

class StoryActions(
    val close: () -> Unit = {},
    val playTop: () -> Unit = {},
)

interface StoryPage {
    val id: String

    val order: Int

    fun hasContent(data: WrappedData): Boolean

    fun onLight(data: WrappedData): Boolean = false

    @Composable
    fun Content(
        data: StoryData,
        actions: StoryActions,
        safe: PaddingValues,
    )
}
