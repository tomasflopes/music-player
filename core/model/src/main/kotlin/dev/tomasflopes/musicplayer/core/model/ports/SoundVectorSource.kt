package dev.tomasflopes.musicplayer.core.model.ports

import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace

interface SoundVectorSource {
    suspend fun space(): SoundSpace
}
