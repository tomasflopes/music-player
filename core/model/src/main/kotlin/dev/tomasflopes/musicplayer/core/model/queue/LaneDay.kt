package dev.tomasflopes.musicplayer.core.model.queue

import dev.tomasflopes.musicplayer.core.model.log.PlaySource

private const val LANE_BITS = 8
private const val LANE_MASK = 0xFFL

private const val MAX_EPOCH_DAY = 1_000_000L

data class LaneDay(
    val laneId: Int,
    val epochDay: Long,
) {
    val source: PlaySource get() = if (laneId in STYLE_IDS) PlaySource.STYLE_MIX else PlaySource.LANE

    fun packed(): Long = (epochDay shl LANE_BITS) or laneId.toLong()

    companion object {
        const val LANE_COUNT = 6
        val STYLE_IDS = 11..30

        fun unpack(packed: Long): LaneDay? {
            val laneId = (packed and LANE_MASK).toInt()
            val epochDay = packed shr LANE_BITS
            val known = (laneId in 1..LANE_COUNT || laneId in STYLE_IDS) && epochDay in -MAX_EPOCH_DAY..MAX_EPOCH_DAY
            return if (known) LaneDay(laneId, epochDay) else null
        }
    }
}
