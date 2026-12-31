package dev.tomasflopes.musicplayer.core.analysis

import java.text.Normalizer

data class ImportTarget(
    val songId: Long,
    val path: String,
    val fileSize: Long,
    val inLibrary: Boolean,
)

data class ProfileMatch(
    val songId: Long,
    val counted: Boolean,
)

class ProfileImportMatcher(
    targets: Sequence<ImportTarget>,
    musicRoot: String,
) {
    private val index: Map<String, ImportTarget>

    init {
        val root = rootPrefix(musicRoot)
        val built = HashMap<String, ImportTarget>()
        for (target in targets) {
            val relative = relativeTo(root, target.path) ?: continue
            val key = key(relative, target.fileSize)
            val existing = built[key]
            if (existing == null || (!existing.inLibrary && target.inLibrary)) built[key] = target
        }
        index = built
    }

    fun match(
        path: String,
        size: Long,
    ): ProfileMatch? {
        val target = index[key(nfc(path), size)] ?: return null
        return ProfileMatch(target.songId, target.inLibrary)
    }

    companion object {
        fun nfc(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC)

        private fun rootPrefix(musicRoot: String): String = nfc(musicRoot.trimEnd('/')) + "/"

        private fun relativeTo(
            root: String,
            path: String,
        ): String? {
            val composed = nfc(path)
            return if (composed.startsWith(root)) composed.substring(root.length) else null
        }

        private fun key(
            relativeNfc: String,
            size: Long,
        ): String = "$size|$relativeNfc"
    }
}
