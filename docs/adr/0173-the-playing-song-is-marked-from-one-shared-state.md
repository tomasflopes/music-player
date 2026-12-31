# 0173: The playing song is marked in every song list, from one shared state

Date: 2026-12-30 · Status: proposed

**Context.** No list showed which song is loaded. The player's state also changes for reasons rows do not care about.

**Decision.** `ShellViewModel` reads `PlaybackController.state` once and hands down only the song's id and whether it
plays, as a `State` in a `CompositionLocal`. Rows derive their own mark: orange bold title and three still bars.
`SongRow` shows it itself; the queue and the pickers turn it off.

**Consequences.** Callers cannot forget the mark, position ticks never reach lists, and a song change recomposes only
the two rows concerned. A `playingId` parameter through every screen was rejected: every list would recompose.

**Later.** The bars now move while the song plays, to show it is running; they only redraw, never recompose, and stop when paused, covered or off screen.
