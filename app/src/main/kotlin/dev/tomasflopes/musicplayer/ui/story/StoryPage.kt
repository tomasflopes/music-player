package dev.tomasflopes.musicplayer.ui.story

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.ui.stats.RankedSong
import dev.tomasflopes.musicplayer.ui.stats.WrappedData

/** What the pages draw: the period's numbers and its top songs, best first. */
data class StoryData(
    val wrapped: WrappedData,
    val top: List<RankedSong>,
    /** What stands for the comeback artist. */
    val comebackCover: Song? = null,
)

/** What a page can ask of the story. */
class StoryActions(
    val close: () -> Unit = {},
    val playTop: () -> Unit = {},
)

/**
 * One full-screen page of a story (ADR 0168). A new page is a new implementation with an `@IntoSet` binding in
 * `StoryModule`; the screen never names one.
 */
interface StoryPage {
    val id: String

    /** Ascending: the page with the lowest order comes first. */
    val order: Int

    /** False when the period has nothing for this page; the story then leaves it out. */
    fun hasContent(data: WrappedData): Boolean

    /** True when the top of the page is light, so what lies over it is dark. */
    fun onLight(data: WrappedData): Boolean = false

    /** Draws behind the system bars; [safe] is the room taken by them and by the story's header. */
    @Composable
    fun Content(
        data: StoryData,
        actions: StoryActions,
        safe: PaddingValues,
    )
}
