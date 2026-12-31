package dev.tomasflopes.musicplayer.core.analysis

object AnalysisConstraintRule {
    const val FREE_UP_TO = 100

    const val BATCH_MINUTES = 9L

    fun requiresCharging(waiting: Int): Boolean = waiting > FREE_UP_TO
}

interface AnalysisScheduler {
    suspend fun request()
}
