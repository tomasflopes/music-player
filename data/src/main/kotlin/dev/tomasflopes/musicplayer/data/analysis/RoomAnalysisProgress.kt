package dev.tomasflopes.musicplayer.data.analysis

import dev.tomasflopes.musicplayer.core.analysis.ActiveProfilerVersion
import dev.tomasflopes.musicplayer.core.analysis.AnalysisBatchRunner
import dev.tomasflopes.musicplayer.core.analysis.SoundProfiler
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import dev.tomasflopes.musicplayer.data.db.dao.AnalysisProgressRow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import javax.inject.Inject

/** What Settings shows about analysis: analysed, still waiting on the phone queue, and given up (ADR 0058, 0059). */
class RoomAnalysisProgress
    @Inject
    constructor(
        private val db: MusicDatabase,
        private val profiler: SoundProfiler,
        private val active: ActiveProfilerVersion,
    ) {
        @OptIn(ExperimentalCoroutinesApi::class)
        fun observe(): Flow<AnalysisProgressRow> =
            active.observe().flatMapLatest {
                db.soundProfileDao().observeProgress(profiler.version, it, AnalysisBatchRunner.MAX_ATTEMPTS)
            }
    }
