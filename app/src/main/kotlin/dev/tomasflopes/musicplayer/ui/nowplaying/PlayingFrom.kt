package dev.tomasflopes.musicplayer.ui.nowplaying

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.log.PlaySource

/** The sources whose name never changes. */
private val FixedNames =
    mapOf(
        PlaySource.TOP100 to "Top 100",
        PlaySource.STATS to "Your top songs",
        PlaySource.DISCOVER to "Discover",
        PlaySource.REWIND to "Rewind",
        PlaySource.RECENTLY_ADDED to "Recently added",
        PlaySource.RADIO to "Radio",
        PlaySource.SEARCH to "Search",
        PlaySource.SONGS to "All songs",
        PlaySource.SHUFFLE_ALL to "All songs",
        PlaySource.QUEUE to "Your queue",
    )

/** What stands under "Playing from" for the queue entry's [source] (ADR 0162). */
internal fun playingFrom(
    source: PlaySource?,
    song: Song?,
    names: SourceNames,
): String =
    when (source) {
        PlaySource.MIX -> names.mix ?: "Mix"
        PlaySource.LANE -> names.lane ?: "Today's mix"
        PlaySource.PLAYLIST -> names.playlist ?: "Playlist"
        else -> FixedNames[source] ?: songsName(source, song)
    }

/** The artist, album or folder a queue came from is the playing song's own. */
private fun songsName(
    source: PlaySource?,
    song: Song?,
): String =
    when (source) {
        PlaySource.ARTIST, PlaySource.ARTIST_SHUFFLE -> song?.artistName ?: "Artist"
        PlaySource.ALBUM -> song?.albumTitle?.takeIf { it.isNotBlank() } ?: "Album"
        PlaySource.FOLDER -> song?.folderPath?.trimEnd('/')?.substringAfterLast('/') ?: "Folder"
        else -> "Your queue"
    }
