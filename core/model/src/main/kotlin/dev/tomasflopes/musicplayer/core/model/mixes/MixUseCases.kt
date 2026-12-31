package dev.tomasflopes.musicplayer.core.model.mixes

import java.time.Clock

internal fun cleanSeeds(
    seeds: List<MixSeed>,
    minSeeds: Int,
): List<MixSeed>? {
    val distinct = seeds.distinct()
    val allowed = maxOf(minSeeds, MixLimits.MIN_SEEDS)..MixLimits.MAX_SEEDS
    return distinct.takeIf { it.size in allowed }
}

class CreateMix(
    private val store: MixStore,
    private val clock: Clock,
) {
    sealed interface Result {
        data class Created(
            val id: MixId,
        ) : Result

        data object InvalidName : Result

        data object InvalidSeeds : Result
    }

    suspend operator fun invoke(
        name: String,
        seeds: List<MixSeed>,
        minSeeds: Int = MixLimits.CREATE_MIN_SEEDS,
    ): Result {
        val clean = MixName.clean(name)
        val valid = cleanSeeds(seeds, minSeeds)
        return when {
            clean == null -> Result.InvalidName
            valid == null -> Result.InvalidSeeds
            else -> Result.Created(store.create(clean, valid, clock.millis()))
        }
    }
}

class UpdateMix(
    private val store: MixStore,
    private val clock: Clock,
) {
    enum class Result { UPDATED, INVALID_NAME, INVALID_SEEDS }

    suspend operator fun invoke(
        id: MixId,
        name: String,
        seeds: List<MixSeed>,
        minSeeds: Int = MixLimits.MIN_SEEDS,
    ): Result {
        val clean = MixName.clean(name)
        val valid = cleanSeeds(seeds, minSeeds)
        return when {
            clean == null -> Result.INVALID_NAME
            valid == null -> Result.INVALID_SEEDS
            else -> {
                val now = clock.millis()
                store.rename(id, clean, now)
                store.replaceSeeds(id, valid, now)
                Result.UPDATED
            }
        }
    }
}

class DeleteMix(
    private val store: MixStore,
) {
    suspend operator fun invoke(id: MixId) = store.delete(id)
}
