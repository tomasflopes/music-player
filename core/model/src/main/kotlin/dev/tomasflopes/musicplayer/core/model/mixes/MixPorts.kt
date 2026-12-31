package dev.tomasflopes.musicplayer.core.model.mixes

import kotlinx.coroutines.flow.Flow

interface MixReader {
    fun observeMixes(): Flow<List<Mix>>

    fun observeMix(id: MixId): Flow<Mix?>

    suspend fun mix(id: MixId): Mix?
}

interface MixStore {
    suspend fun create(
        name: String,
        seeds: List<MixSeed>,
        nowEpochMs: Long,
    ): MixId

    suspend fun rename(
        id: MixId,
        name: String,
        nowEpochMs: Long,
    )

    suspend fun replaceSeeds(
        id: MixId,
        seeds: List<MixSeed>,
        nowEpochMs: Long,
    )

    suspend fun delete(id: MixId)
}
