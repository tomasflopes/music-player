package dev.tomasflopes.musicplayer.data.styles

import android.util.JsonReader
import android.util.JsonToken
import dev.tomasflopes.musicplayer.core.model.queue.LaneDay
import dev.tomasflopes.musicplayer.core.model.styles.Style
import java.io.InputStream

class StyleFileSong(
    val path: String,
    val styleId: Int,
    val margin: Double,
)

class StyleFile(
    val styles: List<Style>,
    val songs: List<StyleFileSong>,
)

object StyleFileReader {
    private const val VERSION = 1
    private const val MAX_NAME = 40

    fun read(input: InputStream): StyleFile =
        JsonReader(input.reader()).use { json ->
            var version: Int? = null
            var styles: List<Style>? = null
            var songs: List<StyleFileSong>? = null
            json.fields { name ->
                when (name) {
                    "version" -> version = once(version, json.int())
                    "styles" -> styles = once(styles, json.list { style(json) })
                    "songs" -> songs = once(songs, json.list { song(json) })
                    else -> error("unknown field $name")
                }
            }
            require(json.peek() == JsonToken.END_DOCUMENT) { "text after the end" }
            require(version == VERSION) { "version $version, expected $VERSION" }
            val known = requireNotNull(styles) { "no styles" }
            require(known.map { it.id }.toSet().size == known.size) { "a style id appears twice" }
            StyleFile(known, requireNotNull(songs) { "no songs" })
        }

    private fun style(json: JsonReader): Style {
        var id: Int? = null
        var name: String? = null
        json.fields { field ->
            when (field) {
                "id" -> id = once(id, json.int())
                "name" -> name = once(name, json.string())
                else -> error("unknown style field $field")
            }
        }
        val checkedId = requireNotNull(id) { "a style without id" }
        val checkedName = requireNotNull(name) { "a style without name" }
        require(checkedId in LaneDay.STYLE_IDS) { "style id $checkedId" }
        require(checkedName.isNotBlank() && checkedName.length <= MAX_NAME) { "style name of $checkedId" }
        return Style(checkedId, checkedName)
    }

    private fun song(json: JsonReader): StyleFileSong {
        var path: String? = null
        var style: Int? = null
        var margin: Double? = null
        json.fields { field ->
            when (field) {
                "p" -> path = once(path, json.string())
                "s" -> style = once(style, json.int())
                "m" -> margin = once(margin, json.number())
                else -> error("unknown song field $field")
            }
        }
        val checkedMargin = requireNotNull(margin) { "a song without m" }
        require(checkedMargin.isFinite()) { "m is not finite" }
        return StyleFileSong(
            requireNotNull(path) { "a song without p" },
            requireNotNull(style) { "a song without s" },
            checkedMargin,
        )
    }

    private fun <T : Any> once(
        old: T?,
        new: T,
    ): T {
        require(old == null) { "a field appears twice" }
        return new
    }

    private fun JsonReader.fields(read: (String) -> Unit) {
        beginObject()
        while (hasNext()) read(nextName())
        endObject()
    }

    private fun <T> JsonReader.list(item: () -> T): List<T> {
        val items = ArrayList<T>()
        beginArray()
        while (hasNext()) items += item()
        endArray()
        return items
    }

    private fun JsonReader.string(): String {
        require(peek() == JsonToken.STRING) { "expected a string" }
        return nextString()
    }

    private fun JsonReader.int(): Int {
        require(peek() == JsonToken.NUMBER) { "expected a number" }
        return nextInt()
    }

    private fun JsonReader.number(): Double {
        require(peek() == JsonToken.NUMBER) { "expected a number" }
        return nextDouble()
    }
}
