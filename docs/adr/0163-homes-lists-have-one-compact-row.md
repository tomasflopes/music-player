# 0163: Home's lists have one compact row

Date: 2026-12-30 · Status: proposed · Amends: 0048, 0044 (dynamic lists only)

**Context.** The buttons on Top 100 and Recently added take too much of the screen. The owner nearly always shuffles and rarely saves a list.

**Decision.**
- `DynamicListScreen` has one fixed row: Back, title over a count line, Shuffle as a round icon button, and "More options".
- "More options" opens a sheet like the song menu with "Save as playlist"; name dialog, message and limits are those of 0044.
- No "Play in order" here: a tap on the first song plays the same songs in the same order.
- `DynamicListProvider.showsPlaces` (default `false`, `true` for Top 100) numbers the songs.

**Consequences.** Playlist, album and artist pages keep `PlayShuffleButtons`. A new ranked list sets the property.
