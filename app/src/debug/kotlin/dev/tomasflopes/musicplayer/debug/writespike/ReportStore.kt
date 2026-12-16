package dev.tomasflopes.musicplayer.debug.writespike

import android.content.Context
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tomasflopes.musicplayer.R
import java.io.File
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import javax.inject.Inject

/** `files/write-spike/report.md`, readable with `adb exec-out run-as`. */
class ReportStore
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val file = File(context.filesDir, "write-spike/report.md")

        fun read(): String = if (file.exists()) file.readText() else ""

        fun append(block: String) =
            synchronized(LOCK) {
                file.parentFile?.mkdirs()
                val date = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS)
                val header =
                    "# $date, ${Build.MODEL}, API ${Build.VERSION.SDK_INT}, ${Build.FINGERPRINT}, " +
                        "commit ${context.getString(R.string.git_commit)}"
                file.appendText("$header\n${block.trimEnd()}\n\n")
            }

        private companion object {
            val LOCK = Any()
        }
    }
