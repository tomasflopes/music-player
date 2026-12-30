package dev.tomasflopes.musicplayer.debug.labels

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/** The two JSON forms of a session: the file that resumes it and the JSON Lines export. */
object LabelJson {
    private const val VERSION = 1

    /** Throws [IllegalArgumentException] or [NoSuchElementException] when [text] is not a whole session. */
    fun decode(text: String): LabelSession {
        val json = Json.parseToJsonElement(text).jsonObject
        require(json.number("version").toInt() == VERSION) { "Unknown session version" }
        val items = json.getValue("items").jsonArray.map { item(it.jsonObject) }
        val cursor = json.number("cursor").toInt()
        require(cursor in 0..items.size) { "Cursor outside the session" }
        return LabelSession(
            json.number("created"),
            json.number("seed"),
            json.number("profiler_version").toInt(),
            items,
            cursor,
        )
    }

    fun encode(session: LabelSession): String =
        buildJsonObject {
            header(session)
            put("cursor", session.cursor)
            put(
                "items",
                JsonArray(
                    session.items.map { item ->
                        buildJsonObject {
                            put("song_id", item.songId)
                            answer(item)
                        }
                    },
                ),
            )
        }.toString()

    /** A header line, then one line for every item that was rated or skipped; `item` counts from 1. */
    fun export(session: LabelSession): String {
        val header =
            buildJsonObject {
                header(session)
                put(
                    "counts",
                    buildJsonObject {
                        put("items", session.items.size)
                        put("songs", session.items.count { !it.repeat })
                        put("repeats", session.items.count { it.repeat })
                        put("test_songs", session.items.count { it.test && !it.repeat })
                        put("rated", session.items.count { it.rated })
                        put("skipped", session.items.count { it.skipped })
                    },
                )
            }
        val lines =
            session.items.withIndex().filter { it.value.done }.map { (index, item) ->
                buildJsonObject {
                    put("item", index + 1)
                    answer(item)
                }
            }
        return (listOf(header) + lines).joinToString("") { "$it\n" }
    }

    private fun JsonObjectBuilder.header(session: LabelSession) {
        put("version", VERSION)
        put("created", session.createdAtMs)
        put("seed", session.seed)
        put("profiler_version", session.profilerVersion)
    }

    private fun JsonObjectBuilder.answer(item: LabelItem) {
        put("path", item.path)
        put("size", item.size)
        put("clip_start_ms", item.clipStartMs)
        put("energy", item.energy)
        put("mood", item.mood)
        put("repeat", item.repeat)
        put("test", item.test)
        put("skipped", item.skipped)
        put("time", item.answeredAtMs)
    }

    private fun item(json: JsonObject) =
        LabelItem(
            songId = json.number("song_id"),
            path = json.getValue("path").jsonPrimitive.content,
            size = json.number("size"),
            clipStartMs = json.number("clip_start_ms"),
            repeat = json.getValue("repeat").jsonPrimitive.boolean,
            test = json.getValue("test").jsonPrimitive.boolean,
            energy = json.getValue("energy").jsonPrimitive.intOrNull,
            mood = json.getValue("mood").jsonPrimitive.intOrNull,
            skipped = json.getValue("skipped").jsonPrimitive.boolean,
            answeredAtMs = json.getValue("time").jsonPrimitive.longOrNull,
        )

    private fun JsonObject.number(name: String): Long = getValue(name).jsonPrimitive.long
}
