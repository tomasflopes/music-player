package dev.tomasflopes.musicplayer.core.sync

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/** JSON for what the status store keeps (element API, like [ManifestCodec]). Bad JSON decodes to null. */
object SyncReportCodec {
    fun encode(last: LastRun): String =
        buildJsonObject {
            put("at", last.atMs)
            put("report", report(last.outcome))
        }.toString()

    fun decodeLastRun(text: String): LastRun? =
        parse(text) { o -> LastRun(o.getValue("at").jsonPrimitive.long, readReport(o.getValue("report").jsonObject)) }

    fun encode(p: PendingDecision): String =
        when (p) {
            is PendingDecision.Confirm ->
                buildJsonObject {
                    put("type", "confirm")
                    put("key", p.manifestKey)
                    put("alreadyHere", p.summary.alreadyHere)
                    put("toDownload", p.summary.toDownload)
                    put("toReplace", p.summary.toReplace)
                    put("phoneOnly", p.summary.phoneOnly)
                    put("kept", p.summary.kept)
                    put("bytes", p.summary.bytesToFetch)
                    put("reasons", JsonArray(p.reasons.map { JsonPrimitive(it.name) }))
                    put("shrinkAllowed", p.shrinkAllowed)
                }
            is PendingDecision.AllowShrink ->
                buildJsonObject {
                    put("type", "shrink")
                    put("key", p.manifestKey)
                    put("published", p.published)
                    put("lastSynced", p.lastSynced)
                }
        }.toString()

    fun decodePending(text: String): PendingDecision? =
        parse(text) { o ->
            val key = o.getValue("key").jsonPrimitive.content
            when (o.getValue("type").jsonPrimitive.content) {
                "confirm" ->
                    PendingDecision.Confirm(
                        PlanSummary(
                            o.int("alreadyHere"),
                            o.int("toDownload"),
                            o.int("toReplace"),
                            o.int("phoneOnly"),
                            o.int("kept"),
                            o.getValue("bytes").jsonPrimitive.long,
                        ),
                        o
                            .getValue("reasons")
                            .jsonArray
                            .map { ConfirmReason.valueOf(it.jsonPrimitive.content) }
                            .toSet(),
                        key,
                        o.flag("shrinkAllowed"),
                    )
                "shrink" -> PendingDecision.AllowShrink(o.int("published"), o.int("lastSynced"), key)
                else -> null
            }
        }

    private fun JsonObject.int(name: String) = getValue(name).jsonPrimitive.int

    private fun JsonObject.flag(name: String) = this[name]?.jsonPrimitive?.booleanOrNull ?: false

    private fun report(r: SyncReport) =
        buildJsonObject {
            put("kind", r.kind.name)
            for ((k, v) in intFields(r)) if (v != 0) put(k, v)
            if (r.needed != 0L) put("needed", r.needed)
            if (r.available != 0L) put("available", r.available)
            r.detail?.let { put("detail", it) }
            r.message?.let { put("message", it) }
            if (r.profilesFailed) put("profilesFailed", true)
        }

    private fun intFields(r: SyncReport) =
        listOf(
            "new" to r.new,
            "updated" to r.updated,
            "recovered" to r.recovered,
            "phoneOnly" to r.phoneOnly,
            "changed" to r.changed,
            "refused" to r.refused,
            "failed" to r.failed,
            "alreadyHere" to r.alreadyHere,
            "toDownload" to r.toDownload,
            "toReplace" to r.toReplace,
            "published" to r.published,
            "lastSynced" to r.lastSynced,
            "done" to r.done,
            "total" to r.total,
            "unreadableProfiles" to r.unreadableProfiles,
        )

    private fun readReport(o: JsonObject): SyncReport {
        fun i(n: String) = o[n]?.jsonPrimitive?.intOrNull ?: 0
        return SyncReport(
            kind = ReportKind.valueOf(o.getValue("kind").jsonPrimitive.content),
            new = i("new"),
            updated = i("updated"),
            recovered = i("recovered"),
            phoneOnly = i("phoneOnly"),
            changed = i("changed"),
            refused = i("refused"),
            failed = i("failed"),
            alreadyHere = i("alreadyHere"),
            toDownload = i("toDownload"),
            toReplace = i("toReplace"),
            published = i("published"),
            lastSynced = i("lastSynced"),
            done = i("done"),
            total = i("total"),
            needed = o["needed"]?.jsonPrimitive?.longOrNull ?: 0,
            available = o["available"]?.jsonPrimitive?.longOrNull ?: 0,
            detail = o["detail"]?.jsonPrimitive?.content,
            message = o["message"]?.jsonPrimitive?.content,
            profilesFailed = o.flag("profilesFailed"),
            unreadableProfiles = i("unreadableProfiles"),
        )
    }

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private inline fun <T> parse(
        text: String,
        read: (JsonObject) -> T?,
    ): T? =
        try {
            read(Json.parseToJsonElement(text).jsonObject)
        } catch (e: Exception) {
            // Anything wrong with the text, in any shape, means "no saved value".
            null
        }
}
