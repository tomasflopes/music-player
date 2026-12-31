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

interface CoverTints {
    suspend fun tint(song: Song): Color?
}

object NoCoverTints : CoverTints {
    override suspend fun tint(song: Song): Color? = null
}

val LocalCoverTints = staticCompositionLocalOf<CoverTints> { NoCoverTints }

class CachedCoverTints(
    private val pixels: suspend (Song) -> IntArray?,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : CoverTints {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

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

@Composable
fun quietOnTint(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
