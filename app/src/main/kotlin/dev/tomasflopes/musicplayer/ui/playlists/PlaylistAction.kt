package dev.tomasflopes.musicplayer.ui.playlists

/** The entries of a playlist page's "More options" sheet, in order. */
internal enum class PlaylistAction(
    val label: String,
    private val needsSongs: Boolean = false,
) {
    PLAY_IN_ORDER("Play in order", needsSongs = true),
    ADD_SONGS("Add songs"),
    RENAME("Rename"),
    DELETE("Delete"),
    ;

    fun enabled(hasSongs: Boolean): Boolean = hasSongs || !needsSongs
}
