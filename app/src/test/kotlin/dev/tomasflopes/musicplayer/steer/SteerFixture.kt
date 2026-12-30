package dev.tomasflopes.musicplayer.steer

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.mixes.Mix
import dev.tomasflopes.musicplayer.core.model.mixes.MixId
import dev.tomasflopes.musicplayer.core.model.ports.SoundVectorSource
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.model.undo.SingleUndoSlot
import dev.tomasflopes.musicplayer.core.taste.config.MixConfig
import dev.tomasflopes.musicplayer.core.taste.config.RadioConfig
import dev.tomasflopes.musicplayer.core.taste.config.SteerConfig
import dev.tomasflopes.musicplayer.core.taste.steer.SteerPolicy
import dev.tomasflopes.musicplayer.fakes.FakePlaybackController
import dev.tomasflopes.musicplayer.fakes.testSong
import dev.tomasflopes.musicplayer.lanes.Lanes
import dev.tomasflopes.musicplayer.lanes.testLanes
import dev.tomasflopes.musicplayer.playback.PlaybackState
import dev.tomasflopes.musicplayer.playback.RefillSignal
import dev.tomasflopes.musicplayer.radio.ShortMessages
import dev.tomasflopes.musicplayer.refill.FakeMixReader
import dev.tomasflopes.musicplayer.refill.RefillBatch
import dev.tomasflopes.musicplayer.refill.RefillSource

/** A playlist queue playing song 1 at [level], and one refill source that answers with [batch] at 0.3 and 0.7. */
internal class SteerFixture(
    level: Float? = 0.5f,
    lanes: Lanes = testLanes(),
) {
    val playback = FakePlaybackController()
    val undo = SingleUndoSlot()
    val shown = mutableListOf<String>()
    val asked = mutableListOf<RefillSignal>()

    /** Songs 2..11 are calm (0.3), 12..21 hard (0.7). */
    var batch: List<Song> = songs(2L..11L)

    val signal = RefillSignal(RefillSeed.Song(9), 0, emptyList(), emptyList(), epoch = 4, current = SongId(1))

    /** What the source fails with instead of answering. */
    var failure: Exception? = null
    val failures = mutableListOf<Exception>()
    val mixes = FakeMixReader(Mix(MixId(2), "Run", emptyList(), 1, 1))

    private val source =
        object : RefillSource {
            override fun handles(seed: RefillSeed) = true

            override val lowWater = 0

            override suspend fun enabled() = false

            override suspend fun batch(signal: RefillSignal): RefillBatch {
                asked += signal
                failure?.let { throw it }
                return RefillBatch(batch, PlaySource.RADIO)
            }
        }

    private val space =
        SoundSpace(
            LongArray(21) { it + 1L },
            1,
            FloatArray(21) { it.toFloat() },
            level?.let { current ->
                FloatArray(21) { row ->
                    if (row == 0) {
                        current
                    } else if (row <= 10) {
                        0.3f
                    } else {
                        0.7f
                    }
                }
            },
        )

    val steerQueue =
        SteerQueue(
            playback,
            object : SoundVectorSource {
                override suspend fun space() = space
            },
            { setOf(source) },
            undo,
            object : ShortMessages {
                override fun show(text: String) {
                    shown += text
                }
            },
            SteerPolicy(),
            SteerConfig(),
            RadioConfig(),
            MixConfig(),
            mixes,
            lanes,
            { failures += it },
        )

    init {
        playback.steerable = signal
        playback.playbackState.value = PlaybackState(current = testSong(1), epoch = signal.epoch)
    }

    /** The player shows the swap the last [steerQueue] call sent. */
    fun applySteer() {
        val sent = playback.steered.last()
        val state = playback.playbackState.value
        playback.playbackState.value = state.copy(epoch = sent.epoch + 1, steering = sent.steering)
    }

    fun songs(ids: LongRange) = ids.map { testSong(it) }
}
