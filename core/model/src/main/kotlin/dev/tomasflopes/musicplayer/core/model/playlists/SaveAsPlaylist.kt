package dev.tomasflopes.musicplayer.core.model.playlists

import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.log.PlaySource

class SaveAsPlaylist(
    private val create: CreatePlaylist,
) {
    sealed interface Result {
        data class Saved(
            val id: PlaylistId,
            val added: Int,
        ) : Result

        data object InvalidName : Result

        data object Empty : Result

        data object ShuffleAll : Result

        data class TooManySongs(
            val max: Int,
        ) : Result
    }

    suspend operator fun invoke(
        name: String,
        songs: List<SongId>,
        sources: Collection<PlaySource>,
    ): Result {
        val wanted = songs.distinct()
        return when {
            PlaySource.SHUFFLE_ALL in sources -> Result.ShuffleAll
            wanted.isEmpty() -> Result.Empty
            wanted.size > MAX_SONGS -> Result.TooManySongs(MAX_SONGS)
            else ->
                when (val created = create(name, wanted)) {
                    is CreatePlaylist.Result.Created -> Result.Saved(created.id, created.added)
                    CreatePlaylist.Result.InvalidName -> Result.InvalidName
                }
        }
    }

    companion object {
        const val MAX_SONGS = 500
    }
}
