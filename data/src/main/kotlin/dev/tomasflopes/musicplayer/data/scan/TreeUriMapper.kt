package dev.tomasflopes.musicplayer.data.scan

import java.util.Locale

data class MusicRootLocation(
    val volumeName: String,
    val relativePath: String,
)

object TreeUriMapper {
    private const val VOLUME_SEPARATOR = ':'
    private const val PRIMARY_DOCUMENT_VOLUME = "primary"

    private const val PRIMARY_MEDIA_VOLUME = "external_primary"
    private const val LIKE_ESCAPE = '\\'
    private const val LIKE_WILDCARDS = "%_"

    fun fromTreeDocumentId(documentId: String): MusicRootLocation? {
        val separator = documentId.indexOf(VOLUME_SEPARATOR)
        if (separator <= 0) return null
        val volumeId = documentId.substring(0, separator)
        val folder = documentId.substring(separator + 1).trim('/')
        return MusicRootLocation(
            volumeName =
                if (volumeId ==
                    PRIMARY_DOCUMENT_VOLUME
                ) {
                    PRIMARY_MEDIA_VOLUME
                } else {
                    volumeId.lowercase(Locale.ROOT)
                },
            relativePath = if (folder.isEmpty()) "" else "$folder/",
        )
    }

    fun likePattern(location: MusicRootLocation): String {
        val escaped =
            location.relativePath.fold(StringBuilder()) { pattern, char ->
                if (char == LIKE_ESCAPE || char in LIKE_WILDCARDS) pattern.append(LIKE_ESCAPE)
                pattern.append(char)
            }
        return "$escaped%"
    }
}
