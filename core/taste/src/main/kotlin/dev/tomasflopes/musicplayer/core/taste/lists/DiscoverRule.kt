package dev.tomasflopes.musicplayer.core.taste.lists

import dev.tomasflopes.musicplayer.core.model.ArtistId
import dev.tomasflopes.musicplayer.core.model.Song
import dev.tomasflopes.musicplayer.core.model.SongId
import dev.tomasflopes.musicplayer.core.model.sound.SoundSpace
import dev.tomasflopes.musicplayer.core.taste.score.SongScore
import kotlin.random.Random

class DiscoverInput(
    val library: List<Song>,
    val heard: Set<SongId>,
    val artistScores: Map<ArtistId, Double>,
    val songScores: List<SongScore> = emptyList(),
    val space: SoundSpace? = null,
)

fun interface DiscoverRule {
    fun pick(
        input: DiscoverInput,
        random: Random,
    ): List<Song>
}
