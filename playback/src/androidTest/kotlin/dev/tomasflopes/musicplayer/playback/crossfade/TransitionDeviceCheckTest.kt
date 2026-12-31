package dev.tomasflopes.musicplayer.playback.crossfade

import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tomasflopes.musicplayer.core.model.AlbumId
import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.crossfade.CrossfadeDecision
import dev.tomasflopes.musicplayer.core.model.crossfade.CrossfadeSettings
import dev.tomasflopes.musicplayer.core.model.crossfade.Transition
import dev.tomasflopes.musicplayer.core.model.crossfade.TransitionCause
import dev.tomasflopes.musicplayer.core.model.crossfade.TransitionStyle
import dev.tomasflopes.musicplayer.core.model.transition.BeatMatchTechnique
import dev.tomasflopes.musicplayer.core.model.transition.BeatPhase
import dev.tomasflopes.musicplayer.core.model.transition.CrossfadeTechnique
import dev.tomasflopes.musicplayer.core.model.transition.TransitionConfig
import dev.tomasflopes.musicplayer.core.model.transition.TransitionPlan
import dev.tomasflopes.musicplayer.core.model.transition.TransitionPlanner
import dev.tomasflopes.musicplayer.core.model.transition.TransitionProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class TransitionDeviceCheckTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val attributes =
        AudioAttributes
            .Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val config = TransitionConfig()
    private lateinit var first: ExoPlayer
    private lateinit var second: ExoPlayer
    private lateinit var engine: TwoPlayerCrossfadeEngine

    private class RecordingHost(
        var active: ExoPlayer,
        private val plan: PlannedTransition,
    ) : CrossfadeHost {
        @Volatile var retiring: ExoPlayer? = null

        @Volatile var incomingSpeedAtStart = -1f

        @Volatile var finished = 0
        private var planned = false

        override val activePlayer: ExoPlayer get() = active

        override suspend fun planNext(): PlannedTransition? = if (planned) null else plan.also { planned = true }

        override suspend fun fadeStarted(incoming: ExoPlayer) {
            incomingSpeedAtStart = incoming.playbackParameters.speed
            retiring = active
            active = incoming
        }

        override suspend fun fadeFinished() {
            finished++
        }
    }

    @Before
    fun setUp() {
        onMain {
            first = ExoPlayer.Builder(context).build().also { it.setAudioAttributes(attributes, false) }
            second = ExoPlayer.Builder(context).build()
            engine = TwoPlayerCrossfadeEngine(scope, { second }, attributes, config)
        }
    }

    @After
    fun tearDown() {
        onMain {
            engine.release()
            first.release()
            second.release()
        }
        scope.cancel()
    }

    @Test
    fun theIncomingSongRunsAtThePlannedSpeedAndBothPlayersEndAtFullSpeed() {
        val outgoingFile = asset("click90_40s_cbr_44100.mp3")
        val incomingFile = asset("click92_40s_cbr_44100.mp3")
        val outgoingProfile = profile(90.0, introEndMs = 20_000, outroStartMs = 20_000)
        val incomingProfile = profile(92.0, introEndMs = 20_000, outroStartMs = 20_000)
        val plan = plan(outgoingProfile, incomingProfile)
        val decision = CrossfadeDecision.Fade(plan.overlapMs)
        val fallback = CrossfadeDecision.Fade(FALLBACK_MS)
        val planned = PlannedTransition(item(incomingFile), decision, DURATION_MS, plan, fallback)
        assertTrue("the plan stretches the incoming song", plan.incomingSpeed != 1f && plan.easeBack.isNotEmpty())
        val host = RecordingHost(first, planned)

        onMain {
            first.setMediaItem(item(outgoingFile), (plan.switchPointMs - LEAD_MS).coerceAtLeast(0))
            first.prepare()
            first.play()
            engine.attach(host)
            engine.invalidate()
        }
        waitFor { host.retiring != null }
        Thread.sleep(config.startLagLearnMs)
        val beatError = beatErrorMs(plan, checkNotNull(host.retiring), host.active)
        Log.i(TAG, "beat-phase error $beatError ms")
        waitFor { host.finished == 1 }

        assertTrue("beat-phase error $beatError ms", abs(beatError) <= MAX_BEAT_ERROR_MS)
        assertEquals("the plan stretches 92 BPM to 90", 90.0 / 92.0, plan.ratio, 1e-9)
        assertEquals("incoming runs at the planned speed", plan.incomingSpeed, host.incomingSpeedAtStart, 0f)
        onMain {
            assertEquals("incoming ends at full volume", 1f, host.active.volume, 0f)
            assertEquals("outgoing ends at speed 1.0", 1f, checkNotNull(host.retiring).playbackParameters.speed, 0f)
            assertEquals("the retired player is empty", 0, first.mediaItemCount)
        }
        waitFor { onMain { host.active.playbackParameters.speed } == 1f }
        onMain { assertEquals("incoming ends at speed 1.0", 1f, host.active.playbackParameters.speed, 0f) }
    }

    private class Jump(
        val positionMs: Long,
        val atMs: Long,
    )

    private fun beatErrorMs(
        plan: TransitionPlan.Overlap,
        outgoing: ExoPlayer,
        incoming: ExoPlayer,
    ): Double {
        val players = listOf(outgoing, incoming)
        val before = onMain { players.map { it.currentPosition } }
        val jumps = arrayOfNulls<Jump>(players.size)
        waitFor(JUMP_SAMPLE_MS) {
            onMain {
                players.forEachIndexed { i, player ->
                    val position = player.currentPosition
                    if (jumps[i] == null && position != before[i]) {
                        jumps[i] = Jump(position, SystemClock.elapsedRealtime())
                    }
                }
                jumps.none { it == null }
            }
        }
        val speed = onMain { incoming.playbackParameters.speed }.toDouble()
        val (left, entered) = jumps.map { checkNotNull(it) }
        val at = maxOf(left.atMs, entered.atMs)
        return BeatPhase.errorMs(
            checkNotNull(plan.outgoingGrid),
            (left.positionMs + at - left.atMs).toDouble(),
            checkNotNull(plan.incomingGrid),
            entered.positionMs + (at - entered.atMs) * speed,
            speed,
        )
    }

    private fun plan(
        outgoing: TransitionProfile,
        incoming: TransitionProfile,
    ): TransitionPlan.Overlap {
        val planner = TransitionPlanner(listOf(BeatMatchTechnique(), CrossfadeTechnique()), config)
        val settings = CrossfadeSettings(enabled = true, durationMs = 4_000, style = TransitionStyle.DJ_MIX)
        val transition = Transition(song(1), song(2), TransitionCause.END_OF_SONG, shuffled = true, repeatOne = false)
        val plan = planner.plan(settings, transition, outgoing, incoming)
        assertNotNull("the planner made no overlap: $plan", plan as? TransitionPlan.Overlap)
        return plan as TransitionPlan.Overlap
    }

    private fun profile(
        tempo: Double,
        introEndMs: Long,
        outroStartMs: Long,
    ) = TransitionProfile(tempo, 0.0, 0.9f, 0, introEndMs, outroStartMs, DURATION_MS - 500)

    private fun song(id: Long) =
        Song(
            id = SongId(id),
            title = "Click $id",
            artistId = ArtistId(id),
            artistName = "Artist",
            albumId = AlbumId(id),
            albumTitle = "Album $id",
            albumArtist = "Artist",
            trackNumber = 1,
            discNumber = 1,
            durationMs = DURATION_MS,
            volumeName = "external_primary",
            path = "Music/$id.mp3",
            fileName = "$id.mp3",
            folderPath = "Music",
            dateAddedEpochSec = 0,
            contentUri = "content://media/$id",
            hasCover = false,
        )

    private fun item(file: File) = MediaItem.fromUri(Uri.fromFile(file))

    private fun asset(name: String): File =
        File(context.cacheDir, name).also { file ->
            instrumentation.context.assets
                .open(name)
                .use { input -> file.outputStream().use { input.copyTo(it) } }
        }

    private fun waitFor(
        sampleMs: Long = SAMPLE_MS,
        condition: () -> Boolean,
    ) {
        val deadline = System.currentTimeMillis() + TIMEOUT_MS
        while (!condition()) {
            assertTrue("timed out waiting", System.currentTimeMillis() < deadline)
            Thread.sleep(sampleMs)
        }
    }

    private fun <T> onMain(block: () -> T): T {
        var result: Any? = null
        instrumentation.runOnMainSync { result = block() }
        @Suppress("UNCHECKED_CAST") // result holds what block returned
        return result as T
    }

    private companion object {
        const val DURATION_MS = 40_000L
        const val LEAD_MS = 4_000L
        const val FALLBACK_MS = 4_000L
        const val SAMPLE_MS = 100L
        const val JUMP_SAMPLE_MS = 2L
        const val MAX_BEAT_ERROR_MS = 80.0
        const val TAG = "BeatCheck"
        const val TIMEOUT_MS = 60_000L
    }
}
