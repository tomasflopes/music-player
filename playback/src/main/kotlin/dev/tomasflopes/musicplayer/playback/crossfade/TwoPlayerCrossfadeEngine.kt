package dev.tomasflopes.musicplayer.playback.crossfade

import android.content.Context
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import dev.tomasflopes.musicplayer.core.model.crossfade.CrossfadeDecision
import dev.tomasflopes.musicplayer.core.model.transition.BassCurve
import dev.tomasflopes.musicplayer.core.model.transition.EqualPowerCurve
import dev.tomasflopes.musicplayer.core.model.transition.EqualPowerTail
import dev.tomasflopes.musicplayer.core.model.transition.GainCurve
import dev.tomasflopes.musicplayer.core.model.transition.PhaseLock
import dev.tomasflopes.musicplayer.core.model.transition.SpeedStep
import dev.tomasflopes.musicplayer.core.model.transition.TransitionConfig
import dev.tomasflopes.musicplayer.core.model.transition.TransitionPlan
import dev.tomasflopes.musicplayer.playback.bass.BassControlSource
import dev.tomasflopes.musicplayer.playback.bass.BassPlayers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil

@Suppress("TooManyFunctions") // one state machine over two players sharing fields
class TwoPlayerCrossfadeEngine(
    private val scope: CoroutineScope,
    private val secondary: () -> ExoPlayer,
    private val attributes: AudioAttributes,
    private val config: TransitionConfig = TransitionConfig(),
    private val bass: BassControlSource = BassControlSource.None,
    private val now: () -> Long = SystemClock::elapsedRealtime,
) : CrossfadeEngine {
    private class Fade(
        val retiring: ExoPlayer,
        val incoming: ExoPlayer,
        val durationMs: Long,
        val startOffsetMs: Long = 0,
        var curve: GainCurve = EqualPowerCurve,
        var handedOver: Boolean = false,
        val speed: Float = 1f,
        var lock: PhaseLock? = null,
        val easeBack: List<SpeedStep> = emptyList(),
        var stretched: Boolean = false,
        var bassCurve: BassCurve? = null,
        val onBeat: Boolean = false,
        var meter: StartLagMeter? = null,
    )

    private var host: CrossfadeHost? = null
    private var spare: ExoPlayer? = null
    private var fade: Fade? = null
    private var job: Job? = null
    private var easeJob: Job? = null
    private var easing: ExoPlayer? = null

    var measuredStartLagMs: Long? = null
        private set

    override fun attach(host: CrossfadeHost) {
        this.host = host
    }

    override fun invalidate() {
        cancelEase()
        abortFade()
        job?.cancel()
        spare?.let(::discard)
        job = scope.launch { watch() }
    }

    override fun onPlayingChanged(playing: Boolean) {
        if (!playing) cancelEase()
        val running = fade?.takeIf { it.handedOver } ?: return
        running.retiring.playWhenReady = playing
        if (!playing) {
            resetSpeed(running.retiring)
            resetSpeed(running.incoming)
            abandonMatch(running)
            running.meter = null
            running.stretched = false
            resetBass(running)
        }
    }

    override fun release() {
        cancelEase()
        abortFade()
        job?.cancel()
        spare?.let(::resetSpeed)
        spare?.release()
        spare = null
    }

    private suspend fun watch() {
        val host = host ?: return
        var again = true
        while (again) again = fadeNext(host)
    }

    private suspend fun fadeNext(host: CrossfadeHost): Boolean {
        val plan = host.planNext() ?: return false
        val overlap = plan.overlap
        val ran = overlap != null && waitAndOverlap(host, plan, overlap, sparePlayer())
        return ran || fadePhaseSix(host, if (overlap != null) plan.phaseSix() else plan)
    }

    private suspend fun fadePhaseSix(
        host: CrossfadeHost,
        plan: PlannedTransition,
    ): Boolean {
        val requested = (plan.decision as? CrossfadeDecision.Fade)?.durationMs
        return requested != null && waitAndFade(host, plan, requested, sparePlayer())
    }

    private fun sparePlayer(): ExoPlayer = spare ?: secondary().also(::configureSpare).also { spare = it }

    private suspend fun waitAndFade(
        host: CrossfadeHost,
        plan: PlannedTransition,
        requestedMs: Long,
        player: ExoPlayer,
    ): Boolean {
        var preloaded = false
        while (true) {
            delay(TICK_MS)
            val active = host.activePlayer
            val remaining = remainingMs(active, plan)
            if (!preloaded && remaining <= requestedMs + PRELOAD_LEAD_MS) {
                preload(player, plan)
                preloaded = true
            }
            if (!preloaded || remaining > requestedMs || !active.isPlaying) continue
            val fadeMs = minOf(requestedMs, remaining)
            if (fadeMs < MIN_FADE_MS || player.playbackState != Player.STATE_READY) return false
            runFade(host, Fade(active, player, fadeMs))
            return true
        }
    }

    private suspend fun waitAndOverlap(
        host: CrossfadeHost,
        plan: PlannedTransition,
        overlap: TransitionPlan.Overlap,
        player: ExoPlayer,
    ): Boolean {
        var preloaded = false
        var started: Boolean? = null
        var wait = TICK_MS
        val clock = PositionClock(now)
        val lagMs = startLagMs(overlap)
        while (started == null) {
            delay(wait)
            val active = host.activePlayer
            val speed = active.playbackParameters.speed
            val untilSwitch = overlap.switchPointMs - clock.look(active.currentPosition, speed, active.isPlaying)
            val late = untilSwitch < -LATE_START_MS
            val untilStart = untilSwitch - (lagMs * speed).toLong()
            if (!preloaded && untilSwitch <= overlap.overlapMs + config.preloadLeadMs) {
                if (late) {
                    started = false
                } else {
                    preload(player, plan, overlap.incomingStartMs)
                    preloaded = true
                }
            }
            val atStart = preloaded && untilStart <= 0 && active.isPlaying
            if (started == null && atStart) {
                started = !late && player.playbackState == Player.STATE_READY
                if (started) runFade(host, overlapFade(active, player, overlap))
            }
            wait = nextWaitMs(preloaded, untilStart, speed)
        }
        return started == true
    }

    private fun startLagMs(overlap: TransitionPlan.Overlap): Long =
        if (overlap.onBeat) measuredStartLagMs ?: config.startLagMs else 0L

    private fun nextWaitMs(
        preloaded: Boolean,
        untilStartMs: Long,
        speed: Float,
    ): Long = if (preloaded && untilStartMs in 1..TICK_MS) ceil(untilStartMs / speed).toLong() else TICK_MS

    private fun overlapFade(
        active: ExoPlayer,
        player: ExoPlayer,
        overlap: TransitionPlan.Overlap,
    ) = Fade(
        active,
        player,
        overlap.overlapMs,
        overlap.incomingStartMs,
        overlap.curve,
        speed = overlap.incomingSpeed,
        lock = phaseLockFor(overlap),
        easeBack = overlap.easeBack,
        stretched = overlap.incomingSpeed != 1f,
        bassCurve = overlap.bass,
        onBeat = overlap.onBeat,
    )

    private val TransitionPlan.Overlap.onBeat: Boolean get() = outgoingGrid != null && incomingGrid != null

    private fun phaseLockFor(overlap: TransitionPlan.Overlap): PhaseLock? {
        val outgoingGrid = overlap.outgoingGrid
        val incomingGrid = overlap.incomingGrid
        return if (config.phaseLockEnabled && outgoingGrid != null && incomingGrid != null) {
            PhaseLock(config, outgoingGrid, incomingGrid, overlap.incomingSpeed.toDouble())
        } else {
            null
        }
    }

    private suspend fun runFade(
        host: CrossfadeHost,
        running: Fade,
    ) {
        val outgoing = running.retiring
        val incoming = running.incoming
        cancelEase()
        fade = running
        incoming.volume = 0f
        running.bassCurve?.let { applyBass(running, it, 0f) }
        if (running.stretched) incoming.playbackParameters = PlaybackParameters(running.speed)
        if (running.onBeat) running.meter = StartLagMeter(now, config, running.startOffsetMs, running.speed)
        incoming.playWhenReady = true
        host.fadeStarted(incoming)
        running.handedOver = true
        // The outgoing player must not move on to the song the incoming one is already playing.
        outgoing.removeMediaItems(outgoing.currentMediaItemIndex + 1, outgoing.mediaItemCount)
        outgoing.setAudioAttributes(attributes, false)
        incoming.setAudioAttributes(attributes, true)
        ramp(running)
        finish(running)
        host.fadeFinished()
    }

    private suspend fun ramp(running: Fade) {
        var sinceLock = 0L
        while (true) {
            val progress = progressOf(running)
            running.incoming.volume = running.curve.incoming(progress)
            running.retiring.volume = running.curve.outgoing(progress)
            running.bassCurve?.let { applyBass(running, it, progress) }
            running.meter?.look(running.incoming)?.let { measuredStartLagMs = it }
            val outgoingState = running.retiring.playbackState
            val outgoingOver = outgoingState == Player.STATE_ENDED || outgoingState == Player.STATE_IDLE
            if (progress >= 1f || outgoingOver) return
            sinceLock += RAMP_TICK_MS
            if (sinceLock >= config.phaseLockTickMs) {
                sinceLock = 0L
                lockPhase(running)
            }
            delay(RAMP_TICK_MS)
        }
    }

    private fun applyBass(
        running: Fade,
        curve: BassCurve,
        progress: Float,
    ) {
        bass.of(running.incoming).setGainDb(curve.incomingDb(progress))
        bass.of(running.retiring).setGainDb(curve.outgoingDb(progress))
    }

    private fun resetBass(running: Fade) {
        running.bassCurve = null
        bass.of(running.incoming).bypass()
        bass.of(running.retiring).bypass()
    }

    private fun progressOf(running: Fade): Float =
        (running.incoming.currentPosition - running.startOffsetMs).toFloat() / (running.durationMs * running.speed)

    private fun lockPhase(running: Fade) {
        val lock = running.lock ?: return
        val current = running.incoming.playbackParameters.speed
        val action =
            lock.update(
                running.retiring.currentPosition.toDouble(),
                running.incoming.currentPosition.toDouble(),
                current.toDouble(),
            )
        when (action) {
            is PhaseLock.Action.Speed ->
                if (abs(action.value - current) >= MIN_SPEED_CHANGE) {
                    running.incoming.playbackParameters = PlaybackParameters(action.value)
                }
            PhaseLock.Action.Abandon -> abandonMatch(running)
        }
    }

    private fun abandonMatch(running: Fade) {
        val progress = progressOf(running).coerceIn(0f, 1f)
        running.curve = EqualPowerTail(progress, running.curve.incoming(progress), running.curve.outgoing(progress))
        running.lock = null
    }

    private fun finish(running: Fade) {
        running.incoming.volume = 1f
        bass.of(running.incoming).bypass()
        discard(running.retiring)
        spare = running.retiring
        fade = null
        if (running.stretched) startEase(running.incoming, running.easeBack) else resetSpeed(running.incoming)
    }

    private fun startEase(
        player: ExoPlayer,
        steps: List<SpeedStep>,
    ) {
        if (steps.isEmpty()) {
            resetSpeed(player)
            return
        }
        easing = player
        easeJob = scope.launch { ease(player, steps) }
    }

    private suspend fun ease(
        player: ExoPlayer,
        steps: List<SpeedStep>,
    ) {
        var next = 0
        while (next < steps.size) {
            delay(TICK_MS)
            val position = player.currentPosition
            var target: Float? = null
            while (next < steps.size && steps[next].atMs <= position) {
                target = steps[next].speed
                next++
            }
            if (target != null) setSpeed(player, target)
        }
        easing = null
    }

    private fun cancelEase() {
        easeJob?.cancel()
        easeJob = null
        easing?.let(::resetSpeed)
        easing = null
    }

    private fun setSpeed(
        player: ExoPlayer,
        speed: Float,
    ) {
        player.playbackParameters = if (speed == 1f) PlaybackParameters.DEFAULT else PlaybackParameters(speed)
    }

    private fun abortFade() {
        val running = fade ?: return
        fade = null
        if (running.handedOver) {
            running.incoming.volume = 1f
            resetSpeed(running.incoming)
            bass.of(running.incoming).bypass()
            discard(running.retiring)
            spare = running.retiring
        } else {
            discard(running.incoming)
            spare = running.incoming
        }
    }

    private fun preload(
        player: ExoPlayer,
        plan: PlannedTransition,
        startMs: Long = 0,
    ) {
        player.volume = 0f
        player.playWhenReady = false
        // Set before the first buffer: the incoming song must start cut.
        plan.overlap?.bass?.let { bass.of(player).setGainDb(it.incomingDb(0f)) } ?: bass.of(player).bypass()
        if (startMs > 0) player.setMediaItem(plan.incoming, startMs) else player.setMediaItem(plan.incoming)
        player.prepare()
    }

    private fun resetSpeed(player: ExoPlayer) {
        if (player.playbackParameters.speed != 1f) player.playbackParameters = PlaybackParameters.DEFAULT
    }

    private fun discard(player: ExoPlayer) {
        resetSpeed(player)
        bass.of(player).bypass()
        player.stop()
        player.clearMediaItems()
        player.volume = 0f
        player.playWhenReady = false
        player.setAudioAttributes(attributes, false)
    }

    private fun configureSpare(player: ExoPlayer) {
        // Only the session's player holds audio focus: a second holder would take it from the first.
        player.setAudioAttributes(attributes, false)
        player.setHandleAudioBecomingNoisy(true)
        player.setWakeMode(C.WAKE_MODE_LOCAL)
        player.volume = 0f
    }

    private fun remainingMs(
        active: ExoPlayer,
        plan: PlannedTransition,
    ): Long {
        val duration = active.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: plan.outgoingDurationMs
        return duration - active.currentPosition
    }

    companion object {
        const val TICK_MS = 50L

        const val RAMP_TICK_MS = 25L

        const val PRELOAD_LEAD_MS = 8_000L

        const val LATE_START_MS = 1_000L

        const val MIN_SPEED_CHANGE = 0.0005f

        const val MIN_FADE_MS = 500L

        val factory = engineFactory(build = { ExoPlayer.Builder(it).build() })

        @OptIn(UnstableApi::class)
        fun factory(players: BassPlayers): CrossfadeEngineFactory = engineFactory({ players.newPlayer(it) }, players)

        private fun engineFactory(
            build: (Context) -> ExoPlayer,
            bass: BassControlSource = BassControlSource.None,
        ) = CrossfadeEngineFactory { context: Context, scope: CoroutineScope ->
            val attributes =
                AudioAttributes
                    .Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build()
            TwoPlayerCrossfadeEngine(scope, { build(context) }, attributes, bass = bass)
        }
    }
}
