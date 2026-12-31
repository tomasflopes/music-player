package dev.tomasflopes.musicplayer.core.model

fun artistShuffleSongs(
    own: List<Song>,
    featuredOn: List<Song>,
): List<Song> = (own + featuredOn).distinctBy { it.id }
