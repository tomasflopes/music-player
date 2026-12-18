package dev.tomasflopes.musicplayer.data.sync

/** Maps a MediaStore row to the path the sync compares, relative to the music root (ADR 0123). */
object InventoryPaths {
    private const val MP3 = ".mp3"
    private const val PARTIAL = ".partial"

    /**
     * [rootRelativePath] is the root's `RELATIVE_PATH` (`""` or ending in `/`); [relativePath] and [name] come from
     * the row. Null for a row outside the root, not `.mp3` in any case, or a `.partial`.
     */
    fun localPath(
        rootRelativePath: String,
        relativePath: String?,
        name: String?,
    ): String? {
        val dir = relativePath.orEmpty()
        val inRoot = name != null && dir.startsWith(rootRelativePath)
        val wanted = inRoot && name!!.endsWith(MP3, ignoreCase = true) && !name.endsWith(PARTIAL, ignoreCase = true)
        return if (wanted) dir.removePrefix(rootRelativePath) + name else null
    }
}
