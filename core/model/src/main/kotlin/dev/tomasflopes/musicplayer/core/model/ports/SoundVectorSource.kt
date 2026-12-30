package dev.tomasflopes.musicplayer.core.model.ports

import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace

/**
 * The sound of every profiled in-library song as one [SoundSpace], for lists that rank by similarity (ADR 0069).
 * `:core:taste` uses this and never sees a sound profile.
 */
interface SoundVectorSource {
    /**
     * Songs that are in the library and have a profile for the current profiler version, rows in ascending song id.
     * Normalised and weighted already. Later calls return the same instance while the profiles are unchanged; after a
     * profile was added or replaced, or a song left the library, the next call builds a new one (ADR 0140). Use one
     * instance for one batch: rows of two instances do not match.
     */
    suspend fun space(): SoundSpace
}
