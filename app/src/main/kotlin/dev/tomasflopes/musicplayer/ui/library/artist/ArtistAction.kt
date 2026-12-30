package dev.tomasflopes.musicplayer.ui.library.artist

/** The entries of an artist page's "More options" sheet, in order. */
internal enum class ArtistAction(
    val label: String,
    private val needsSongs: Boolean = true,
) {
    PLAY_IN_ORDER("Play in order"),
    START_RADIO("Start radio"),
    ADD_TO_PLAYLIST("Add to playlist"),
    SAVE_AS_PLAYLIST("Save as playlist"),
    CHANGE_PHOTO("Change photo", needsSongs = false),
    ;

    fun enabled(hasSongs: Boolean): Boolean = hasSongs || !needsSongs
}
