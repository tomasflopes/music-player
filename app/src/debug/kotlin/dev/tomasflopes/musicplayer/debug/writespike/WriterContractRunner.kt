package dev.tomasflopes.musicplayer.debug.writespike

import android.content.ContentResolver
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tomasflopes.musicplayer.core.model.ports.SettingsRepository
import dev.tomasflopes.musicplayer.core.sync.LibraryWriterContract
import dev.tomasflopes.musicplayer.core.sync.PartialJournal
import dev.tomasflopes.musicplayer.core.sync.WriterHarness
import dev.tomasflopes.musicplayer.data.sync.SafLibraryWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject

/** Runs [LibraryWriterContract] against [SafLibraryWriter] rooted at `zz-sync-spike/contract`. */
class WriterContractRunner
    @Inject
    constructor(
        @ApplicationContext context: Context,
        private val settings: SettingsRepository,
        private val filler: SafFiller,
        private val journal: PartialJournal,
    ) {
        private val resolver: ContentResolver = context.contentResolver

        suspend fun run(progress: (String) -> Unit): String =
            withContext(Dispatchers.IO) {
                val queries = AtomicInteger()
                val writer =
                    SafLibraryWriter(
                        resolver,
                        settings,
                        journal,
                        "${SpikeFolder.NAME}/contract",
                        onListing = { queries.incrementAndGet() },
                    )
                val harness =
                    object : WriterHarness {
                        override val writer = writer

                        override fun files(): Map<String, ByteArray> =
                            runBlocking { writer.listing() }.associate { file ->
                                file.path to checkNotNull(resolver.openInputStream(file.uri)).use { it.readBytes() }
                            }

                        override fun childrenQueries() = queries.get()

                        override fun fill(
                            dir: String,
                            count: Int,
                        ) {
                            runBlocking { filler.fill("${SpikeFolder.PATH}/contract/$dir", count) }
                        }
                    }
                val out = StringBuilder("## writer contract (SafLibraryWriter, ${SpikeFolder.NAME}/contract)\n")
                var failed = 0
                LibraryWriterContract.checks { runBlocking { writer.clear() }.let { harness } }.forEach { check ->
                    progress(check.name)
                    val error = runCatching { check.run() }.exceptionOrNull()
                    if (error != null) failed++
                    out.appendLine(
                        "${if (error == null) "PASS" else "FAIL"}: ${check.name}${error?.let {
                            " -- ${it.message}"
                        }.orEmpty()}",
                    )
                }
                writer.clear()
                out.appendLine(if (failed == 0) "all pass" else "$failed failed")
                out.toString()
            }
    }
