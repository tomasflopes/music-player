package dev.tomasflopes.musicplayer.core.artistimage.albumcover

import dev.tomasflopes.musicplayer.core.artistimage.TimeSource
import dev.tomasflopes.musicplayer.core.model.AlbumId
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

private const val DAY_MS = 24L * 60 * 60 * 1000
const val NONE_FOUND_TRUSTED_MS = 30 * DAY_MS
private const val ORPHAN_AGE_MS = 60_000L
private const val PARALLEL = 2
private const val FAILURES_BEFORE_GIVING_UP = 3
private const val SEARCH_LIMIT = 5
private const val SAVE_EVERY_MS = 5_000L

fun AlbumCover?.needsSearch(
    nowMs: Long,
    files: AlbumCoverFiles,
): Boolean =
    when (this?.kind) {
        null -> true
        AlbumCoverKind.NONE_FOUND -> nowMs - checkedAtMs >= NONE_FOUND_TRUSTED_MS
        AlbumCoverKind.FETCHED -> fileName == null || !files.exists(kind, fileName)
        AlbumCoverKind.CHOSEN, AlbumCoverKind.HIDDEN -> false
    }

enum class FetchResult { DONE, RETRY_LATER }

private enum class Attempt { STORED, SKIPPED, FAILED, QUOTA, NOT_ALLOWED }

class AlbumCoverFetcher(
    private val store: AlbumCoverStore,
    private val files: AlbumCoverFiles,
    private val client: DeezerAlbumClient,
    private val images: ImageDownloader,
    private val match: AlbumMatch,
    private val requests: AlbumCoverRequests,
    private val time: TimeSource,
) {
    private val lock = Mutex()
    private val unsaved = mutableMapOf<AlbumId, AlbumCover>()
    private var savedAtMs = 0L

    suspend fun run(): FetchResult {
        store.forgetDeparted()
        removeOrphans()
        val now = time.nowMs()
        val pending = Channel<CoverlessAlbum>(Channel.UNLIMITED)
        store.coverlessAlbums().filter { it.cover.needsSearch(now, files) }.forEach { pending.trySend(it) }
        pending.close()
        val stop = AtomicReference<FetchResult?>()
        val failures = AtomicInteger()
        savedAtMs = time.nowMs()
        try {
            fetchAll(pending, ArtistAlbums(client, requests, match), stop, failures)
        } finally {
            withContext(NonCancellable) { lock.withLock { saveNow() } }
        }
        return stop.get() ?: FetchResult.DONE
    }

    private suspend fun fetchAll(
        pending: Channel<CoverlessAlbum>,
        artists: ArtistAlbums,
        stop: AtomicReference<FetchResult?>,
        failures: AtomicInteger,
    ) {
        coroutineScope {
            repeat(PARALLEL) {
                launch {
                    for (album in pending) {
                        if (stop.get() != null) break
                        when (fetch(album, artists)) {
                            Attempt.NOT_ALLOWED, Attempt.QUOTA -> stop.set(FetchResult.RETRY_LATER)
                            Attempt.FAILED ->
                                if (failures.incrementAndGet() >= FAILURES_BEFORE_GIVING_UP) {
                                    stop.set(FetchResult.RETRY_LATER)
                                }
                            Attempt.STORED -> failures.set(0)
                            Attempt.SKIPPED -> Unit
                        }
                    }
                }
            }
        }
    }

    private suspend fun keepSoon(
        id: AlbumId,
        cover: AlbumCover,
    ) = lock.withLock {
        unsaved[id] = cover
        if (time.nowMs() - savedAtMs >= SAVE_EVERY_MS) saveNow()
    }

    private suspend fun saveNow() {
        savedAtMs = time.nowMs()
        if (unsaved.isEmpty()) return
        store.putUnlessChosen(unsaved.toMap()).forEach { rejected ->
            rejected.fileName?.let { files.delete(rejected.kind, it) }
        }
        unsaved.clear()
    }

    private suspend fun fetch(
        album: CoverlessAlbum,
        artists: ArtistAlbums,
    ): Attempt {
        val query = "${album.artists.firstOrNull().orEmpty()} ${album.title}".trim()
        val search = requests.ask(DeezerAlbumParser::parse) { client.searchAlbums(query, SEARCH_LIMIT) }
        val missed = search is DeezerAnswer.Hits && best(search.hits, album) == null
        return when (
            val answer =
                if (missed) {
                    album.artists.firstOrNull()?.let {
                        artists.of(
                            it,
                        )
                    } ?: search
                } else {
                    search
                }
        ) {
            is DeezerAnswer.Hits -> keep(album, best(answer.hits, album))
            DeezerAnswer.Failed -> Attempt.FAILED
            DeezerAnswer.QuotaExceeded -> Attempt.QUOTA
            DeezerAnswer.NotAllowed -> Attempt.NOT_ALLOWED
        }
    }

    private fun best(
        hits: List<DeezerAlbumHit>,
        album: CoverlessAlbum,
    ) = match.best(hits, album.artists, album.title)

    private suspend fun keep(
        album: CoverlessAlbum,
        hit: DeezerAlbumHit?,
    ): Attempt =
        when {
            hit == null -> {
                keepSoon(album.id, AlbumCover(AlbumCoverKind.NONE_FOUND, null, time.nowMs()))
                Attempt.STORED
            }
            !requests.mayRequest() -> Attempt.NOT_ALLOWED
            else -> images.download(hit.coverUrl)?.let { save(album.id, it) } ?: Attempt.FAILED
        }

    private suspend fun save(
        id: AlbumId,
        bytes: ByteArray,
    ): Attempt {
        val fileName = files.save(bytes, AlbumCoverKind.FETCHED) ?: return Attempt.SKIPPED
        keepSoon(id, AlbumCover(AlbumCoverKind.FETCHED, fileName, time.nowMs()))
        return Attempt.STORED
    }

    private suspend fun removeOrphans() {
        val used = store.all().mapNotNull { cover -> cover.fileName?.let { cover.kind to it } }.toSet()
        listOf(AlbumCoverKind.FETCHED, AlbumCoverKind.CHOSEN).forEach { kind ->
            files.olderThan(kind, ORPHAN_AGE_MS).filterNot { (kind to it) in used }.forEach { files.delete(kind, it) }
        }
    }
}
