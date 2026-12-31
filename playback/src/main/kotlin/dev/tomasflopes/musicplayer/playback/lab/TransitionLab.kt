package dev.tomasflopes.musicplayer.playback.lab

import android.content.Context
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.crossfade.CrossfadeDecision
import dev.tomasflopes.musicplayer.core.model.transition.BeatGrid
import dev.tomasflopes.musicplayer.core.model.transition.BeatPhase
import dev.tomasflopes.musicplayer.core.model.transition.TransitionConfig
import dev.tomasflopes.musicplayer.core.model.transition.TransitionPlan
import dev.tomasflopes.musicplayer.playback.bass.BassControlSource
import dev.tomasflopes.musicplayer.playback.bass.BassPlayers
import dev.tomasflopes.musicplayer.playback.crossfade.CrossfadeHost
import dev.tomasflopes.musicplayer.playback.crossfade.PlannedTransition
import dev.tomasflopes.musicplayer.playback.crossfade.TwoPlayerCrossfadeEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

class LabSetup(
    val outgoing: Song,
    val incoming: Song,
    val plan: TransitionPlan.Overlap,
    val outgoingGrid: BeatGrid,
    val incomingGrid: BeatGrid,
)

enum class LabPhase { IDLE, WAITING, OVERLAP, AFTER, DRIFT }

data class LabReading(
    val phase: LabPhase = LabPhase.IDLE,
    val outgoingMs: Long = 0,
    val incomingMs: Long = -1,
    val phaseErrorMs: Double = Double.NaN,
    val incomingSpeed: Float = 1f,
)

data class LabSummary(
    val startErrorMs: Double = Double.NaN,
    val endErrorMs: Double = Double.NaN,
    val maxAbsErrorMs: Double = Double.NaN,
    val startLagMs: Long? = null,
    val largestStepMs: Long = 0,
) {
    val driftMs: Double get() = endErrorMs - startErrorMs
}

data class LabState(
    val run: String = "",
    val reading: LabReading = LabReading(),
    val summary: LabSummary = LabSummary(),
    val speedLog: List<String> = emptyList(),
    val message: String = "",
)

