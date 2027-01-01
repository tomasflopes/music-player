package dev.tomasflopes.musicplayer.playback

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.queue.LaneDay
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.queue.Steering
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlaybackCommandsRefillTest {
    private fun refs(vararg ids: Long) = ids.map { SongRef(SongId(it), ArtistId(1)) }

    private val entrySeeds =
        listOf(
            RefillSeed.Mix(4),
            RefillSeed.Song(9),
            RefillSeed.Lane(LaneDay(5, 20_000)),
            RefillSeed.ArtistMix(3),
            null,
        )

    @Test
    fun a_refill_batch_round_trips_through_a_bundle() {
        val songs = refs(1, 2, 3)

        val lane = RefillSeed.Lane(LaneDay(5, 20_000))

        listOf(
            RefillSeed.Song(9),
            RefillSeed.Mix(4),
            lane,
            RefillSeed.ArtistMix(3),
            RefillSeed.Discover,
            RefillSeed.Shuffle,
        ).forEach { seed ->
            val bundle = PlaybackCommands.bundleOf(songs, seed, 7, PlaySource.MIX)

            assertEquals(songs, PlaybackCommands.refsOf(bundle))
            assertEquals(seed, PlaybackCommands.seedOf(bundle))
            assertEquals(7, PlaybackCommands.epochOf(bundle))
            assertEquals(PlaySource.MIX, PlaybackCommands.sourceOf(bundle))
        }
    }

    @Test
    fun a_steering_swap_round_trips_with_and_without_an_anchor() {
        listOf(Steering(0.3), Steering(0.7, SongId(9))).forEach { steering ->
            val bundle = PlaybackCommands.bundleOf(refs(1, 2), RefillSeed.Mix(4), 7, PlaySource.MIX, steering)

            assertEquals(steering, PlaybackCommands.steeringOf(bundle))
            assertEquals(refs(1, 2), PlaybackCommands.refsOf(bundle))
            assertEquals(7, PlaybackCommands.epochOf(bundle))
        }
    }

    @Test
    fun a_play_request_keeps_each_kind_of_entry_seed_and_a_plain_one_has_none() {
        entrySeeds.forEach { seed ->
            val request = PlayRequest(refs(1), 0, false, PlaySource.SEARCH, picked = true, seed = seed)

            assertEquals(request, PlaybackCommands.requestOf(PlaybackCommands.bundleOf(request)))
        }
    }

    @Test
    fun a_removed_entry_keeps_each_kind_of_entry_seed_for_the_undo() {
        entrySeeds.forEach { seed ->
            val removed =
                RemovedQueueEntry(
                    index = 3,
                    ref = refs(1).single(),
                    source = PlaySource.RADIO,
                    manual = false,
                    playlistId = null,
                    wasCurrent = false,
                    positionMs = 0,
                    wasPlaying = false,
                    seed = seed,
                )

            assertEquals(removed, PlaybackCommands.removedOf(PlaybackCommands.bundleOf(removed)))
        }
    }
}
