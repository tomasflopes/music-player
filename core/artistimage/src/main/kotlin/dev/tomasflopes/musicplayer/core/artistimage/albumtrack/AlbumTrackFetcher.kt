package dev.tomasflopes.musicplayer.core.artistimage.albumtrack

import dev.tomasflopes.musicplayer.core.artistimage.TimeSource
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumCoverRequests
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumFinder
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.AlbumMatch
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.DeezerAlbumClient
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.DeezerAlbumHit
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.DeezerAlbumParser
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.DeezerAnswer
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.DeezerTrack
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.FetchResult
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.NONE_FOUND_TRUSTED_MS
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.security.MessageDigest

private const val EDITIONS = 3
private const val PAGE = 200
private const val MIN_MATCHES = 2
private const val FAILURES_BEFORE_GIVING_UP = 3
private const val SAVE_EVERY_MS = 5_000L

fun trackSignature(songs: List<AlbumSong>): String =
    MessageDigest
        .getInstance("SHA-256")
        .digest(songs.sortedBy { it.id.value }.joinToString("\n") { "${it.id.value}:${it.title}" }.toByteArray())
        .joinToString("") { "%02x".format(it) }

fun UnnumberedAlbum.needsSearch(nowMs: Long): Boolean =
    lookup == null ||
        lookup.signature != trackSignature(songs) ||
        lookup.found &&
        !lookup.tracksKnown ||
        !lookup.found &&
        nowMs - lookup.checkedAtMs >= NONE_FOUND_TRUSTED_MS

class AlbumTrackFetcher(
    private val store: AlbumTrackStore,
    private val client: DeezerAlbumClient,
    private val match: AlbumMatch,
    private val songs: TrackMatch,
    private val requests: AlbumCoverRequests,
    private val time: TimeSource,
) {
    suspend fun run(): FetchResult {
        store.forgetDeparted()
        val now = time.nowMs()
        val finder = AlbumFinder(client, requests, match)
        val unsaved = mutableListOf<AlbumTracks>()
        var savedAtMs = now
        var failures = 0
        var result = FetchResult.DONE
        try {
            for (album in store.unnumberedAlbums().filter { it.needsSearch(now) }) {
                when (val answer = look(album, finder)) {
                    is DeezerAnswer.Hits -> {
                        unsaved += answer.hits
                        failures = 0
                    }
                    DeezerAnswer.Failed ->
                        if (++failures >= FAILURES_BEFORE_GIVING_UP) result = FetchResult.RETRY_LATER
                    DeezerAnswer.QuotaExceeded, DeezerAnswer.NotAllowed -> result = FetchResult.RETRY_LATER
                }
                if (result == FetchResult.RETRY_LATER) break
                if (time.nowMs() - savedAtMs >= SAVE_EVERY_MS) {
                    save(unsaved)
                    savedAtMs = time.nowMs()
                }
            }
        } finally {
            withContext(NonCancellable) { save(unsaved) }
        }
        return result
    }

    private suspend fun save(unsaved: MutableList<AlbumTracks>) {
        if (unsaved.isEmpty()) return
        store.keep(unsaved.toList())
        unsaved.clear()
    }

    private suspend fun look(
        album: UnnumberedAlbum,
        finder: AlbumFinder,
    ): DeezerAnswer<AlbumTracks> =
        when (val found = finder.find(album.artists, album.title)) {
            is DeezerAnswer.Hits -> pick(album, found.hits.distinctBy { it.id }.take(EDITIONS))
            is DeezerAnswer.NoHits -> found
        }

    private suspend fun pick(
        album: UnnumberedAlbum,
        editions: List<DeezerAlbumHit>,
    ): DeezerAnswer<AlbumTracks> {
        var best = emptyList<SongNumber>()
        var bestTracks = emptyList<DeezerTrack>()
        var refused: DeezerAnswer.NoHits? = null
        for (edition in editions) {
            when (val tracks = tracksOf(edition.id)) {
                is DeezerAnswer.Hits -> {
                    val matched = songs.match(album.songs, tracks.hits)
                    val closer = matched.size == best.size && tracks.hits.size < bestTracks.size
                    if (matched.size > best.size || closer) {
                        best = matched
                        bestTracks = tracks.hits
                    }
                }
                is DeezerAnswer.NoHits -> refused = tracks
            }
            if (refused != null) break
        }
        val accepted = best.size >= MIN_MATCHES && best.size * 2 >= album.songs.size
        val lookup = TrackLookup(accepted, time.nowMs(), trackSignature(album.songs), tracksKnown = true)
        val tracks =
            if (accepted) {
                AlbumTracks(album.id, lookup, best, missing(bestTracks, best))
            } else {
                AlbumTracks(album.id, lookup, emptyList())
            }
        return refused ?: DeezerAnswer.Hits(listOf(tracks))
    }

    private fun missing(
        tracks: List<DeezerTrack>,
        matched: List<SongNumber>,
    ): List<MissingTrack> {
        val taken = matched.map { it.disc to it.number }.toSet()
        return tracks
            .filter { it.id != 0L && (it.disc to it.number) !in taken }
            .distinctBy { it.id }
            .map { MissingTrack(it.id, it.title, it.artist, it.number, it.disc, it.durationSec) }
    }

    private suspend fun tracksOf(albumId: Long): DeezerAnswer<DeezerTrack> {
        val tracks = mutableListOf<DeezerTrack>()
        do {
            val page =
                requests.ask(DeezerAlbumParser::parseTracks) { client.albumTracks(albumId, PAGE, tracks.size) }
            when (page) {
                is DeezerAnswer.Hits -> tracks += page.hits
                is DeezerAnswer.NoHits -> return page
            }
        } while (page.more && page.hits.isNotEmpty())
        return DeezerAnswer.Hits(tracks)
    }
}
