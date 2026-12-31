package dev.tomasflopes.musicplayer.data.sync

object InventoryPaths {
    private const val MP3 = ".mp3"
    private const val PARTIAL = ".partial"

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
