package dev.tomasflopes.musicplayer.core.sync

import java.net.URI
import java.net.URISyntaxException

object ServerUrl {
    private val LOOPBACK_V4 = Regex("127(\\.\\d{1,3}){3}")
    private const val MAX_PORT = 65_535

    fun isLoopback(host: String): Boolean = host == "localhost" || host == "::1" || LOOPBACK_V4.matches(host)

    fun normalizePage(input: String): String? = normalize(input)?.takeIf { it.startsWith("https://") }

    @Suppress("ReturnCount") // each refusal leaves early
    fun normalize(input: String): String? {
        val trimmed = input.trim()
        val text = (if ("://" in trimmed) trimmed else "https://$trimmed").removeSuffix("/")
        val uri =
            try {
                URI(text)
            } catch (ignored: URISyntaxException) {
                return null
            }
        val scheme = uri.scheme.lowercase()
        val host = uri.host?.removeSurrounding("[", "]") ?: return null
        val allowed = scheme == "https" || (scheme == "http" && isLoopback(host))
        val bare =
            uri.rawUserInfo == null && uri.rawPath.isEmpty() && uri.rawQuery == null && uri.rawFragment == null
        val port = uri.port in 1..MAX_PORT || (uri.port == -1 && !uri.rawAuthority.endsWith(":"))
        return if (allowed && bare && port) "$scheme://${uri.rawAuthority}" else null
    }
}
