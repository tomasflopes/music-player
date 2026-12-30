package dev.tomasflopes.musicplayer.ui.sound

import dev.tomasflopes.musicplayer.core.analysis.SoundRanking
import dev.tomasflopes.musicplayer.core.analysis.SoundStanding
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The [SoundRanking] of the current space, kept while the source hands out the same instance (ADR 0140), so the
 * sorting happens once per version of the space and not once per song. The space is of the active profiler version
 * (ADR 0149).
 */
@Singleton
class SoundRankings
    @Inject
    constructor(
        private val vectors: SoundVectorSource,
        @SoundWorkDispatcher private val dispatcher: CoroutineDispatcher,
    ) {
        @Volatile
        private var cached: Pair<SoundSpace, SoundRanking>? = null

        suspend fun standing(songId: Long): SoundStanding? =
            withContext(dispatcher) {
                val space = vectors.space()
                val ranking =
                    cached?.takeIf { it.first === space }?.second
                        ?: SoundRanking(space).also { cached = space to it }
                ranking.standing(songId)
            }
    }
