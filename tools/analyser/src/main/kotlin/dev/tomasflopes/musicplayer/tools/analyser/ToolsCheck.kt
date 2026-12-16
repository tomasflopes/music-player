package dev.tomasflopes.musicplayer.tools.analyser

import java.io.IOException

/** Says whether the decoder tools can start, so a missing `ffmpeg` is one error and not a failure of every song. */
fun interface ToolsCheck {
    /** A message naming what cannot start, or null when all is well. */
    fun problem(): String?
}

/** Starts `ffmpeg -version` and `ffprobe -version`. */
class FfmpegToolsCheck(
    private val tools: List<String> = listOf("ffmpeg", "ffprobe"),
) : ToolsCheck {
    override fun problem(): String? =
        tools.firstOrNull { !starts(it) }?.let { "$it cannot be started; install ffmpeg and put it on the PATH" }

    private fun starts(tool: String): Boolean =
        try {
            ProcessBuilder(tool, "-version")
                .redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .start()
                .waitFor()
            true
        } catch (ignored: IOException) {
            false
        }
}
