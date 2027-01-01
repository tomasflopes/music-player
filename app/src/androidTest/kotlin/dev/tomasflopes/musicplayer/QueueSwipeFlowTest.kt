package dev.tomasflopes.musicplayer

import android.graphics.Point
import android.graphics.Rect
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.ref
import dev.tomasflopes.musicplayer.playback.PlayRequest
import dev.tomasflopes.musicplayer.playback.queue.RepeatMode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val QUEUE_SIZE = 16
private const val STILL_MS = 1_000L

@RunWith(AndroidJUnit4::class)
class QueueSwipeFlowTest {
    private val rig = FlowRig()
    private val screen = rig.screen

    @Before
    fun setUp() {
        rig.prepare()
    }

    @After
    fun tearDown() {
        rig.restore()
    }

    @Test
    fun swipingUpcomingRowsRemovesExactlyThoseSongsAndUndoBringsOneBack() {
        val songs = rig.sampleSongs.distinctBy { it.title }.take(QUEUE_SIZE)
        assertEquals(QUEUE_SIZE, songs.size)
        ActivityScenario.launch(MainActivity::class.java).use {
            openUpNext(songs)
            val (first, second, third) = songs.drop(1)
            val slot = corner(first.title)

            screen.swipeAway(first.title)
            expectUpcoming(songs.drop(1) - first)
            expectRowAt(second.title, slot)

            screen.swipeAway(second.title)
            expectUpcoming(songs.drop(1) - first - second)
            expectRowAt(third.title, slot)

            screen.waitFor("Removed \"${second.title}\" from the queue")
            screen.click(screen.waitFor("Undo"))
            expectUpcoming(songs.drop(1) - first)
            expectRowAt(second.title, slot)
        }
    }

    @Test
    fun theSameSongQueuedTwiceInARowLosesOnlyOne() {
        val songs = rig.sampleSongs.distinctBy { it.title }.take(QUEUE_SIZE)
        val (playing, twice, after) = songs
        val queue = listOf(playing, twice, twice, after) + songs.drop(3)
        ActivityScenario.launch(MainActivity::class.java).use {
            openUpNext(queue)
            val slot = corner(twice.title)

            screen.swipeAway(twice.title)
            expectUpcoming(queue.drop(2))
            expectRowAt(twice.title, slot)

            screen.swipeAway(twice.title)
            expectUpcoming(queue.drop(3))
            expectRowAt(after.title, slot)
        }
    }

    private fun openUpNext(songs: List<Song>) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            rig.playback.setShuffle(false)
            rig.playback.play(PlayRequest(songs.map { it.ref }, 0, false, PlaySource.SONGS, picked = true))
        }
        screen.until("the queue playing", PLAY_WAIT_MS) {
            rig.playback.state.value
                .takeIf { it.isPlaying && it.current?.id == songs.first().id }
        }
        instrumentation.runOnMainSync {
            rig.playback.togglePlayPause()
            repeat(RepeatMode.entries.size) {
                if (rig.playback.state.value.repeatMode != RepeatMode.OFF) rig.playback.cycleRepeatMode()
            }
        }
        openMiniPlayer()
        screen.click(screen.waitFor("Show Up next"))
        var last: Rect? = null
        screen.until("Up next scrolled into place", UI_WAIT_MS) {
            val row = screen.find(songs[1].title)?.let { screen.bounds(songs[1].title) }
            val still = row != null && row == last
            last = row
            row.takeIf { still }
        }
    }

    private fun openMiniPlayer() {
        var next = screen.waitFor("Next")
        while (!next.isClickable) next = next.parent
        screen.click(next.parent)
    }

    private fun corner(title: String): Point = screen.bounds(title).let { Point(it.left, it.top) }

    private fun expectUpcoming(songs: List<Song>) {
        val expected = songs.map { it.id }

        fun upcoming() =
            rig.playback.state.value.upcoming
                .take(expected.size)
                .map { it.id }
        screen.until("the upcoming songs $expected", UI_WAIT_MS) { upcoming().takeIf { it == expected } }
        Thread.sleep(STILL_MS)
        assertEquals(expected, upcoming())
    }

    private fun expectRowAt(
        title: String,
        slot: Point,
    ) {
        screen.until("'$title' at rest in the slot", UI_WAIT_MS) {
            screen.find(title)?.takeIf { it.isVisibleToUser && corner(title) == slot }
        }
    }
}
