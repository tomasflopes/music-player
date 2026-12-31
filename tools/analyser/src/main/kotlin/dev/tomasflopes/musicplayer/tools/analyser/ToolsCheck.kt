package dev.tomasflopes.musicplayer.tools.analyser

import java.io.IOException

fun interface ToolsCheck {
    fun problem(): String?
}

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
