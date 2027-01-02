package dev.tomasflopes.musicplayer.core.artistimage.albumtrack

import dev.tomasflopes.musicplayer.core.artistimage.ArtistNameMatcher
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.DeezerTrack
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.joined
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.oneTypoApart
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.sameParts
import dev.tomasflopes.musicplayer.core.artistimage.albumcover.unbracketed
import kotlin.math.abs

private val GUESTS = Regex("""\b(feat|ft|featuring)\b.*""", RegexOption.IGNORE_CASE)
private val VERSION_WORDS = Regex("remix(ed)?|live|acoustic|instrumental|skit")
private val PART_NUMBER = Regex("""\b(?:part|pt)\b\.?\s*(\d+|[ivx]+)\b|[(\[]\s*(\d{1,2}|[ivx]+)\s*[)\]]""")
private const val MS_PER_SEC = 1_000L

class TrackMatch(
    private val matcher: ArtistNameMatcher,
    private val forms: (String) -> Set<String>,
) {
    private val stages: List<(String, String) -> Boolean> =
        listOf(
            { ours, theirs -> matcher.matches(ours, theirs) },
            { ours, theirs -> matcher.matches(bare(ours), bare(theirs)) },
            { ours, theirs -> anyForm(ours, theirs) { a, b -> a.joined() == b.joined() } },
            { ours, theirs ->
                anyForm(ours, theirs) { a, b -> sameParts(a, b) && oneTypoApart(a.joined(), b.joined()) }
            },
        )

    fun sameTitle(
        ours: String,
        theirs: String,
    ): Boolean = versionMarks(ours) == versionMarks(theirs) && stages.any { it(ours, theirs) }

    fun match(
        songs: List<AlbumSong>,
        tracks: List<DeezerTrack>,
    ): List<SongNumber> {
        val left = songs.toMutableList()
        val free = tracks.toMutableList()
        val numbers = mutableListOf<SongNumber>()
        for (same in stages) {
            left
                .flatMap { song -> free.filter { matches(song, it, same) }.map { song to it } }
                .sortedBy { (song, track) -> abs(song.durationMs - track.durationSec * MS_PER_SEC) }
                .forEach { (song, track) ->
                    if (song in left && free.any { it === track }) {
                        left.remove(song)
                        free.removeAt(free.indexOfFirst { it === track })
                        numbers += SongNumber(song.id, track.number, track.disc)
                    }
                }
        }
        return numbers
    }

    private fun matches(
        song: AlbumSong,
        track: DeezerTrack,
        same: (String, String) -> Boolean,
    ): Boolean =
        versionMarks(song.title) == versionMarks(track.title) &&
            (same(song.title, track.title) || same(song.title, track.shortTitle))

    private fun anyForm(
        ours: String,
        theirs: String,
        same: (String, String) -> Boolean,
    ): Boolean {
        val others = forms(bare(theirs).replace('$', 's'))
        return forms(bare(ours).replace('$', 's')).any { a -> others.any { b -> same(a, b) } }
    }

    private fun bare(title: String): String {
        val unbracketed = title.unbracketed()
        return unbracketed.replace(GUESTS, "").ifBlank { unbracketed }.ifBlank { title }
    }

    private fun versionMarks(title: String): List<String> {
        val lower = title.lowercase()
        val words = lower.split(Regex("[^\\p{L}]+")).filter(VERSION_WORDS::matches).map { it.removeSuffix("ed") }
        val parts = PART_NUMBER.findAll(lower).map { it.groupValues[1].ifEmpty { it.groupValues[2] } }
        return (words + parts).sorted()
    }
}
