# 0180: Playlist suggestions come from sound first, then from artist and album links

Date: 2026-12-31 · Status: proposed · Amends 0051

**Context.** Every suggestion had to share an artist or album with the playlist, so the list repeated itself: of 18 dismissed, 10 were by one artist.
**Decision.** Up to 8 places rank by distance to the nearest playlist song (`AnchorQuery`, at most 40 anchors spread over the playlist, radio's loudness band, only the 600 closest), minus `0.35 * tanh(artist score / 6)` as a taste nudge. Up to 2 places keep the link ranking. Either side fills what the other leaves.
One song per main artist. An artist dismissed 3 times or more, and more often than the playlist has their songs, is left out of that playlist. A copy of a playlist song (same duplicate key) is never suggested, nor by sound one at a distance under 0.005.
No profile, or a failed read, means links only.
**Alternatives.** Sound as one more filter, as 0051 foresaw: link points add up and would fill all ten places again.
**Consequences.** The evidence for sound is weak (one playlist of 15 songs). `playlist_add_event` and `playlist_dismissed` will show whether it works.
