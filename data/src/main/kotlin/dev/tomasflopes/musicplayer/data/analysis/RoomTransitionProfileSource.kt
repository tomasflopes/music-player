package dev.tomasflopes.musicplayer.data.analysis

import dev.tomasflopes.musicplayer.core.analysis.ActiveProfilerVersion
import dev.tomasflopes.musicplayer.core.analysis.TransitionProfiles
import dev.tomasflopes.musicplayer.core.model.transition.TransitionProfile
import dev.tomasflopes.musicplayer.core.model.transition.TransitionProfileSource
import dev.tomasflopes.musicplayer.data.db.MusicDatabase
import javax.inject.Inject

/**
 * The transition data of one song over Room (ADR 0092): one query for the whole BLOB of its current profile (the
 * fixed part and the energy curve, ADR 0065, 0104; about 1 KB), decoded into a [TransitionProfile]. No decoding of
 * audio, no schema change; a song without a current profile, or with numbers that cannot be a beat grid, has none.
 */
class RoomTransitionProfileSource
    @Inject
    constructor(
        private val db: MusicDatabase,
        private val active: ActiveProfilerVersion,
    ) : TransitionProfileSource {
        override suspend fun profile(songId: Long): TransitionProfile? = profile(songId, active.current())

        /** Both sides from one version, so a switch between the two reads can't mix them (ADR 0149). */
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
