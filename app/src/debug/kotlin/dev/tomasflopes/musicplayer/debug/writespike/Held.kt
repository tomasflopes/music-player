package dev.tomasflopes.musicplayer.debug.writespike

data class Held(
    val songId: Long,
    val old: Fingerprint,
    val new: Fingerprint,
) {
    override fun toString() = "$songId;${old.size};${old.sha256};${new.size};${new.sha256}"

    companion object {
        fun parse(text: String): Held {
            val (id, oldSize, oldSha, newSize, newSha) = text.split(';')
            return Held(id.toLong(), Fingerprint(oldSize.toLong(), oldSha), Fingerprint(newSize.toLong(), newSha))
        }
    }
}
