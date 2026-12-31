package dev.tomasflopes.musicplayer.core.model.ports

interface MusicRootResolver {
    fun resolve(
        treeUri: String,
        treeDocumentId: String,
    ): MusicRoot?
}
