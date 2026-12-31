package dev.tomasflopes.musicplayer.debug.writespike

import android.content.ContentResolver
import android.content.IntentSender
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.sync.LibraryWriter
import dev.tomasflopes.musicplayer.core.sync.Manifest
import dev.tomasflopes.musicplayer.core.sync.ManifestFile
import dev.tomasflopes.musicplayer.core.sync.PartialJournal
import dev.tomasflopes.musicplayer.core.sync.PartialRecovery
import dev.tomasflopes.musicplayer.core.sync.RecoveryStep
import dev.tomasflopes.musicplayer.core.sync.WriteAccess
import dev.tomasflopes.musicplayer.data.sync.SafLibraryWriter
import kotlinx.coroutines.runBlocking

/** The production [LibraryWriter] rooted at the spike folder, used as a candidate (ADRs 0121, 0122). */
class LibraryWriterCandidate(
    resolver: ContentResolver,
    settings: SettingsRepository,
    journal: PartialJournal,
    private val stamp: () -> Long = System::currentTimeMillis,
) : RecoverableCandidate {
    override val id = "library-writer"

    /** Set only while a [replaceStopping] runs; the writer calls it between its delete and its rename. */
    private var between: suspend () -> Unit = {}
    private val writer: LibraryWriter =
        SafLibraryWriter(resolver, settings, journal, SpikeFolder.NAME, beforeRename = { between() })

    override fun access(): AccessState =
        when (runBlocking { writer.access() }) {
            WriteAccess.Ready -> AccessState.Ready
            WriteAccess.NoMusicRoot -> AccessState.Blocked("no music folder picked")
            is WriteAccess.NeedsWriteGrant -> AccessState.NeedsScreen(musicPicker(), "Write access to Music")
        }

    override suspend fun consentFor(batch: WriteBatch): IntentSender? = null

    override suspend fun add(
        path: String,
        content: SpikeContent,
    ) = replace(path, content)

    override suspend fun replace(
        path: String,
        content: SpikeContent,
    ) {
        val version = stamp()
        writer.writePartial(path, version, resume = false) { content.writeTo(it) }
        writer.commit(path, version, content.size)
    }

    override suspend fun replaceStopping(
        path: String,
        content: SpikeContent,
        between: suspend () -> Unit,
    ) {
        this.between = between
        try {
            replace(path, content)
        } finally {
            this.between = {}
        }
    }

    override suspend fun delete(path: String) = writer.delete(path)

    override suspend fun recover(
        path: String,
        size: Long,
    ): List<String> {
        val partials = writer.partials()
        val mine =
            partials.firstOrNull { it.path == path } ?: return listOf("partials: ${partials.size}, none for the song")
        // The server's manifest would carry the version the partial was named with.
        val manifest = Manifest(0, 1, "Music", listOf(ManifestFile(path, size, mine.version, 0)))
        val steps = PartialRecovery.plan(partials, manifest)
        val lines =
            mutableListOf("partials: ${partials.size}; plan: ${steps.joinToString { it::class.simpleName.orEmpty() }}")
        steps.filterIsInstance<RecoveryStep.Commit>().forEach {
            writer.commit(
                it.partial.path,
                it.partial.version,
                size,
            )
        }
        steps.filterNot { it is RecoveryStep.Commit }.forEach { lines += "NOT a commit, would need work: $it" }
        return lines
    }
}
