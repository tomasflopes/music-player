package dev.tomasflopes.musicplayer.core.artistimage

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class DeezerHit(
    val name: String,
    val pictureUrl: String,
)

sealed interface DeezerParse {
    data class Hits(
        val hits: List<DeezerHit>,
    ) : DeezerParse

    data object Failed : DeezerParse
}

object DeezerParser {
    const val EMPTY_IMAGE_HASH = "d41d8cd98f00b204e9800998ecf8427e"

    private const val EMPTY_HASH_PATH = "/images/artist//"

    fun isPlaceholder(url: String): Boolean =
        url.isBlank() || url.contains(EMPTY_HASH_PATH) || url.contains(EMPTY_IMAGE_HASH)

    @Suppress("SwallowedException") // bad JSON is a failed answer
    fun parse(body: String): DeezerParse =
        try {
            val root = Json.parseToJsonElement(body).jsonObject
            val data = root["data"]
            if ("error" in root || data == null) {
                DeezerParse.Failed
            } else {
                DeezerParse.Hits(data.jsonArray.mapNotNull { (it as? JsonObject)?.toHit() })
            }
        } catch (e: IllegalArgumentException) {
            DeezerParse.Failed
        }

    fun firstMatch(
        hits: List<DeezerHit>,
        tagName: String,
        matcher: ArtistNameMatcher,
    ): DeezerHit? = hits.firstOrNull { matcher.matches(tagName, it.name) }

    private fun JsonObject.toHit(): DeezerHit? {
        val name = this["name"]?.jsonPrimitive?.contentOrNull
        val picture = this["picture_medium"]?.jsonPrimitive?.contentOrNull
        return if (name == null || picture == null || isPlaceholder(picture)) null else DeezerHit(name, picture)
    }
}
