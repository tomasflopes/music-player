package dev.tomasflopes.musicplayer.playback

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.crossfade.CrossfadeDecision
import dev.tomasflopes.musicplayer.core.model.crossfade.CrossfadePolicy
import dev.tomasflopes.musicplayer.core.model.crossfade.CrossfadeSettings
import dev.tomasflopes.musicplayer.core.model.crossfade.Transition
import dev.tomasflopes.musicplayer.core.model.crossfade.TransitionCause
import dev.tomasflopes.musicplayer.core.model.crossfade.TransitionStyle
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.log.StartedBy
import dev.tomasflopes.musicplayer.core.model.ports.SongReader
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.queue.Steering
import dev.tomasflopes.musicplayer.core.model.transition.TransitionPlan
import dev.tomasflopes.musicplayer.core.model.transition.TransitionPlanner
import dev.tomasflopes.musicplayer.core.model.transition.TransitionProfileSource
import dev.tomasflopes.musicplayer.core.model.transition.TransitionTally
import dev.tomasflopes.musicplayer.playback.crossfade.CrossfadeEngine
import dev.tomasflopes.musicplayer.playback.crossfade.CrossfadeHost
import dev.tomasflopes.musicplayer.playback.crossfade.PlannedTransition
import dev.tomasflopes.musicplayer.playback.crossfade.SinglePlayerEngine
import dev.tomasflopes.musicplayer.playback.log.PlayEventRecorder
import dev.tomasflopes.musicplayer.playback.log.PlaybackLog
import dev.tomasflopes.musicplayer.playback.queue.PlayQueue
import dev.tomasflopes.musicplayer.playback.queue.QueueEntry
import dev.tomasflopes.musicplayer.playback.queue.QueueRestorer
import dev.tomasflopes.musicplayer.playback.queue.QueueSaving
import dev.tomasflopes.musicplayer.playback.queue.QueueStore
import dev.tomasflopes.musicplayer.playback.queue.QueueWindowSync
import dev.tomasflopes.musicplayer.playback.queue.RepeatMode
import dev.tomasflopes.musicplayer.playback.queue.SavedQueue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Suppress("TooManyFunctions") // one owner of the player, queue and lock
internal class PlaybackEngine(
    initialPlayer: ExoPlayer,
    private val queue: PlayQueue,
    private val songs: SongReader,
    private val mapper: MediaItemMapper,
    private val config: PlaybackConfig,
    private val scope: CoroutineScope,
    recorder: PlayEventRecorder,
    private val store: QueueStore,
    private val saving: QueueSaving,
    private val crossfade: CrossfadeEngine = SinglePlayerEngine,
    private val crossfadeSettings: () -> CrossfadeSettings = { CrossfadeSettings() },
    private val onPlayerChanged: (QueueAwarePlayer) -> Unit = {},
    private val planner: TransitionPlanner = TransitionPlanner(emptyList()),
    private val profiles: TransitionProfileSource = TransitionProfileSource { null },
    private val tally: TransitionTally? = null,
) : CrossfadeHost {
    private var player: ExoPlayer = initialPlayer
    private val cache = HashMap<SongId, Song>()
    private val mutex = Mutex()
    private var sync = QueueWindowSync(queue, ExoPlayerItems(initialPlayer, cache, mapper), config)

    private var lingering = false

    private var seeked = false

    private var fading = false
    private val log = PlaybackLog(recorder, queue, { cache[it]?.durationMs ?: 0L }, { player.isPlaying })
    private val playerEvents =
        PlaybackPlayerListener(
            serial = ::serial,
            onAutoAdvance = {
                log.completed()
                queue.advanceOnTrackEnd()
                prepareWindow()
                sync.onPlayerAdvanced()
                trackStarted(StartedBy.AUTO)
                queueChanged()
            },
            onRepeat = {
                log.completed()
                trackStarted(StartedBy.AUTO)
            },
            onEnded = {
                log.completed()
                if (lingering) libraryChanged()
                if (queue.repeatMode == RepeatMode.ALL && queue.size > 0) {
                    queue.advanceOnTrackEnd()
                    prepareWindow()
                    sync.fill()
                    player.play()
                    trackStarted(StartedBy.AUTO)
                    queueChanged()
                }
            },
            onError = {
                queue.current?.ref?.let { failed ->
                    log.stopped()
                    prepareWindow()
                    if (!sync.onItemFailed(failed)) {
                        player.stop()
                    } else {
                        player.prepare()
                        player.play()
                        trackStarted(StartedBy.AUTO)
                        queueChanged()
                    }
                }
            },
            onPlayingChanged = {
                log.playingChanged(it)
                crossfade.onPlayingChanged(it)
                ticker?.cancel()
                if (it) {
                    ticker =
                        scope.launch {
                            while (true) {
                                delay(config.positionSaveIntervalMs)
                                saving.saveNow()
                            }
                        }
                } else {
                    saving.saveNow()
                }
            },
        )

    private var ticker: Job? = null

    private val exposedPlayers = HashMap<ExoPlayer, QueueAwarePlayer>()

    val exposed: QueueAwarePlayer get() = exposedPlayers.getOrPut(player) { QueueAwarePlayer(player, queue, this) }

    override val activePlayer: ExoPlayer get() = player

    init {
        player.addListener(playerEvents)
        crossfade.attach(this)
    }

    override suspend fun planNext(): PlannedTransition? =
        mutex.withLock {
            prepareWindow()
            val outgoing =
                queue.current
                    ?.ref
                    ?.songId
                    ?.let(cache::get) ?: return@withLock null
            val next = queue.peekAdvance() ?: return@withLock null
            val incoming = cache[next.ref.songId] ?: return@withLock null
            val transition =
                Transition(
                    outgoing = outgoing,
                    incoming = incoming,
                    cause = if (seeked) TransitionCause.MANUAL_SEEK else TransitionCause.END_OF_SONG,
                    shuffled = queue.shuffled,
                    repeatOne = queue.repeatMode == RepeatMode.ONE,
                )
            plannedTransition(mapper.toMediaItem(next, incoming), transition)
        }

    private suspend fun plannedTransition(
        item: MediaItem,
        transition: Transition,
    ): PlannedTransition {
        val settings = crossfadeSettings()
        val phaseSix = CrossfadePolicy.decide(settings, transition)
        if (settings.style != TransitionStyle.DJ_MIX || phaseSix !is CrossfadeDecision.Fade) {
            if (settings.style == TransitionStyle.DJ_MIX) tally?.record(TransitionPlan.HardCut.technique)
            return PlannedTransition(item, phaseSix, transition.outgoing.durationMs)
        }
        val (outgoingProfile, incomingProfile) =
            profiles.pair(transition.outgoing.id.value, transition.incoming.id.value)
        val plan =
            withContext(Dispatchers.Default) { planner.plan(settings, transition, outgoingProfile, incomingProfile) }
        return when (plan) {
            is TransitionPlan.Overlap ->
                PlannedTransition(
                    item,
                    CrossfadeDecision.Fade(plan.overlapMs),
                    transition.outgoing.durationMs,
                    overlap = plan,
                    fallback = phaseSix,
                )
            is TransitionPlan.Fade ->
                PlannedTransition(item, CrossfadeDecision.Fade(plan.durationMs), transition.outgoing.durationMs)
            TransitionPlan.HardCut ->
                PlannedTransition(item, CrossfadeDecision.HardCut, transition.outgoing.durationMs)
        }
    }

    override suspend fun fadeStarted(incoming: ExoPlayer) =
        mutex.withLock {
            log.completed()
            queue.advanceOnTrackEnd()
            prepareWindow()
            player.removeListener(playerEvents)
            player = incoming
            incoming.addListener(playerEvents)
            sync = QueueWindowSync(queue, ExoPlayerItems(incoming, cache, mapper), config)
            queue.current?.ref?.let(sync::adopt)
            seeked = false
            log.startedDuringFade(StartedBy.AUTO)
            fading = true
            onPlayerChanged(exposed)
            saving.changed()
        }

    override suspend fun fadeFinished() = mutex.withLock { endFade() }

    fun userSeeked() {
        seeked = true
        replan()
    }

    fun crossfadeSettingsChanged() = replan()

    private fun trackStarted(startedBy: StartedBy) {
        seeked = false
        log.started(startedBy)
        if (lingering) libraryChanged()
    }

    private fun queueChanged() {
        saving.changed()
        replan()
    }

    private fun replan() {
        if (fading) endFade()
        crossfade.invalidate()
    }

    private fun endFade() {
        fading = false
        log.fadeEnded()
        if (lingering) libraryChanged()
    }

    fun play(request: PlayRequest) =
        serial {
            val randomStart = request.shuffle && !request.picked
            queue.replace(
                request.songs,
                request.startIndex,
                request.source,
                request.shuffle,
                randomStart,
                request.playlistId,
                request.seed,
            )
            prepareWindow()
            sync.onQueueReplaced()
            player.prepare()
            player.play()
            trackStarted(if (request.picked) StartedBy.PICKED else StartedBy.AUTO)
            exposed.notifyModes()
            queueChanged()
        }

    fun restore(): Job =
        scope.launch {
            mutex.withLock {
                val saved = if (queue.size == 0) QueueRestorer.load(store, songs) else null
                if (saved != null) {
                    queue.restore(saved.snapshot)
                    prepareWindow()
                    player.repeatMode =
                        if (queue.repeatMode == RepeatMode.ONE) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                    sync.fill()
                    player.prepare()
                    player.seekTo(saved.positionMs)
                    player.pause()
                    log.awaitFirstPlay()
                    exposed.notifyModes()
                    queueChanged()
                }
            }
        }

    fun libraryChanged() = serial { dropGoneSongs() }

    fun songsReloaded() = serial { showNewCovers() }

    fun playNext(refs: List<SongRef>) = serial { edit { queue.playNext(refs) } }

    fun addToQueue(refs: List<SongRef>) = serial { edit { queue.addToQueue(refs) } }

    fun appendBatch(
        refs: List<SongRef>,
        seed: RefillSeed,
        epoch: Int,
        source: PlaySource,
    ) = serial {
        val signal = queue.refillSignal()
        if (signal == null || signal.epoch != epoch || signal.seed != seed) return@serial
        val queued = signal.queued.toHashSet()
        val fresh = refs.distinct().filter { it !in queued }
        if (fresh.isEmpty()) return@serial
        edit { queue.append(fresh, source, seed) }
        exposed.notifyModes()
    }

    fun steer(
        refs: List<SongRef>,
        seed: RefillSeed,
        source: PlaySource,
        steering: Steering,
        epoch: Int,
    ) = serial {
        if (queue.epoch != epoch) return@serial
        edit { queue.replaceUpcoming(refs, source, seed, steering) }
        exposed.notifyModes()
    }

    fun undoSteer() =
        serial {
            if (!queue.canUndoSteer) return@serial
            edit { queue.undoReplaceUpcoming() }
            exposed.notifyModes()
        }

    fun jumpToUpcoming(index: Int) =
        serial {
            queue.jumpTo(queue.index + 1 + index) ?: return@serial
            prepareWindow()
            sync.fill()
            player.play()
            trackStarted(StartedBy.PICKED)
            queueChanged()
        }

    fun jumpToQueueIndex(
        index: Int,
        songId: SongId,
    ) = serial {
        if (queue.entryAt(index)?.ref?.songId != songId) return@serial
        queue.jumpTo(index) ?: return@serial
        prepareWindow()
        sync.fill()
        player.prepare()
        player.play()
        trackStarted(StartedBy.PICKED)
        exposed.notifyModes()
        queueChanged()
    }

    fun removeFromQueue(
        index: Int,
        songId: SongId,
    ) = serial {
        if (queue.entryAt(index)?.ref?.songId != songId) return@serial
        if (index != queue.index) {
            queue.remove(index)
            prepareWindow()
            sync.onQueueEdited()
        } else {
            val playing = player.playWhenReady
            log.stopped()
            queue.remove(index)
            prepareWindow()
            sync.fill()
            val hasNext = queue.size > 0 && index < queue.size
            if (playing && hasNext) {
                player.prepare()
                player.play()
                trackStarted(StartedBy.NAV)
            } else {
                player.pause()
                log.awaitFirstPlay()
            }
        }
        exposed.notifyModes()
        queueChanged()
    }

    fun moveInQueue(
        from: Int,
        to: Int,
        songId: SongId,
    ) = serial {
        if (queue.entryAt(from)?.ref?.songId != songId) return@serial
        val target = queue.moveTarget(from, to) ?: return@serial
        edit { queue.move(from, target) }
        exposed.notifyModes()
    }

    fun restoreToQueue(removed: RemovedQueueEntry) =
        serial {
            queue.insertAt(
                removed.index,
                QueueEntry(
                    removed.ref,
                    removed.source,
                    removed.manual,
                    removed.playlistId,
                    removed.seed,
                ),
            )
            prepareWindow()
            if (removed.wasCurrent) {
                queue.jumpTo(removed.index.coerceAtMost(queue.size - 1)) ?: return@serial
                sync.fill()
                player.prepare()
                player.seekTo(removed.positionMs)
                if (removed.wasPlaying) {
                    player.play()
                    trackStarted(StartedBy.NAV)
                } else {
                    player.pause()
                    log.awaitFirstPlay()
                }
            } else {
                sync.onQueueEdited()
            }
            exposed.notifyModes()
            queueChanged()
        }

    fun seekToWindow(
        windowIndex: Int,
        positionMs: Long,
    ) = serial {
        val delta = windowIndex - player.currentMediaItemIndex
        if (delta == 0) {
            userSeeked()
            if (positionMs == C.TIME_UNSET) {
                player.seekToDefaultPosition(windowIndex)
            } else {
                player.seekTo(windowIndex, positionMs)
            }
            return@serial
        }
        queue.jumpTo(queue.index + delta) ?: return@serial
        prepareWindow()
        sync.fill()
        if (positionMs > 0 && positionMs != C.TIME_UNSET) player.seekTo(positionMs)
        trackStarted(StartedBy.PICKED)
        queueChanged()
    }

    fun next() =
        serial {
            queue.next() ?: return@serial
            moveTo(forward = true)
        }

    fun previous() =
        serial {
            if (player.currentPosition > config.restartThresholdMs || queue.previous() == null) {
                restartCurrent()
                return@serial
            }
            moveTo(forward = false)
        }

    private fun restartCurrent() {
        player.seekTo(0)
        replan()
        log.restarted()
    }

    fun setShuffle(on: Boolean) =
        serial {
            edit { queue.setShuffled(on) }
            exposed.notifyModes()
        }

    fun setRepeat(mode: RepeatMode) =
        serial {
            queue.repeatMode = mode
            player.repeatMode = if (mode == RepeatMode.ONE) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            edit {}
            exposed.notifyModes()
        }

    fun hasNext() = queue.index < queue.size - 1 || (queue.repeatMode != RepeatMode.OFF && queue.size > 0)

    fun hasPrevious() = queue.index > 0 || (queue.repeatMode != RepeatMode.OFF && queue.size > 0)

    fun release() {
        ticker?.cancel()
        crossfade.release()
        log.stopped()
        saving.saveBlocking()
        player.removeListener(playerEvents)
    }

    private suspend fun edit(change: () -> Unit) {
        change()
        prepareWindow()
        sync.onQueueReordered()
        if (fading) saving.changed() else queueChanged()
    }

    private suspend fun moveTo(forward: Boolean) {
        prepareWindow()
        val neighbour = player.currentMediaItemIndex + if (forward) 1 else -1
        val wanted =
            queue.current
                ?.ref
                ?.songId
                ?.value
                ?.toString()
        if (neighbour in 0 until player.mediaItemCount && player.getMediaItemAt(neighbour).mediaId == wanted) {
            if (forward) player.seekToNextMediaItem() else player.seekToPreviousMediaItem()
            sync.onPlayerAdvanced()
        } else {
            sync.fill()
        }
        player.play()
        trackStarted(StartedBy.NAV)
        queueChanged()
    }

    private suspend fun prepareWindow() {
        while (true) {
            // One window further than the player holds: the sync cannot wait for the database.
            val window = queue.window(config.windowBehind, config.windowAhead * 2).map { it.ref }
            val missing = window.filter { it.songId !in cache }
            if (missing.isEmpty()) return
            songs.songsByIds(missing.map { it.songId }.distinct()).forEach { cache[it.id] = it }
            val gone = missing.filter { it.songId !in cache }
            if (gone.isEmpty()) return
            val entries = queue.snapshot().entries
            entries.indices
                .filter { entries[it].ref in gone }
                .asReversed()
                .forEach { queue.removeAt(it) }
            saving.changed()
        }
    }

    private suspend fun showNewCovers() {
        if (cache.isEmpty()) return
        val changed =
            songs
                .songsByIds(cache.keys.toList())
                .filter { fresh -> cache[fresh.id]?.let { it.coverShown() != fresh.coverShown() } == true }
                .associateBy { it.id }
        if (changed.isEmpty()) return
        cache.putAll(changed)
        for (index in 0 until player.mediaItemCount) {
            val item = player.getMediaItemAt(index)
            val song = mapper.songIdOf(item.mediaId)?.let(changed::get) ?: continue
            player.replaceMediaItem(index, mapper.withCoverOf(item, song))
        }
    }

    private fun Song.coverShown() = hasCover to keptCover

    private suspend fun dropGoneSongs() {
        val inLibrary = (if (queue.size == 0) null else libraryIds()) ?: return
        val before = queue.snapshot()
        val current = queue.current?.ref?.songId
        val audible = player.playWhenReady && player.playbackState != Player.STATE_ENDED
        lingering = audible && current != null && current !in inLibrary
        val keep = if (lingering && current != null) inLibrary + current else inLibrary
        queue.pruneSteerUndo(keep)
        if (before.entries.all { it.ref.songId in keep }) return
        val currentGone = current != null && current !in keep
        if (currentGone) {
            log.stopped()
            player.pause()
        }
        cache.keys.retainAll(keep)
        queue.prune(
            QueueRestorer.resolve(SavedQueue(before, 0L), keep)?.snapshot
                ?: before.copy(entries = emptyList(), originalOrder = emptyList(), index = -1),
        )
        prepareWindow()
        if (currentGone) {
            seeked = false
            sync.fill()
            log.awaitFirstPlay()
        } else {
            sync.onQueueEdited()
        }
        exposed.notifyModes()
        queueChanged()
    }

    private suspend fun libraryIds(): Set<SongId>? =
        runCatching { songs.allSongRefs() }.getOrNull()?.mapTo(HashSet()) { it.songId }?.ifEmpty { null }

    private fun serial(block: suspend () -> Unit) {
        scope.launch { mutex.withLock { block() } }
    }
}
