# 0144: Discover and Rewind are seeded by the local day

Date: 2026-12-30 · Status: proposed

**Context.** Both lists were seeded with the process start time (0063, 0064), so they changed only on a restart, and on every restart. The owner wants one list per day.
**Decision.** A pure `DailySeed` in `:core:taste`, one per list, mixes the local date with the list id. The zone is read each time a day is fixed; the injected clock is UTC. The first holder fixes the day, everyone who joins shares it, and after the last one leaves the next takes the current day. Collectors hold it, and so does the list screen while it is composed, so a locked phone does not reshuffle an open list. Rewind also counts its cutoff from the start of that day.
**Alternatives.** Seed per collection: Home and the list disagree around midnight. Hold in the view model: a saved back stack would pin an old day. Keep collecting in the background: rescoring on every play.
**Consequences.** After process death, or if Android destroys the screen, the current day applies. Heard songs and library or taste changes still change the list. Amends 0063, 0064.
