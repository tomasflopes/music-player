package dev.tomasflopes.musicplayer.core.tags

sealed interface TagReadResult {
    data class Success(
        val tags: RawTags,
        val warnings: List<String>,
    ) : TagReadResult

    data class Failure(
        val reason: String,
    ) : TagReadResult
}

interface TagReader {
    fun read(source: TagSource): TagReadResult
}
