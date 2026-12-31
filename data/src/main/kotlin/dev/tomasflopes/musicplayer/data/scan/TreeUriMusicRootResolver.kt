package dev.tomasflopes.musicplayer.data.scan

import dev.tomasflopes.musicplayer.core.model.ports.MusicRoot
import dev.tomasflopes.musicplayer.core.model.ports.MusicRootResolver

class TreeUriMusicRootResolver : MusicRootResolver {
    override fun resolve(
        treeUri: String,
        treeDocumentId: String,
    ): MusicRoot? =
        TreeUriMapper.fromTreeDocumentId(treeDocumentId)?.let { location ->
            MusicRoot(treeUri, location.volumeName, location.relativePath)
        }
}
