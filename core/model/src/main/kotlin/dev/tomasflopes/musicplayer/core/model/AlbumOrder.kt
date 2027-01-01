package dev.tomasflopes.musicplayer.core.model

private const val DEFAULT_DISC = 1

val Song.disc: Int get() = discNumber ?: DEFAULT_DISC

object AlbumOrder : Comparator<Song> {
    private val order =
        compareBy<Song> { it.afterNumbered }
            .thenBy { it.disc }
            .thenBy { it.trackNumber == null }
            .thenBy { it.trackNumber }
            .thenBy(NaturalOrder) { it.fileName }
            .thenBy { it.path }
            .thenBy { it.id.value }

    override fun compare(
        a: Song,
        b: Song,
    ): Int = order.compare(a, b)
}
