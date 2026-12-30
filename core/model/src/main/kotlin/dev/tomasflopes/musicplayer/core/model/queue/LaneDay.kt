package dev.tomasflopes.musicplayer.core.model.queue

private const val LANE_BITS = 8
private const val LANE_MASK = 0xFFL

/** Far beyond any real date, and well inside what `LocalDate.ofEpochDay` takes. */
private const val MAX_EPOCH_DAY = 1_000_000L

/** One sound lane on one local day (ADR 0156). [laneId] is permanent: it is saved with the queue. */
data class LaneDay(
    val laneId: Int,
    val epochDay: Long,
) {
    /** Both in one number, for the queue file and the session bundles. [unpack] is the other direction. */
    fun packed(): Long = (epochDay shl LANE_BITS) or laneId.toLong()

    companion object {
        /** The lanes have the ids 1 to this. */
        const val LANE_COUNT = 6

        /** Null for an unknown lane or a day no real date has. */
        fun unpack(packed: Long): LaneDay? {
            val laneId = (packed and LANE_MASK).toInt()
            val epochDay = packed shr LANE_BITS
            val known = laneId in 1..LANE_COUNT && epochDay in -MAX_EPOCH_DAY..MAX_EPOCH_DAY
            return if (known) LaneDay(laneId, epochDay) else null
        }
    }
}
