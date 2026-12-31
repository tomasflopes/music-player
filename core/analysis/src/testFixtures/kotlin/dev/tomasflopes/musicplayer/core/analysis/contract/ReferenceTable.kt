package dev.tomasflopes.musicplayer.core.analysis.contract

class ReferenceWindow(
    val startMs: Long,
    val lengthMs: Long,
    val monoRms: Double,
)

class ReferenceFile(
    val name: String,
    val sampleRate: Int,
    val channels: Int,
    val durationMs: Long,
    val onsetMs: Long,
    val windows: List<ReferenceWindow>,
)

object ReferenceTable {
    private const val COLUMNS = 8

    fun parse(text: String): List<ReferenceFile> {
        val rows =
            text
                .lines()
                .filter { it.isNotBlank() && !it.startsWith("#") }
                .map { it.split('\t') }
        rows.forEach { check(it.size == COLUMNS) { "Bad reference row: $it" } }
        return rows.groupBy { it[0] }.map { (name, group) ->
            val first = group.first()
            ReferenceFile(
                name = name,
                sampleRate = first[1].toInt(),
                channels = first[2].toInt(),
                durationMs = first[3].toLong(),
                onsetMs = first[4].toLong(),
                windows = group.map { ReferenceWindow(it[5].toLong(), it[6].toLong(), it[7].toDouble()) },
            )
        }
    }
}
