package dev.tomasflopes.musicplayer.core.taste.score

import kotlinx.coroutines.flow.Flow

interface ScoreBoard {
    fun observeRanked(): Flow<List<SongScore>>

    fun observeArtistRanked(): Flow<List<ArtistScore>>
}
