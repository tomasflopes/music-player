# 0161: Home is ordered by what the owner named biggest

Date: 2026-12-30 · Status: proposed · Amends 0041, 0052

**Context.** Home was rows of equal cards, so nothing stood out. The owner named Top 100, Discover, Recently added and Today's mixes as the biggest things, with Shuffle all one tap away.
**Decision.** Title row with a Shuffle all pill and Settings; then three list tiles, Today's mixes as large cards, one two-column row of Rewind and the owner's mixes (last played first, six before "Show all"), Just added, and playlists as rows (six before "Show all"). Sections stay registered `HomeSection`s. A list tile's look is a registered `ListTileLook` keyed by list id; a list without one gets a plain tile. Rewind is left out of the tiles by its id and still hides while empty.
**Alternatives.** Rewind as a fourth tile: too narrow. A look method on `DynamicListProvider`: Compose in `:core`.
**Consequences.** The mix card's seed count is gone. A new list shows as a tile with no change on Home, but a fifth makes them narrow.
**Later.** Just added's button shuffles the list, as its screen does; mix tiles have no pencil, a long press edits, so names get the room.
