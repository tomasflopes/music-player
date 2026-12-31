package dev.tomasflopes.musicplayer.data.analysis

import dev.tomasflopes.musicplayer.core.analysis.ActiveProfilerVersion
import dev.tomasflopes.musicplayer.core.analysis.TransitionProfiles
import dev.tomasflopes.musicplayer.core.model.transition.TransitionProfile
import dev.tomasflopes.musicplayer.core.model.transition.TransitionProfileSource
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import javax.inject.Inject

class RoomTransitionProfileSource
    @Inject
    constructor(
        private val db: MusicDatabase,
        private val active: ActiveProfilerVersion,
    ) : TransitionProfileSource {
        override suspend fun profile(songId: Long): TransitionProfile? = profile(songId, active.current())

        override suspend fun pair(
            outgoing: Long,
            incoming: Long,
        ): Pair<TransitionProfile?, TransitionProfile?> {
            val version = active.current()
            return profile(outgoing, version) to profile(incoming, version)
        }

        private suspend fun profile(
            songId: Long,
            version: Int,
        ): TransitionProfile? = db.soundProfileDao().soundBlob(songId, version)?.let { TransitionProfiles.fromBlob(it) }
    }
