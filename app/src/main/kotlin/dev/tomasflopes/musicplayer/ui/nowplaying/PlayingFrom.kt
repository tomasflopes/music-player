package dev.tomasflopes.musicplayer.ui.nowplaying

import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.log.PlaySource

@Suppress("CyclomaticComplexMethod") // one arm per play source, so a new one does not compile without a name
internal fun playingFrom(
    source: PlaySource?,
    song: Song?,
    names: SourceNames,
): String =
    when (source) {
        PlaySource.MIX -> names.mix ?: "Mix"
        PlaySource.LANE, PlaySource.STYLE_MIX -> names.lane ?: "Today's mix"
        PlaySource.ARTIST_MIX -> names.mixArtist?.let { "$it and similar" } ?: "Artist mix"
        PlaySource.PLAYLIST -> names.playlist ?: "Playlist"
        PlaySource.ARTIST, PlaySource.ARTIST_SHUFFLE -> song?.artistName ?: "Artist"
        PlaySource.ALBUM -> song?.albumTitle?.takeIf { it.isNotBlank() } ?: "Album"
        PlaySource.FOLDER -> song?.folderPath?.trimEnd('/')?.substringAfterLast('/') ?: "Folder"
        PlaySource.TOP100 -> "Top 100"
        PlaySource.STATS -> "Your top songs"
        PlaySource.DISCOVER -> "Discover"
        PlaySource.REWIND -> "Rewind"
        PlaySource.RECENTLY_ADDED -> "Recently added"
        PlaySource.RADIO -> "Radio"
        PlaySource.SEARCH -> "Search"
        PlaySource.SONGS, PlaySource.SHUFFLE_ALL -> "All songs"
        PlaySource.QUEUE, null -> "Your queue"
    }
