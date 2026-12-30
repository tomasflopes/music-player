package dev.tomasflopes.musicplayer.steer

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.queue.Steering
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.model.undo.UndoSlot
import dev.tomasflopes.musicplayer.core.taste.LoudnessBand
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.config.RadioConfig
import dev.tomasflopes.musicplayer.core.taste.config.SteerConfig
import dev.tomasflopes.musicplayer.core.taste.steer.SteerAction
import dev.tomasflopes.musicplayer.core.taste.steer.SteerPolicy
import dev.tomasflopes.musicplayer.playback.PlaybackController
import dev.tomasflopes.musicplayer.playback.RefillSignal
import dev.tomasflopes.musicplayer.radio.ShortMessages
import dev.tomasflopes.musicplayer.radio.StartRadio
import dev.tomasflopes.musicplayer.refill.RefillBatch
import dev.tomasflopes.musicplayer.refill.RefillSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One tap on Calmer, Harder or More like this (ADR 0147): a batch from the refill source of the queue's seed, aimed at
 * the new level, replaces the automatic songs still to come. When nothing can change it says why and changes nothing.
 * Call it on the main thread.
 */
@Suppress("LongParameterList")
class SteerQueue(
    private val playback: PlaybackController,
    private val vectors: SoundVectorSource,
    private val sources: () -> Set<RefillSource>,
    private val undo: UndoSlot,
    private val messages: ShortMessages,
    private val policy: SteerPolicy,
    private val config: SteerConfig,
    private val radio: RadioConfig,
    private val mix: MixConfig,
) {
    suspend operator fun invoke(action: SteerAction) {
        val signal = playback.steerSignal()
        val current =
            playback.state.value.current
                ?.id
        if (signal != null && current != null) swap(action, signal, current)?.let(messages::show)
    }

    /** Why nothing changed, or null when the swap was sent. */
    private suspend fun swap(
        action: SteerAction,
        signal: RefillSignal,
        current: SongId,
    ): String? {
        val space = vectors.space()
        val level = levelOf(space, current)
        val steering = level?.let { policy.next(action, signal.steering, current, it) }
        return when {
            level == null -> StartRadio.NO_PROFILE
            steering == null -> if (action == SteerAction.CALMER) AT_CALMEST else AT_HARDEST
            else -> send(action, signal.copy(seed = seedFor(action, signal, current), steering = steering), space)
        }
    }

    private suspend fun send(
        action: SteerAction,
        wanted: RefillSignal,
        space: SoundSpace,
    ): String? {
        val steering = checkNotNull(wanted.steering)
        val batch = batchFor(wanted)
        val songs = inside(space, batch.songs, wanted.seed, steering)
        if (songs.size < config.minSongs) return "Not enough ${words(action)} left"
        playback.steer(songs.map(Song::ref), wanted.seed, batch.source, steering, wanted.epoch)
        offerUndo(action, wanted.epoch, steering)
        return null
    }

    /** "More like this" sounds like the current song; a mix stays that mix, with the song as its anchor. */
    private fun seedFor(
        action: SteerAction,
        signal: RefillSignal,
        current: SongId,
    ): RefillSeed =
        if (action == SteerAction.MORE_LIKE_THIS && signal.seed !is RefillSeed.Mix) {
            RefillSeed.Song(current.value)
        } else {
            signal.seed
        }

    private suspend fun batchFor(signal: RefillSignal): RefillBatch =
        sources().firstOrNull { it.handles(signal.seed) }?.batch(signal) ?: RefillBatch.NONE

    private fun inside(
        space: SoundSpace,
        songs: List<Song>,
        seed: RefillSeed,
        steering: Steering,
    ): List<Song> {
        val tolerance = if (seed is RefillSeed.Mix) mix.loudnessTolerance else radio.loudnessTolerance
        val band = LoudnessBand(space, listOf(steering.level), tolerance)
        return songs.filter { song ->
            val row = space.indexOf(song.id.value)
            row >= 0 && band.contains(row)
        }
    }

    private fun levelOf(
        space: SoundSpace,
        song: SongId,
    ): Double? {
        val row = space.indexOf(song.value)
        return if (row < 0) null else space.levels?.get(row)?.toDouble()
    }

    /** The undo is offered only once the player shows the swap; a queue that changed meanwhile offers none. */
    private suspend fun offerUndo(
        action: SteerAction,
        epoch: Int,
        steering: Steering,
    ) {
        withTimeoutOrNull(config.applyTimeoutMs) {
            playback.state.first { it.epoch != epoch && it.steering == steering }
        } ?: return
        undo.offer("${words(action).replaceFirstChar(Char::uppercase)} next") { playback.undoSteer() }
    }

    private fun words(action: SteerAction) =
        when (action) {
            SteerAction.CALMER -> "calmer songs"
            SteerAction.HARDER -> "harder songs"
            SteerAction.MORE_LIKE_THIS -> "songs like this"
        }

    companion object {
        const val AT_CALMEST = "Already at the calmest"
        const val AT_HARDEST = "Already at the hardest"
    }
}
