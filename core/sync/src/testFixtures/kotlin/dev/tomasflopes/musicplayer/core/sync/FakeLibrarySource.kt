package dev.tomasflopes.musicplayer.core.sync

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream

class FakeLibrarySource : LibrarySource {
    class Song(
        val bytes: ByteArray,
        val modifiedMs: Long,
    )

    data class SongCall(
        val path: String,
        val from: Long,
        val modifiedMs: Long,
    )

    val songs = LinkedHashMap<String, Song>()
    val songCalls = mutableListOf<SongCall>()

    var failure: SourceFailure? = null

    var ignoreRange = false

    var omitLastModified = false

    var startOverride: Long? = null

    var breakAfter: Int? = null

    var onBytesRead: ((Int) -> Unit)? = null

    var manifestEtag: String? = "\"m0\""
    var manifestText: String = ""
    var profiles: String = ""
    var styles: String? = null

    fun publish() {
        val files = songs.map { (p, s) -> ManifestFile(p, s.bytes.size.toLong(), s.modifiedMs, s.modifiedMs) }
        publishRaw(ManifestCodec.write(Manifest(0, 1, "Music", files)))
    }

    fun publishRaw(text: String) {
        manifestText = text
        manifestEtag = "\"m${++published}\""
    }

    private var published = 0

    override suspend fun manifest(etag: String?): SourceResult<Fetched<Manifest>> =
        failure?.let { SourceResult.Failed(it) }
            ?: if (etag != null && etag == manifestEtag) {
                SourceResult.Ok(Fetched.NotModified)
            } else {
                try {
                    SourceResult.Ok(Fetched.Changed(ManifestCodec.read(manifestText), manifestEtag))
                } catch (e: ManifestFormatException) {
                    SourceResult.Failed(SourceFailure.BadManifest(e.message.orEmpty()))
                }
            }

    override suspend fun profiles(
        etag: String?,
        sink: suspend (InputStream) -> Unit,
    ): SourceResult<Fetched<Unit>> {
        failure?.let { return SourceResult.Failed(it) }
        if (etag != null && etag == manifestEtag) return SourceResult.Ok(Fetched.NotModified)
        sink(ByteArrayInputStream(profiles.toByteArray()).asInterruptible())
        return SourceResult.Ok(Fetched.Changed(Unit, manifestEtag))
    }

    override suspend fun styles(
        etag: String?,
        sink: suspend (InputStream) -> Unit,
    ): SourceResult<Fetched<Unit>> {
        failure?.let { return SourceResult.Failed(it) }
        val text = styles ?: return SourceResult.Failed(SourceFailure.NotFound)
        val current = "\"y${text.hashCode()}\""
        if (etag == current) return SourceResult.Ok(Fetched.NotModified)
        sink(ByteArrayInputStream(text.toByteArray()).asInterruptible())
        return SourceResult.Ok(Fetched.Changed(Unit, current))
    }

    override suspend fun <T> song(
        path: String,
        from: Long,
        modifiedMs: Long,
        read: suspend (SongBody) -> T,
    ): SourceResult<T> {
        songCalls += SongCall(path, from, modifiedMs)
        failure?.let { return SourceResult.Failed(it) }
        val song =
            songs[java.text.Normalizer.normalize(path, java.text.Normalizer.Form.NFC)]
                ?: return SourceResult.Failed(SourceFailure.NotFound)
        val size = song.bytes.size.toLong()
        val ranged = from > 0 && !ignoreRange && song.modifiedMs / MS == modifiedMs / MS
        if (ranged && from >= size) return SourceResult.Failed(SourceFailure.RangeNotSatisfiable(size))
        val start = if (ranged) (startOverride ?: from).toInt() else 0
        val limit = breakAfter?.also { breakAfter = null }
        val stream = Scripted(song.bytes, start, limit, onBytesRead).asInterruptible()
        val body = SongBody(start.toLong(), size, if (omitLastModified) null else song.modifiedMs, stream)
        return try {
            SourceResult.Ok(read(body))
        } catch (e: StreamInterruptedException) {
            SourceResult.Failed(SourceFailure.Interrupted(e.message.orEmpty()))
        }
    }

    private class Scripted(
        bytes: ByteArray,
        start: Int,
        private val breakAfter: Int?,
        private val onBytesRead: ((Int) -> Unit)?,
    ) : InputStream() {
        private val inner = ByteArrayInputStream(bytes, start, bytes.size - start)
        private var served = 0

        override fun read(): Int = throw UnsupportedOperationException()

        override fun read(
            b: ByteArray,
            off: Int,
            len: Int,
        ): Int {
            if (breakAfter != null && served >= breakAfter) throw IOException("connection reset")
            val cap = if (breakAfter == null) len else minOf(len, breakAfter - served)
            val n = inner.read(b, off, cap)
            if (n > 0) served += n
            onBytesRead?.invoke(served)
            return n
        }
    }

    private companion object {
        const val MS = 1000L
    }
}

class FakeSourceHarness : SourceHarness {
    private val fake = FakeLibrarySource()
    override val source: LibrarySource = fake
    override val wrongTokenSource: LibrarySource =
        FakeLibrarySource().apply { failure = SourceFailure.Unauthorized }

    override fun put(
        path: String,
        bytes: ByteArray,
        modifiedMs: Long,
    ) {
        fake.songs[java.text.Normalizer.normalize(path, java.text.Normalizer.Form.NFC)] =
            FakeLibrarySource.Song(bytes, modifiedMs)
    }

    override fun publish() = fake.publish()

    override fun publishRaw(text: String) = fake.publishRaw(text)

    override fun setProfiles(text: String) {
        fake.profiles = text
        fake.manifestEtag = "\"p${text.hashCode()}\""
    }

    override fun setStyles(text: String) {
        fake.styles = text
    }

    override fun dropNextSongAfter(
        path: String,
        bytes: Int,
    ) {
        fake.breakAfter = bytes
    }

    override fun close() = Unit
}
