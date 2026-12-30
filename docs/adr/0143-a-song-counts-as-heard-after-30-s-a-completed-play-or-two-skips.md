# 0143: A song counts as heard after 30 s, a completed play or two separate skips

Date: 2026-12-30 · Status: proposed · amends 0063, 0064, 0116

**Context.** Any `play_event` row removed a song from Discover for good and from Rewind for 60 days, even a 2 s skip while browsing.
**Decision.** `HeardRule` in `:core:taste`: heard after one play of 30 s or more, a completed play of a shorter song, or two rows ended as skipped. Rows inside a browsing burst never count (`TasteConfig.burst`). Numbers in `HeardConfig`.
**Where.** Discover, its refill and Rewind. `PlayedSongSource` becomes `HeardSongSource` (`HeardSongs` over `PlayEventSource`). Rewind finds bursts over all its rows, then judges those from the cutoff on. Copies still hide each other (0070); skips on two copies don't add up.
**Unchanged.** Radio, mixes, the scorer, Wrapped and Most skipped. Picking another song is logged as a skip, so it counts as one.
**Limits.** Burst skips never remove a song, so quick skipping through the top of Discover leaves it there, and a later burst can make a song heard by two skips unheard again. A song is never its own Discover anchor, nor is a copy.
**Alternatives.** A minimum time only: a song skipped on purpose would return every time.
**Consequences.** Discover reads the whole log on every change, off the main thread. On the 2026-12-30 backup, 1000 songs come back to Discover (495 only ever skipped in bursts, 445 skipped once).
