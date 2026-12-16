package dev.tomasflopes.musicplayer.debug.writespike

import dev.tomasflopes.musicplayer.core.tags.TextEncoding
import dev.tomasflopes.musicplayer.core.tags.id3v23
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.SequenceInputStream
import java.security.MessageDigest

data class Fingerprint(
    val size: Long,
    val sha256: String,
)

private const val BUFFER = 64 * 1024

/** Reads the stream to its end without holding it. */
fun InputStream.fingerprint(): Fingerprint {
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(BUFFER)
    var size = 0L
    while (true) {
        val read = read(buffer)
        if (read < 0) break
        digest.update(buffer, 0, read)
        size += read
    }
    return Fingerprint(size, digest.digest().joinToString("") { "%02x".format(it) })
}

/** A tag and the audio after it. [body] is not copied, so many files can share one. */
class BytesContent(
    val tag: ByteArray,
    val body: ByteArray,
) : SpikeContent {
    override val size = tag.size.toLong() + body.size

    val fingerprint: Fingerprint by lazy {
        SequenceInputStream(tag.inputStream(), body.inputStream()).fingerprint()
    }

    override fun writeTo(out: OutputStream) {
        out.write(tag)
        out.write(body)
    }
}

/** Writes half of [whole] and throws, as a lost connection would. */
class BrokenContent(
    private val whole: BytesContent,
) : SpikeContent {
    override val size = whole.size

    override fun writeTo(out: OutputStream) {
        val half = (size / 2).toInt()
        out.write(whole.tag, 0, minOf(half, whole.tag.size))
        out.write(whole.body, 0, (half - whole.tag.size).coerceAtLeast(0))
        out.flush()
        throw IOException("spike: broken on purpose")
    }
}

private const val ID3_HEADER = 10
private const val SYNCHSAFE_BITS = 7
private const val PADDING = 512

/** The title of new content. It ends in " v2" and holds the run's [stamp], so no earlier run can pass for it. */
fun titleOf(
    path: String,
    stamp: Long,
) = "${path.substringAfterLast('/')} rewritten $stamp v2"

/** The new content of a song: a fresh ID3 tag plus [body], the old audio. */
fun content(
    path: String,
    stamp: Long,
    body: ByteArray,
) = BytesContent(
    id3v23 {
        text("TIT2", titleOf(path, stamp), TextEncoding.UTF16)
        text("TPE1", "zz Sync Spike")
        text("TALB", "zz Sync Spike")
        text("TENC", stamp.toString())
        padding(PADDING)
    },
    body,
)

fun rewritten(
    old: ByteArray,
    path: String,
    stamp: Long,
) = content(path, stamp, audioOf(old))

fun audioOf(bytes: ByteArray): ByteArray {
    if (bytes.size < ID3_HEADER || String(bytes, 0, 3, Charsets.ISO_8859_1) != "ID3") return bytes
    val size = (6 until ID3_HEADER).fold(0) { sum, i -> (sum shl SYNCHSAFE_BITS) or bytes[i].toInt() }
    return bytes.copyOfRange(minOf(ID3_HEADER + size, bytes.size), bytes.size)
}
