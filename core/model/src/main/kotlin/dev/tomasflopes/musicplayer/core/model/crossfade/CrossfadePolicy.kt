package dev.tomasflopes.musicplayer.core.model.crossfade

import dev.tomasflopes.musicplayer.core.model.AlbumKey
import dev.tomasflopes.musicplayer.core.model.AlbumOrder
import dev.tomasflopes.musicplayer.core.model.Song

enum class TransitionCause {
    END_OF_SONG,

    MANUAL_SEEK,

    TAP_JUMP,
}

data class Transition(
    val outgoing: Song,
    val incoming: Song,
    val cause: TransitionCause,
    val shuffled: Boolean,
    val repeatOne: Boolean,
)

sealed interface CrossfadeDecision {
    data object HardCut : CrossfadeDecision

    data class Fade(
        val durationMs: Long,
    ) : CrossfadeDecision
}

object CrossfadePolicy {
    const val MIN_FADE_MS = 500L

    const val SONG_LENGTH_IN_FADES = 3

    fun decide(
        settings: CrossfadeSettings,
        transition: Transition,
    ): CrossfadeDecision {
        val cut = CrossfadeDecision.HardCut
        return when {
            !settings.enabled -> cut
            transition.repeatOne -> cut
            transition.cause != TransitionCause.END_OF_SONG -> cut
            transition.outgoing.id == transition.incoming.id -> cut
            isAlbumInOrder(transition) -> cut
            else -> fadeThatFits(settings.coerced().durationMs, transition)
        }
    }

    private fun isAlbumInOrder(transition: Transition): Boolean {
        val outgoing = transition.outgoing
        val incoming = transition.incoming
        val album = outgoing.albumKey()
        return !transition.shuffled &&
            album != null &&
            album == incoming.albumKey() &&
            AlbumOrder.compare(outgoing, incoming) < 0
    }

    private fun fadeThatFits(
        requestedMs: Long,
        transition: Transition,
    ): CrossfadeDecision {
        val shorter = minOf(transition.outgoing.durationMs, transition.incoming.durationMs)
        if (shorter <= 0) return CrossfadeDecision.HardCut
        val fade = minOf(requestedMs, shorter / SONG_LENGTH_IN_FADES)
        return if (fade < MIN_FADE_MS) CrossfadeDecision.HardCut else CrossfadeDecision.Fade(fade)
    }

    private fun Song.albumKey() = AlbumKey.of(albumTitle, albumArtist, tagArtistName)
}
