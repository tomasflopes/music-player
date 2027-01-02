package dev.tomasflopes.musicplayer.core.model.log

enum class PlaySource(
    val wire: String,
) {
    SHUFFLE_ALL("shuffle_all"),
    ARTIST_SHUFFLE("artist_shuffle"),
    SEARCH("search"),
    ALBUM("album"),
    FOLDER("folder"),
    RECENTLY_ADDED("recently_added"),
    MIX("mix"),
    RADIO("radio"),
    DISCOVER("discover"),
    REWIND("rewind"),
    TOP100("top100"),
    PLAYLIST("playlist"),
    QUEUE("queue"),
    SONGS("songs"),
    ARTIST("artist"),
    LANE("lane"),
    ARTIST_MIX("artist_mix"),

    STATS("stats"),
    STYLE_MIX("style_mix"),
    ;

    fun withShuffle(on: Boolean): PlaySource =
        when (this) {
            ARTIST, ARTIST_SHUFFLE -> if (on) ARTIST_SHUFFLE else ARTIST
            SONGS, SHUFFLE_ALL -> if (on) SHUFFLE_ALL else SONGS
            SEARCH,
            ALBUM,
            FOLDER,
            RECENTLY_ADDED,
            MIX,
            RADIO,
            DISCOVER,
            REWIND,
            TOP100,
            PLAYLIST,
            QUEUE,
            LANE,
            ARTIST_MIX,
            STATS,
            STYLE_MIX,
            -> this
        }

    companion object {
        fun fromWire(wire: String): PlaySource = entries.first { it.wire == wire }
    }
}
