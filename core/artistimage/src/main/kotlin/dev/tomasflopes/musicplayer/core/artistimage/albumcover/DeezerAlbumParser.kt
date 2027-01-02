package dev.tomasflopes.musicplayer.core.artistimage.albumcover

import dev.tomasflopes.musicplayer.core.artistimage.DeezerParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

data class DeezerAlbumHit(
    val title: String,
    val artist: String,
    val coverUrl: String,
    val previewUrl: String,
    val renamed: Boolean = false,
    val id: Long = 0,
)

data class DeezerTrack(
    val title: String,
    val shortTitle: String,
    val durationSec: Int,
    val number: Int,
    val disc: Int,
    val id: Long = 0,
    val artist: String = "",
)

data class DeezerArtist(
    val id: Long,
    val name: String,
)

sealed interface DeezerAnswer<out T> {
    data class Hits<T>(
        val hits: List<T>,
        val more: Boolean = false,
    ) : DeezerAnswer<T>

    sealed interface NoHits : DeezerAnswer<Nothing>

    data object Failed : NoHits

    data object QuotaExceeded : NoHits

    data object NotAllowed : NoHits
}

object DeezerAlbumParser {
    private const val QUOTA_CODE = 4
    private const val EMPTY_COVER_PATH = "/images/cover//"

    fun parse(body: String): DeezerAnswer<DeezerAlbumHit> =
        parseData(body) { item -> (item["artist"] as? JsonObject)?.text("name")?.let { item.toHit(it, false) } }

    fun parseArtistAlbums(
        body: String,
        artist: String,
        renamed: Boolean,
    ): DeezerAnswer<DeezerAlbumHit> = parseData(body) { it.toHit(artist, renamed) }

    fun parseTracks(body: String): DeezerAnswer<DeezerTrack> =
        parseData(body) { item ->
            val title = item.text("title")
            val number = item.number("track_position")
            if (title == null || number == null) {
                null
            } else {
                DeezerTrack(
                    title,
                    item.text("title_short") ?: title,
                    item.number("duration") ?: 0,
                    number,
                    item.number("disk_number") ?: 1,
                    item["id"]?.jsonPrimitive?.longOrNull ?: 0,
                    (item["artist"] as? JsonObject)?.text("name").orEmpty(),
                )
            }
        }

    fun parseArtists(body: String): DeezerAnswer<DeezerArtist> =
        parseData(body) { item ->
            val id = item["id"]?.jsonPrimitive?.longOrNull
            val name = item.text("name")
            if (id == null || name == null) null else DeezerArtist(id, name)
        }

    @Suppress("SwallowedException") // bad JSON is a failed answer
    private fun <T : Any> parseData(
        body: String,
        read: (JsonObject) -> T?,
    ): DeezerAnswer<T> =
        try {
            val root = Json.parseToJsonElement(body).jsonObject
            val error = root["error"] as? JsonObject
            val data = root["data"]
            when {
                error?.get("code")?.jsonPrimitive?.intOrNull == QUOTA_CODE -> DeezerAnswer.QuotaExceeded
                "error" in root || data == null -> DeezerAnswer.Failed
                else ->
                    DeezerAnswer.Hits(data.jsonArray.mapNotNull { (it as? JsonObject)?.let(read) }, "next" in root)
            }
        } catch (e: IllegalArgumentException) {
            DeezerAnswer.Failed
        }

    private fun JsonObject.text(key: String) = this[key]?.jsonPrimitive?.contentOrNull

    private fun JsonObject.number(key: String) = this[key]?.jsonPrimitive?.intOrNull

    private fun JsonObject.toHit(
        artist: String,
        renamed: Boolean,
    ): DeezerAlbumHit? {
        val title = text("title")
        val cover = text("cover_xl")?.takeUnless { it.contains(EMPTY_COVER_PATH) || DeezerParser.isPlaceholder(it) }
        return if (title == null || cover == null) {
            null
        } else {
            val id = this["id"]?.jsonPrimitive?.longOrNull ?: 0
            DeezerAlbumHit(title, artist, cover, text("cover_medium") ?: cover, renamed, id)
        }
    }
}
