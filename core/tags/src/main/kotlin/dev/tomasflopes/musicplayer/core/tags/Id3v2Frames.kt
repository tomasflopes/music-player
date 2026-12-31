package dev.tomasflopes.musicplayer.core.tags

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.PushbackInputStream

private const val V2_2 = 2
private const val V2_3 = 3
private const val V2_4 = 4
private const val BYTE_MASK = 0xFF
private const val BYTE_BITS = 8
private const val SYNCHSAFE_MAX = 0x7F
private const val NUL: Byte = 0
private val NOTHING = ByteArray(0)

internal class Id3v2Frame(
    val id: String,
    val unreadableBecause: String?,
    val size: Int,
    val plainSize: Int?,
    val unsynchronised: Boolean,
    val prefixSize: Int,
) {
    val maxSize: Int get() = plainSize ?: size
}

internal class Id3v2Frames(
    private val header: Id3v2Header,
    tagBody: InputStream,
    private val warnings: MutableList<String>,
) {
    private val layout = FrameHeaderLayout(header)
    private val input =
        FrameInput(if (header.unsynchronised && header.major < V2_4) UnsynchronisedInputStream(tagBody) else tagBody)
    private var extendedHeaderPending = header.hasExtendedHeader
    private var unconsumed: Id3v2Frame? = null
    private var finished = false

    fun next(): Id3v2Frame? {
        val frame = if (!finished && moveToFrameStart()) readFrameHeader() else null
        finished = frame == null
        unconsumed = frame
        return frame
    }

    fun payload(frame: Id3v2Frame): ByteArray? {
        val stored = consume(frame, keep = true)
        val content = if (stored != null && frame.unsynchronised) resynchronise(stored) else stored
        return content?.let { it.copyOfRange(minOf(frame.prefixSize, it.size), it.size) }
    }

    private fun moveToFrameStart(): Boolean {
        val previous = unconsumed
        val skipExtendedHeader = extendedHeaderPending
        extendedHeaderPending = false
        return when {
            skipExtendedHeader -> skipExtendedHeader()
            previous != null -> consume(previous, keep = false) != null
            else -> true
        }
    }

    private fun skipExtendedHeader(): Boolean {
        val toSkip = input.read(FrameHeaderLayout.EXTENDED_HEADER_SIZE_FIELD)?.let(layout::extendedHeaderRest) ?: -1L
        val skipped = toSkip >= 0 && input.skip(toSkip)
        if (!skipped) warnings += "stopped at an unreadable extended header"
        return skipped
    }

    private fun readFrameHeader(): Id3v2Frame? {
        val head = input.read(layout.headerSize)?.takeIf { it[0] != NUL }
        val frame = head?.let(layout::frame)
        return when {
            head == null -> null
            !layout.startsWithFrameId(head) -> null.also { warnings += "stopped at an unreadable frame id" }
            frame == null -> null.also { warnings += tooLarge(layout.id(head)) }
            else -> frame
        }
    }

    private fun consume(
        frame: Id3v2Frame,
        keep: Boolean,
    ): ByteArray? {
        unconsumed = null
        val start = input.take(frame.size, keep)
        val rest =
            when {
                start == null -> null
                frame.plainSize == null || atFrameBoundary() -> NOTHING
                else -> input.take(frame.plainSize - frame.size, keep)
            }
        if (start == null || rest == null) {
            warnings += tooLarge(frame.id)
            finished = true
        }
        return if (start == null || rest == null) null else start + rest
    }

    private fun atFrameBoundary(): Boolean {
        val peeked = input.peek(layout.headerSize)
        return when {
            peeked.isEmpty() -> true
            peeked[0] == NUL -> peeked.all { it == NUL }
            peeked.size < layout.headerSize -> false
            else -> layout.startsWithFrameId(peeked) && layout.frame(peeked) != null
        }
    }

    private fun tooLarge(id: String) = "stopped at $id: frame is larger than the tag"

    private fun resynchronise(stored: ByteArray): ByteArray =
        UnsynchronisedInputStream(ByteArrayInputStream(stored)).readBytes()
}

private class FrameFlagBits(
    val compressed: Int = 0,
    val encrypted: Int = 0,
    val grouped: Int = 0,
    val unsynchronised: Int = 0,
    val dataLengthIndicator: Int = 0,
)

