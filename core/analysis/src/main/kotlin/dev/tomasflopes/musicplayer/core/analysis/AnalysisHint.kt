package dev.tomasflopes.musicplayer.core.analysis

import kotlinx.coroutines.flow.Flow

interface AnalysisHintStore {
    val dismissed: Flow<Boolean>

    suspend fun dismiss()
}

object AnalysisHintRule {
    fun shouldShow(
        profiled: Int,
        waiting: Int,
        dismissed: Boolean,
    ): Boolean = !dismissed && profiled == 0 && AnalysisConstraintRule.requiresCharging(waiting)
}