@OptIn(UnstableApi::class)
class TransitionLab(
    private val context: Context,
    private val scope: CoroutineScope,
    var config: TransitionConfig = TransitionConfig(),
) {
    private val mutableState = MutableStateFlow(LabState())
    val state: StateFlow<LabState> = mutableState.asStateFlow()
    private var session: Session? = null

    var phaseLock: Boolean = config.phaseLockEnabled

    var bassSwap: Boolean = true

    private var abQueue: ArrayDeque<Boolean> = ArrayDeque()
    private var abSetup: LabSetup? = null

    fun startTransition(setup: LabSetup) {
        abQueue.clear()
        begin("") { Session(setup, bassSwap).also { it.startTransition() } }
    }

    fun startDrift(setup: LabSetup) {
        abQueue.clear()
        begin("") { Session(setup, bassSwap).also { it.startDrift() } }
    }

    fun startBassAb(setup: LabSetup) {
        abSetup = setup
        abQueue = ArrayDeque(listOf(false, true))
        nextAb()
    }

    private fun nextAb() {
        val setup = abSetup
        val swap = abQueue.removeFirstOrNull()
        if (setup == null || swap == null) {
            stop()
            mutableState.update { it.copy(message = "A/B done") }
        } else {
            val label = if (swap) "B: bass swap on" else "A: bass swap off"
            begin(label) { Session(setup, swap).also { it.startTransition() } }
        }
    }

    fun changeSpeed() {
        session?.speedTest()
    }

    fun stop() {
        abQueue.clear()
        release()
        mutableState.update { it.copy(run = "", reading = LabReading(), message = "Stopped") }
    }

    private fun release() {
        session?.release()
        session = null
    }

    private fun begin(
        run: String,
        create: () -> Session,
    ) {
        release()
        mutableState.value = LabState(run = run, message = "Starting")
        session = create()
    }

    private fun runOver() = if (abQueue.isEmpty()) stop() else nextAb()

    private inner class Session(
        private val setup: LabSetup,
        swap: Boolean,
    ) {
        private val config = this@TransitionLab.config
        private val bassPlayers = BassPlayers(config)
        private val attributes =
            AudioAttributes
                .Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build()
        private val first = bassPlayers.newPlayer(context)
        private val second = bassPlayers.newPlayer(context)
        private val engine =
            TwoPlayerCrossfadeEngine(
                scope,
                { second },
                attributes,
                config.copy(phaseLockEnabled = phaseLock),
                if (swap) bassPlayers else BassControlSource.None,
            )
        private val afterMs = AFTER_MS + easeBackMs()
        private val host = LabHost(first, plannedTransition())
        private val startedAt = System.nanoTime()
        private var job: Job? = null
        private var lastSpeed = 1f
        private var startError = Double.NaN
        private var maxAbs = 0.0
        private val firstPosition = LabPosition(first, SystemClock::elapsedRealtime)
        private val secondPosition = LabPosition(second, SystemClock::elapsedRealtime)
        private var measuringSince: Long? = null

        init {
            first.setAudioAttributes(attributes, true)
            second.setAudioAttributes(attributes, false)
        }

        fun startTransition() {
            val at = (setup.plan.switchPointMs - config.labLeadMs).coerceAtLeast(0)
            first.setMediaItem(item(setup.outgoing), at)
            first.prepare()
            first.playWhenReady = true
            engine.attach(host)
            engine.invalidate()
            job = scope.launch { sample() }
        }

        fun startDrift() {
            first.setMediaItem(item(setup.outgoing), setup.plan.switchPointMs)
            second.setMediaItem(item(setup.incoming), setup.plan.incomingStartMs)
            if (setup.plan.incomingSpeed != 1f) second.playbackParameters = PlaybackParameters(setup.plan.incomingSpeed)
            first.volume = DRIFT_VOLUME
            second.volume = DRIFT_VOLUME
            first.prepare()
            second.prepare()
            job = scope.launch { drift() }
        }

        fun speedTest() {
            val player = host.incomingOrNull() ?: return
            scope.launch {
                player.playbackParameters = PlaybackParameters(SPEED_TEST_SPEED)
                delay(SPEED_TEST_MS)
                if (scope.isActive && player.playbackParameters.speed == SPEED_TEST_SPEED) {
                    player.playbackParameters = PlaybackParameters.DEFAULT
                }
            }
        }

        fun release() {
            job?.cancel()
            engine.release()
            first.release()
            second.release()
        }

        private fun easeBackMs(): Long {
            val last = setup.plan.easeBack.lastOrNull() ?: return 0L
            return (last.atMs - setup.plan.incomingStartMs - setup.plan.incomingSpanMs).coerceAtLeast(0L) +
                EASE_MARGIN_MS
        }

        private fun plannedTransition() =
            PlannedTransition(
                incoming = item(setup.incoming),
                decision = CrossfadeDecision.Fade(setup.plan.overlapMs),
                outgoingDurationMs = setup.outgoing.durationMs,
                overlap = setup.plan,
                fallback = CrossfadeDecision.Fade(FALLBACK_FADE_MS),
            )

        private fun item(song: Song) = MediaItem.fromUri(song.contentUri.toUri())

        private suspend fun sample() {
            while (scope.isActive) {
                awaitReading()
                val over = host.finished && host.sinceFinishedMs() >= afterMs
                publish(reading())
                if (over) {
                    runOver()
                    return
                }
            }
        }

        private suspend fun awaitReading() {
            repeat((READING_MS / LOOK_MS).toInt()) {
                delay(LOOK_MS)
                firstPosition.look()
                secondPosition.look()
            }
        }

        private fun reading(): LabReading {
            val incoming = host.incomingOrNull()
            val retiring = host.retiring
            if (incoming == null || retiring == null) {
                return LabReading(LabPhase.WAITING, outgoingMs = firstPosition.estimateMs)
            }
            val inPos = secondPosition.estimateMs
            val speed = incoming.playbackParameters.speed
            val outPos = firstPosition.estimateMs
            return if (host.finished) {
                LabReading(LabPhase.AFTER, outgoingMs = -1, incomingMs = inPos, incomingSpeed = speed)
            } else {
                LabReading(LabPhase.OVERLAP, outPos, inPos, errorMs(speed.toDouble()), speed)
            }
        }

        private suspend fun drift() {
            while (scope.isActive && !(first.isReady() && second.isReady())) delay(READING_MS)
            first.playWhenReady = true
            second.playWhenReady = true
            val began = System.nanoTime()
            while (scope.isActive) {
                awaitReading()
                val outPos = firstPosition.estimateMs
                val inPos = secondPosition.estimateMs
                val speed = second.playbackParameters.speed
                publish(LabReading(LabPhase.DRIFT, outPos, inPos, errorMs(speed.toDouble()), speed))
                if (System.nanoTime() - began >= DRIFT_MS * NANOS_PER_MS) {
                    stop()
                    return
                }
            }
        }

        private fun publish(reading: LabReading) {
            val error = reading.phaseErrorMs
            if (!error.isNaN()) {
                if (startError.isNaN()) startError = error
                maxAbs = maxOf(maxAbs, abs(error))
            }
            val changed = reading.phase != LabPhase.WAITING && reading.incomingSpeed != lastSpeed
            val line =
                if (changed) listOf(speedLine(reading)) else emptyList()
            if (changed) lastSpeed = reading.incomingSpeed
            mutableState.update {
                it.copy(
                    reading = reading,
                    summary =
                        LabSummary(
                            startError,
                            if (error.isNaN()) it.summary.endErrorMs else error,
                            maxAbs,
                            engine.measuredStartLagMs,
                            maxOf(firstPosition.largestStepMs, secondPosition.largestStepMs),
                        ),
                    speedLog = it.speedLog + line,
                    message = "",
                )
            }
        }

        private fun speedLine(reading: LabReading) =
            "t=${(System.nanoTime() - startedAt) / NANOS_PER_MS} ms  speed $lastSpeed to ${reading.incomingSpeed}"

        private fun ExoPlayer.isReady() = playbackState == Player.STATE_READY

        private fun errorMs(incomingSpeed: Double): Double {
            val now = SystemClock.elapsedRealtime()
            val since = measuringSince ?: now.also { measuringSince = it }
            if (now - since < config.startLagLearnMs) return Double.NaN
            return BeatPhase.errorMs(
                setup.outgoingGrid,
                firstPosition.estimateMs.toDouble(),
                setup.incomingGrid,
                secondPosition.estimateMs.toDouble(),
                incomingSpeed,
            )
        }
    }

    private class LabHost(
        first: ExoPlayer,
        private val plan: PlannedTransition,
    ) : CrossfadeHost {
        private var active: ExoPlayer = first
        override val activePlayer: ExoPlayer get() = active
        var retiring: ExoPlayer? = null
            private set
        var finished = false
            private set
        private var finishedAt = 0L
        private var planned = false

        override suspend fun planNext(): PlannedTransition? = if (planned) null else plan.also { planned = true }

        override suspend fun fadeStarted(incoming: ExoPlayer) {
            retiring = active
            active = incoming
        }

        override suspend fun fadeFinished() {
            finished = true
            finishedAt = System.nanoTime()
        }

        fun incomingOrNull(): ExoPlayer? = if (retiring == null) null else active

        fun sinceFinishedMs(): Long = (System.nanoTime() - finishedAt) / NANOS_PER_MS
    }

    companion object {
        const val READING_MS = 100L
        private const val LOOK_MS = 10L

        const val AFTER_MS = 10_000L

        const val DRIFT_MS = 30_000L
        const val SPEED_TEST_MS = 4_000L
        const val SPEED_TEST_SPEED = 1.04f
        private const val DRIFT_VOLUME = 0.5f
        private const val EASE_MARGIN_MS = 2_000L
        private const val FALLBACK_FADE_MS = 4_000L
        private const val NANOS_PER_MS = 1_000_000L
    }
}