private class FrameHeaderLayout(
    private val header: Id3v2Header,
) {
    private val idSize = if (header.major == V2_2) V2_2_ID_SIZE else ID_SIZE
    private val flagBits =
        when (header.major) {
            V2_2 -> FrameFlagBits()
            V2_3 -> FrameFlagBits(compressed = 0x80, encrypted = 0x40, grouped = 0x20)
            else ->
                FrameFlagBits(
                    grouped = 0x40,
                    compressed = 0x08,
                    encrypted = 0x04,
                    unsynchronised = 0x02,
                    dataLengthIndicator = 0x01,
                )
        }

    val headerSize = if (header.major == V2_2) V2_2_FRAME_HEADER_SIZE else FRAME_HEADER_SIZE

    fun id(frameHeader: ByteArray) = String(frameHeader, 0, idSize, Charsets.ISO_8859_1)

    fun startsWithFrameId(frameHeader: ByteArray): Boolean = id(frameHeader).all { it in 'A'..'Z' || it in '0'..'9' }

    fun frame(frameHeader: ByteArray): Id3v2Frame? {
        val sizeBytes = (idSize until 2 * idSize).map { frameHeader[it].toInt() and BYTE_MASK }
        val plainSize = plainNumber(sizeBytes)
        val synchsafe = header.major == V2_4 && sizeBytes.all { it <= SYNCHSAFE_MAX }
        val size = if (synchsafe) synchsafe(*sizeBytes.toIntArray()).toLong() else plainSize
        val flags = if (header.major == V2_2) 0 else frameHeader[FORMAT_FLAGS_INDEX].toInt() and BYTE_MASK
        val unsynchronisedFrame = header.unsynchronised || flags and flagBits.unsynchronised != 0
        return Id3v2Frame(
            id = id(frameHeader),
            unreadableBecause = unreadableBecause(flags),
            size = size.toInt(),
            plainSize = plainSize.takeIf { it != size && it <= header.tagSize }?.toInt(),
            unsynchronised = header.major == V2_4 && unsynchronisedFrame,
            prefixSize = prefixSize(flags),
        ).takeIf { size <= header.tagSize }
    }

    fun extendedHeaderRest(sizeField: ByteArray): Long {
        val sizeBytes = sizeField.map { it.toInt() and BYTE_MASK }
        return if (header.major == V2_4) {
            synchsafe(*sizeBytes.toIntArray()).toLong() - EXTENDED_HEADER_SIZE_FIELD
        } else {
            plainNumber(sizeBytes)
        }
    }

    private fun unreadableBecause(flags: Int): String? =
        when {
            flags and flagBits.compressed != 0 -> "compressed"
            flags and flagBits.encrypted != 0 -> "encrypted"
            else -> null
        }

    private fun prefixSize(flags: Int): Int {
        val groupingByte = if (flags and flagBits.grouped != 0) 1 else 0
        val dataLength = if (flags and flagBits.dataLengthIndicator != 0) DATA_LENGTH_INDICATOR_SIZE else 0
        return groupingByte + dataLength
    }

    private fun plainNumber(bytes: List<Int>): Long =
        bytes.fold(0L) { value, byte -> (value shl BYTE_BITS) or byte.toLong() }

    companion object {
        const val EXTENDED_HEADER_SIZE_FIELD = 4
        private const val ID_SIZE = 4
        private const val FRAME_HEADER_SIZE = 10
        private const val V2_2_ID_SIZE = 3
        private const val V2_2_FRAME_HEADER_SIZE = 6
        private const val FORMAT_FLAGS_INDEX = 9
        private const val DATA_LENGTH_INDICATOR_SIZE = 4
    }
}

private class FrameInput(
    tagBody: InputStream,
) {
    private val stream = PushbackInputStream(tagBody, MAX_PEEK)

    fun read(count: Int): ByteArray? = ByteArray(count).takeIf { stream.readNBytes(it, 0, count) == count }

    fun skip(count: Long): Boolean {
        var left = count
        var ended = false
        while (left > 0 && !ended) {
            val skipped = stream.skip(left)
            when {
                skipped > 0 -> left -= skipped
                stream.read() >= 0 -> left--
                else -> ended = true
            }
        }
        return !ended
    }

    fun take(
        count: Int,
        keep: Boolean,
    ): ByteArray? =
        when {
            keep -> read(count)
            skip(count.toLong()) -> NOTHING
            else -> null
        }

    fun peek(count: Int): ByteArray {
        val buffer = ByteArray(minOf(count, MAX_PEEK))
        val peeked = buffer.copyOf(stream.readNBytes(buffer, 0, buffer.size))
        stream.unread(peeked)
        return peeked
    }

    private companion object {
        const val MAX_PEEK = 10
    }
}
