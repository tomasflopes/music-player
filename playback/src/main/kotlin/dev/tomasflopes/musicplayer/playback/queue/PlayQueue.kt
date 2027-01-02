package dev.tomasflopes.musicplayer.playback.queue

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.SongRef
import dev.tomasflopes.musicplayer.core.model.log.PlaySource
import dev.tomasflopes.musicplayer.core.model.queue.RefillSeed
import dev.tomasflopes.musicplayer.core.model.queue.Steering
import dev.tomasflopes.musicplayer.core.taste.shuffle.ShuffleStrategy
import dev.tomasflopes.musicplayer.playback.QueueContent
import dev.tomasflopes.musicplayer.playback.RefillSignal
import kotlin.random.Random

@Suppress("TooManyFunctions") // every queue operation shares the entries and index
class PlayQueue(
    strategy: ShuffleStrategy,
    random: Random,
    artistShuffle: ShuffleStrategy = strategy,
    recentlyAdded: ShuffleStrategy = strategy,
) {
    private val ordering = QueueOrdering(strategy, random, artistShuffle, recentlyAdded)
    private val entries = mutableListOf<QueueEntry>()
    private var originalOrder: List<SongRef> = emptyList()
    private var currentIndex = -1

    val current: QueueEntry? get() = entries.getOrNull(currentIndex)
    val index: Int get() = currentIndex
    val size: Int get() = entries.size

    var shuffled: Boolean = false
        private set

    var repeatMode: RepeatMode = RepeatMode.OFF

    var epoch: Int = 0
        private set

    var steering: Steering? = null
        private set

    private var steerUndo: SteerUndo? = null

    val canUndoSteer: Boolean get() = steerUndo != null

    fun replace(
        songs: List<SongRef>,
        startIndex: Int,
        source: PlaySource,
        shuffled: Boolean,
        randomStart: Boolean = false,
        playlistId: Long? = null,
        seed: RefillSeed? = null,
    ) {
        epoch++
        forgetSteering()
        val pendingManual = upcomingManual()
        this.shuffled = shuffled
        originalOrder = songs
        val label = source.withShuffle(shuffled)
        entries.clear()
        val manualAhead = pendingManual.map { it.ref }
        val order = ordering.initial(songs, startIndex, source, shuffled, randomStart, manualAhead)
        val kept = seed?.keptOnEntry()
        entries += order.map { QueueEntry(it, label, manual = false, playlistId, kept) }
        currentIndex =
            when {
                entries.isEmpty() -> -1
                shuffled -> 0
                else -> startIndex.coerceIn(0, entries.lastIndex)
            }
        entries.addAll(currentIndex + 1, pendingManual)
    }

    fun setShuffled(on: Boolean) {
        if (on == shuffled) return
        shuffled = on
        val currentEntry = current
        val played = entries.take(maxOf(currentIndex, 0))
        val manual = upcoming().filter { it.manual }
        val rebuilt = ArrayList<QueueEntry>(entries.size)
        if (on || currentEntry == null || currentEntry.manual) {
            rebuilt += played
            currentEntry?.let { rebuilt += it }
            rebuilt += manual
            val automatic = upcoming().filter { !it.manual }
            rebuilt +=
                if (on) {
                    ordering.reorder(automatic, rebuilt.map { it.ref })
                } else {
                    ordering.restoreOriginal(automatic, originalOrder)
                }
            currentIndex = if (currentEntry == null) -1 else played.size
        } else {
            val restored = ordering.restoreOriginal(entries, originalOrder)
            val position = restored.indexOf(currentEntry)
            rebuilt += restored.take(position + 1)
            rebuilt += manual
            rebuilt += restored.drop(position + 1)
            currentIndex = position
        }
        entries.clear()
        entries += ordering.relabel(rebuilt, on)
    }

    fun playNext(songs: List<SongRef>) {
        entries.addAll(currentIndex + 1, songs.map(::manualEntry))
    }

    fun addToQueue(songs: List<SongRef>) {
        entries.addAll(currentIndex + 1 + upcomingManual().size, songs.map(::manualEntry))
    }

    fun append(
        songs: List<SongRef>,
        source: PlaySource,
        seed: RefillSeed,
    ) {
        entries += seededEntries(songs, source, seed)
        originalOrder = originalOrder.movedToEnd(songs)
    }

    private fun List<SongRef>.movedToEnd(songs: List<SongRef>): List<SongRef> {
        val added = songs.toHashSet()
        return filter { it !in added } + songs
    }

    private fun seededEntries(
        songs: List<SongRef>,
        source: PlaySource,
        seed: RefillSeed,
    ): List<QueueEntry> {
        val label = source.withShuffle(shuffled)
        val kept = seed.keptOnEntry()
        return songs.map { QueueEntry(it, label, manual = false, seed = kept) }
    }

    fun refillSignal(): RefillSignal? {
        val seed = refillSeed() ?: return null
        return RefillSignal(
            seed = seed,
            nonManualAhead = upcoming().count { !it.manual },
            queued = entries.map { it.ref },
            lastArtists = entries.takeLast(LAST_ARTISTS).map { it.ref.mainArtistId },
            epoch = epoch,
            steering = steering,
        )
    }

    fun steerSignal(): RefillSignal? {
        val playing = current ?: return null
        val kept = keptBySteering()
        return RefillSignal(
            seed =
                entries.lastOrNull { !it.manual }?.seed
                    ?: RefillSeed.Song(playing.ref.songId.value),
            nonManualAhead = 0,
            queued = kept.map { it.ref },
            lastArtists = kept.takeLast(LAST_ARTISTS).map { it.ref.mainArtistId },
            epoch = epoch,
            steering = steering,
            current = playing.ref.songId,
        )
    }

    fun replaceUpcoming(
        songs: List<SongRef>,
        source: PlaySource,
        seed: RefillSeed,
        steering: Steering,
    ): Boolean {
        val kept = keptBySteering()
        val staying = kept.mapTo(HashSet()) { it.ref }
        val fresh = songs.distinct().filter { it !in staying }
        if (current == null || fresh.isEmpty()) return false
        val dropped = upcoming().filter { !it.manual }
        steerUndo = SteerUndo(entries.toList(), originalOrder, shuffled, this.steering)
        entries.clear()
        entries += kept + seededEntries(fresh, source, seed)
        originalOrder = originalOrder.withoutOneEach(dropped.map { it.ref }) { it }.movedToEnd(fresh)
        this.steering = steering
        epoch++
        return true
    }

    fun undoReplaceUpcoming(): Boolean {
        val saved = steerUndo ?: return false
        steerUndo = null
        val history = entries.take(currentIndex + 1)
        val manual = upcoming().filter { it.manual }
        val played = history.filter { !it.manual }.map { it.ref }
        val returning = saved.entries.filter { !it.manual }.withoutOneEach(played) { it.ref }
        val tail =
            when {
                shuffled == saved.shuffled -> returning
                shuffled -> ordering.reorder(returning, (history + manual).map { it.ref })
                else -> returning.sortedBy { saved.originalOrder.indexOf(it.ref) }
            }
        originalOrder = restoredOrder(saved.originalOrder, played, returning.map { it.ref })
        entries.clear()
        entries += history + manual + ordering.relabel(tail, shuffled)
        steering = saved.steering
        epoch++
        return true
    }

    private fun restoredOrder(
        saved: List<SongRef>,
        played: List<SongRef>,
        returning: List<SongRef>,
    ): List<SongRef> {
        val steered = played.withoutOneEach(saved) { it }
        val back = returning.toHashSet()
        val at = saved.indexOfFirst { it in back }.takeIf { it >= 0 } ?: saved.size
        return saved.take(at) + steered + saved.drop(at)
    }

    fun pruneSteerUndo(inLibrary: Set<SongId>) {
        steerUndo =
            steerUndo?.let { saved ->
                SteerUndo(
                    saved.entries.filter { it.ref.songId in inLibrary },
                    saved.originalOrder.filter { it.songId in inLibrary },
                    saved.shuffled,
                    saved.steering,
                )
            }
    }

    private fun keptBySteering(): List<QueueEntry> = entries.take(currentIndex + 1) + upcoming().filter { it.manual }

    private fun forgetSteering() {
        steering = null
        steerUndo = null
    }

    private fun refillSeed(): RefillSeed? {
        val last = entries.lastOrNull { !it.manual }
        return when {
            last == null || repeatMode != RepeatMode.OFF -> null
            last.seed != null -> last.seed
            last.source.refillsAsDiscover() -> RefillSeed.Discover
            shuffled -> RefillSeed.Shuffle
            else -> null
        }
    }

    fun next(): QueueEntry? = step(forward = true, wraps = repeatMode != RepeatMode.OFF)

    fun advanceOnTrackEnd(): QueueEntry? =
        if (repeatMode == RepeatMode.ONE) current else step(forward = true, wraps = repeatMode == RepeatMode.ALL)

    fun peekAdvance(): QueueEntry? =
        when {
            entries.isEmpty() -> null
            repeatMode == RepeatMode.ONE -> current
            currentIndex + 1 in entries.indices -> entries[currentIndex + 1]
            repeatMode == RepeatMode.ALL && !shuffled -> entries.first()
            else -> null
        }

    fun previous(): QueueEntry? = step(forward = false, wraps = repeatMode != RepeatMode.OFF)

    fun jumpTo(index: Int): QueueEntry? {
        if (index !in entries.indices) return null
        currentIndex = index
        return current
    }

    fun window(
        behind: Int,
        ahead: Int,
    ): List<QueueEntry> {
        if (entries.isEmpty()) return emptyList()
        val from = (currentIndex - behind).coerceAtLeast(0)
        val to = (currentIndex + ahead).coerceAtMost(entries.lastIndex)
        val missing = currentIndex + ahead - entries.lastIndex
        val wrapped =
            if (repeatMode == RepeatMode.ALL &&
                missing > 0
            ) {
                entries.take(minOf(missing, from))
            } else {
                emptyList()
            }
        return entries.subList(from, to + 1).toList() + wrapped
    }

    fun removeAt(index: Int) {
        if (index !in entries.indices || index == currentIndex) return
        entries.removeAt(index)
        if (index < currentIndex) currentIndex--
    }

    fun entryAt(index: Int): QueueEntry? = entries.getOrNull(index)

    fun moveTarget(
        from: Int,
        to: Int,
    ): Int? {
        if (from <= currentIndex || from !in entries.indices) return null
        val manual = entries[from].manual
        var low = from
        while (low - 1 > currentIndex && entries[low - 1].manual == manual) low--
        var high = from
        while (high + 1 <= entries.lastIndex && entries[high + 1].manual == manual) high++
        return to.coerceIn(low, high).takeIf { it != from }
    }

    fun move(
        from: Int,
        to: Int,
    ): Boolean {
        val target = moveTarget(from, to) ?: return false
        val manual = entries[from].manual
        val before = if (manual) emptyList() else upcoming().filter { !it.manual }.map { it.ref }
        entries.add(target, entries.removeAt(from))
        if (!manual) reassignOriginalSlots(before, upcoming().filter { !it.manual }.map { it.ref })
        return true
    }

    private fun reassignOriginalSlots(
        before: List<SongRef>,
        after: List<SongRef>,
    ) {
        val moved = before.toHashSet()
        val slots = originalOrder.indices.filter { originalOrder[it] in moved }
        if (slots.size != after.size) return
        val rewritten = originalOrder.toMutableList()
        slots.zip(after).forEach { (slot, ref) -> rewritten[slot] = ref }
        originalOrder = rewritten
    }

    fun remove(index: Int): QueueEntry? {
        val entry = entries.getOrNull(index) ?: return null
        steerUndo = null
        entries.removeAt(index)
        when {
            index < currentIndex -> currentIndex--
            index == currentIndex -> currentIndex = if (entries.isEmpty()) -1 else minOf(index, entries.lastIndex)
        }
        return entry
    }

    fun insertAt(
        index: Int,
        entry: QueueEntry,
    ) {
        val at = index.coerceIn(0, entries.size)
        entries.add(at, entry)
        if (currentIndex >= 0 && at <= currentIndex) currentIndex++
    }

    fun indexedWindow(
        behind: Int,
        ahead: Int,
    ): List<Pair<Int, QueueEntry>> {
        val start = (currentIndex - behind).coerceAtLeast(0)
        return window(behind, ahead).mapIndexed { i, entry ->
            (if (start + i < entries.size) start + i else -1) to entry
        }
    }

    fun content(): QueueContent {
        val tail = entries.drop(maxOf(currentIndex, 0))
        return QueueContent(tail.map { it.ref.songId }, tail.filter { !it.manual }.map { it.source }.toSet())
    }

    fun snapshot() = QueueSnapshot(entries.toList(), originalOrder, currentIndex, shuffled, repeatMode)

    fun restore(snapshot: QueueSnapshot) {
        apply(snapshot)
        forgetSteering()
        epoch++
    }

    fun prune(snapshot: QueueSnapshot) = apply(snapshot)

    private fun apply(snapshot: QueueSnapshot) {
        entries.clear()
        entries += snapshot.entries
        originalOrder = snapshot.originalOrder
        currentIndex = snapshot.index.coerceIn(-1, entries.lastIndex)
        shuffled = snapshot.shuffled
        repeatMode = snapshot.repeatMode
    }

    private fun manualEntry(ref: SongRef) = QueueEntry(ref, PlaySource.QUEUE, manual = true)

    private fun step(
        forward: Boolean,
        wraps: Boolean,
    ): QueueEntry? {
        if (entries.isEmpty()) return null
        val target = currentIndex + if (forward) 1 else -1
        return when {
            target in entries.indices -> jumpTo(target)
            !wraps -> null
            forward -> wrapToStart()
            else -> jumpTo(entries.lastIndex)
        }
    }

    private fun wrapToStart(): QueueEntry? {
        if (shuffled) {
            val reordered = ordering.reorder(entries.filter { !it.manual }, entries.map { it.ref })
            entries.clear()
            entries += reordered
        }
        return jumpTo(0)
    }

    private fun upcoming(): List<QueueEntry> = entries.subList(currentIndex + 1, entries.size)

    private fun upcomingManual(): List<QueueEntry> = upcoming().takeWhile { it.manual }

    private class SteerUndo(
        val entries: List<QueueEntry>,
        val originalOrder: List<SongRef>,
        val shuffled: Boolean,
        val steering: Steering?,
    )

    private fun <T> List<T>.withoutOneEach(
        gone: List<SongRef>,
        refOf: (T) -> SongRef,
    ): List<T> {
        val left = gone.groupingBy { it }.eachCount().toMutableMap()
        return filter { item ->
            val ref = refOf(item)
            val count = left[ref] ?: 0
            if (count > 0) left[ref] = count - 1
            count == 0
        }
    }

    private companion object {
        const val LAST_ARTISTS = 4
    }
}

private fun PlaySource.refillsAsDiscover(): Boolean =
    when (this) {
        PlaySource.DISCOVER -> true
        PlaySource.SHUFFLE_ALL,
        PlaySource.ARTIST_SHUFFLE,
        PlaySource.SEARCH,
        PlaySource.ALBUM,
        PlaySource.FOLDER,
        PlaySource.RECENTLY_ADDED,
        PlaySource.MIX,
        PlaySource.RADIO,
        PlaySource.REWIND,
        PlaySource.TOP100,
        PlaySource.PLAYLIST,
        PlaySource.QUEUE,
        PlaySource.SONGS,
        PlaySource.ARTIST,
        PlaySource.LANE,
        PlaySource.ARTIST_MIX,
        PlaySource.STATS,
        PlaySource.STYLE_MIX,
        -> false
    }
