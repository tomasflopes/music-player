package dev.tomasflopes.musicplayer.refill

import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.taste.config.ShuffleRefillConfig
import dev.tomasflopes.musicplayer.core.taste.lists.TasteShuffleInput
import dev.tomasflopes.musicplayer.core.taste.lists.TasteShufflePolicy
import dev.tomasflopes.musicplayer.core.taste.score.ScoreBoard
import dev.tomasflopes.musicplayer.playback.RefillSignal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * Keeps any shuffled queue going (ADR 0116): Shuffle all, and an album, playlist or list played or turned to shuffle.
 * The next [ShuffleRefillConfig.batchSize] songs come from the whole library through [TasteShufflePolicy], logged as
 * `shuffle_all` and never picked. Off with "Keep playing when the queue ends".
 */
class ShuffleRefillSource(
    private val settings: SettingsRepository,
    private val library: RefillLibrary,
    private val board: ScoreBoard,
    private val policy: TasteShufflePolicy,
    private val config: ShuffleRefillConfig,
) : RefillSource {
    override fun handles(seed: RefillSeed) = seed == RefillSeed.Shuffle

    override val lowWater: Int get() = config.lowWater

    override suspend fun enabled(): Boolean = settings.extendSingleSongs.first()

    override suspend fun batch(signal: RefillSignal): RefillBatch =
        withContext(Dispatchers.Default) {
            val songs = library.library()
            val input =
                TasteShuffleInput(
                    library = songs,
                    songScores = board.observeRanked().first().associate { it.songId to it.score },
                    artistScores = board.observeArtistRanked().first().associate { it.artistId to it.score },
                    recentlyPlayed = library.recentlyPlayed(config.recentDays),
                    queued = library.queuedInOrder(signal, songs),
                    precedingArtists = signal.lastArtists,
                )
            RefillBatch(policy.pick(input, Random.Default), PlaySource.SHUFFLE_ALL)
        }
}
