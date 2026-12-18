package dev.tomasflopes.musicplayer.debug.writespike

import android.content.Context
import android.provider.DocumentsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Makes a folder under the spike folder large with `fill<n>.txt` files, which no test touches. */
class SafFiller
    @Inject
    constructor(
        @ApplicationContext context: Context,
        private val tree: SafTree,
        private val folder: SpikeFolder,
    ) {
        private val resolver = context.contentResolver

        /** [dir] is spelled from the storage root and must exist. Returns how many files were added. */
        suspend fun fill(
            dir: String,
            count: Int,
        ): Int =
            withContext(Dispatchers.IO) {
                val parent = tree.uri(dir)
                var added = 0
                for (n in 1..count) {
                    val name = "fill$n.txt"
                    folder.checkStoragePath("$dir/$name")
                    if (tree.exists(tree.uri("$dir/$name"))) continue
                    checkNotNull(DocumentsContract.createDocument(resolver, parent, "text/plain", name)) {
                        "createDocument returned null for $name"
                    }
                    added++
                }
                added
            }
    }
