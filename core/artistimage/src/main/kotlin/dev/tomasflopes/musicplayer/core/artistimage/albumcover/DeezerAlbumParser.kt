package dev.tomasflopes.musicplayer.core.artistimage.albumcover

import dev.tomasflopes.musicplayer.core.artistimage.DeezerParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class DeezerAlbumHit(
    val title: String,
    val artist: String,
    val coverUrl: String,
    val previewUrl: String,
)

sealed interface AlbumSearch {
    data class Hits(
        val hits: List<DeezerAlbumHit>,
    ) : AlbumSearch

    data object Failed : AlbumSearch

    data object QuotaExceeded : AlbumSearch
}

object DeezerAlbumParser {
    private const val QUOTA_CODE = 4
    private const val EMPTY_COVER_PATH = "/images/cover//"

    @Suppress("SwallowedException") // bad JSON is a failed answer
    fun parse(body: String): AlbumSearch =
        try {
            val root = Json.parseToJsonElement(body).jsonObject
            val error = root["error"] as? JsonObject
            val data = root["data"]
            when {
                error?.get("code")?.jsonPrimitive?.intOrNull == QUOTA_CODE -> AlbumSearch.QuotaExceeded
                "error" in root || data == null -> AlbumSearch.Failed
                else -> AlbumSearch.Hits(data.jsonArray.mapNotNull { (it as? JsonObject)?.toHit() })
            }
        } catch (e: IllegalArgumentException) {
            AlbumSearch.Failed
        }

    private fun JsonObject.text(key: String) = this[key]?.jsonPrimitive?.contentOrNull

    private fun JsonObject.toHit(): DeezerAlbumHit? {
        val title = text("title")
        val artist = (this["artist"] as? JsonObject)?.text("name")
        val cover = text("cover_xl")?.takeUnless { it.contains(EMPTY_COVER_PATH) || DeezerParser.isPlaceholder(it) }
        return if (title == null || artist == null || cover == null) {
            null
        } else {
            DeezerAlbumHit(title, artist, cover, text("cover_medium") ?: cover)
        }
    }
}
