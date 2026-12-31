package dev.tomasflopes.musicplayer.core.taste.config

data class SuggestionConfig(
    val size: Int = 10,
    val minSongsOnPage: Int = 1,
    val minSongsInPicker: Int = 2,
    val artist: ArtistLinkRule = ArtistLinkRule(),
    val album: AlbumLinkRule = AlbumLinkRule(),
    val taste: TasteRankRule = TasteRankRule(),
    val dismissed: DismissedRule = DismissedRule(),
    val sound: SoundRule = SoundRule(),
) {
    init {
        require(size >= 1) { "size must be at least 1: $size" }
        require(minSongsOnPage >= 1) { "minSongsOnPage must be at least 1: $minSongsOnPage" }
        require(minSongsInPicker >= 1) { "minSongsInPicker must be at least 1: $minSongsInPicker" }
    }
}

data class ArtistLinkRule(
    val main: Double = 3.0,
    val featured: Double = 2.0,
) {
    init {
        require(main.isFinite() && main >= 0) { "main must not be negative: $main" }
        require(featured.isFinite() && featured >= 0) { "featured must not be negative: $featured" }
    }
}

data class AlbumLinkRule(
    val weight: Double = 2.0,
) {
    init {
        require(weight.isFinite() && weight >= 0) { "weight must not be negative: $weight" }
    }
}

data class TasteRankRule(
    val song: Double = 1.5,
    val artist: Double = 1.0,
    val scale: Double = 6.0,
) {
    init {
        require(song.isFinite() && song >= 0) { "song must not be negative: $song" }
        require(artist.isFinite() && artist >= 0) { "artist must not be negative: $artist" }
        require(scale.isFinite() && scale > 0) { "scale must be positive: $scale" }
    }
}

data class DismissedRule(
    val artist: Double = 1.5,
    val album: Double = 1.0,
    val maxCount: Int = 3,
    val refusedAfter: Int = 3,
) {
    init {
        require(artist.isFinite() && artist >= 0) { "artist must not be negative: $artist" }
        require(album.isFinite() && album >= 0) { "album must not be negative: $album" }
        require(maxCount >= 1) { "maxCount must be at least 1: $maxCount" }
        require(refusedAfter >= 1) { "refusedAfter must be at least 1: $refusedAfter" }
    }
}

data class SoundRule(
    val places: Int = 8,
    val tasteWeight: Double = 0.35,
    val scale: Double = 6.0,
    val closest: Int = 600,
    val sameRecording: Double = 0.005,
    val anchors: Int = 40,
    val loudnessTolerance: Double? = 0.1,
) {
    init {
        require(places >= 0) { "places must not be negative: $places" }
        require(tasteWeight.isFinite() && tasteWeight >= 0) { "tasteWeight must not be negative: $tasteWeight" }
        require(scale.isFinite() && scale > 0) { "scale must be positive: $scale" }
        require(closest >= 1) { "closest must be at least 1: $closest" }
        require(sameRecording.isFinite() && sameRecording >= 0) {
            "sameRecording must not be negative: $sameRecording"
        }
        require(anchors >= 1) { "anchors must be at least 1: $anchors" }
        require(loudnessTolerance == null || loudnessTolerance in 0.0..1.0) {
            "loudnessTolerance must be null or in 0..1: $loudnessTolerance"
        }
    }
}
