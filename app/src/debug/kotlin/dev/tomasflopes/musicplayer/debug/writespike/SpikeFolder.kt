package dev.tomasflopes.musicplayer.debug.writespike

import java.io.File
import javax.inject.Inject

/**
 * The only folder the spike writes to or deletes from. Every candidate asks here right before each write; a path
 * that is not strictly inside throws, and is never corrected.
 */
class SpikeFolder
    @Inject
    constructor() {
        /** [path] is relative to the folder. Returns it relative to the storage root. */
        fun check(path: String): String {
            require(path.split('/').none { it.isEmpty() || it == "." || it == ".." }) { "Not a spike path: '$path'" }
            return "$PATH/$path"
        }

        /** For a MediaStore row or a SAF document id, spelled from the storage root. Returns the relative path. */
        fun checkStoragePath(storagePath: String): String {
            require(storagePath.startsWith("$PATH/")) { "Outside $PATH: '$storagePath'" }
            return storagePath.removePrefix("$PATH/").also(::check)
        }

        fun file(
            storageRoot: File,
            path: String,
        ): File {
            val root = storageRoot.canonicalFile
            val file = File(root, check(path))
            require(file.canonicalPath.startsWith("${root.path}/$PATH/")) { "Leaves $PATH: '${file.canonicalPath}'" }
            return file
        }

        companion object {
            const val PATH = "Music/zz-sync-spike"
            const val NAME = "zz-sync-spike"
        }
    }
