package dev.tomasflopes.musicplayer.ui.art

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import dev.tomasflopes.musicplayer.core.model.Song
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

/** The colour a song's cover gives the surfaces around it. */
interface CoverTints {
    /** `null` while unknown. */
    suspend fun tint(song: Song): Color?
}

/** What previews and tests get until a real one is provided. */
object NoCoverTints : CoverTints {
    override suspend fun tint(song: Song): Color? = null
}

val LocalCoverTints = staticCompositionLocalOf<CoverTints> { NoCoverTints }

/**
 * Works each cover's tint out once, off the main thread, and keeps it in memory. [pixels] is the cover, small, or
 * `null` when it cannot be read. A song without a cover, or whose read fails, takes the colour of its initials tile;
 * only a tint from a real cover is kept and shared by the album.
 */
class CachedCoverTints(
    private val pixels: suspend (Song) -> IntArray?,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : CoverTints {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    // Holds the work itself, so places asking together wait for one computation.
    private val cache =
        object : LinkedHashMap<CoverKey, Deferred<Color?>>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<CoverKey, Deferred<Color?>>) = size > MAX
        }

    override suspend fun tint(song: Song): Color {
        if (!song.hasCover) return song.coverTile().color
        val key = song.coverKey(sizePx = 0)
        val work =
            synchronized(cache) {
                cache[key]?.takeUnless { it.isCancelled }
                    ?: scope
                        .async { pixels(song)?.let(::tintFromPixels) }
                        .also { cache[key] = it }
            }
        return work.await() ?: song.coverTile().color.also { synchronized(cache) { cache.remove(key, work) } }
    }

    private companion object {
        const val MAX = 500
    }
}

private const val TINT_FADE_MS = 300

/** [song]'s tint, fading from the last one; `surfaceContainerHigh` until the first is known. */
@Composable
fun rememberCoverTint(song: Song?): Color {
    val tints = LocalCoverTints.current
    val known by produceState<Color?>(initialValue = null, song, tints) {
        value = song?.let { tints.tint(it) }
    }
    val tint by animateColorAsState(
        targetValue = known ?: MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = tween(TINT_FADE_MS),
        label = "cover tint",
    )
    return tint
}

/** Quiet text on a tint. */
@Composable
fun quietOnTint(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
