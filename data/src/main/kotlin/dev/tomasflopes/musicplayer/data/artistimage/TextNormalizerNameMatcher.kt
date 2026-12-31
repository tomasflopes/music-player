package dev.tomasflopes.musicplayer.data.artistimage

import dev.tomasflopes.musicplayer.core.artistimage.ArtistNameMatcher
import dev.tomasflopes.musicplayer.core.search.TextNormalizer

class TextNormalizerNameMatcher : ArtistNameMatcher {
    override fun matches(
        tagName: String,
        candidateName: String,
    ): Boolean = TextNormalizer.variants(tagName).any { it in TextNormalizer.variants(candidateName) }
}
