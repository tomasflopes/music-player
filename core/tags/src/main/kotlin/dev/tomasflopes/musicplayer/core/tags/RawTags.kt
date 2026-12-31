package dev.tomasflopes.musicplayer.core.tags

enum class TagVersion { ID3V2_2, ID3V2_3, ID3V2_4, ID3V1, NONE }

data class RawTags(
    val title: String?,
    val artist: String?,
    val albumArtist: String?,
    val album: String?,
    val trackNumber: Int?,
    val trackTotal: Int?,
    val discNumber: Int?,
    val discTotal: Int?,
    val hasCover: Boolean,
    val version: TagVersion,
)
