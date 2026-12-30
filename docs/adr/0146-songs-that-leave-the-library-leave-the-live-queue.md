# 0146: Songs that leave the library leave the live queue

Date: 2026-12-30 · Status: proposed

**Context.** A song deleted from the review list left the library but stayed in the live queue and the mini player. Only a restart dropped it (ADR 0036).
**Decision.** `PlaybackService` collects `LibraryChanges` and `PlaybackEngine.libraryChanged` applies `QueueRestorer.resolve` to the live queue, whatever removed the song (delete, scan, sync).
**Current song.** Paused: its row ends as stopped, the next survivor waits paused with no row. Audible: it stays until it is no longer current.
**Guard.** A library that answers empty or not at all changes nothing (before the first scan, storage away). A scan retires songs in one transaction, so a running scan shows no gap.
**Alternatives.** A call from the review screen: misses scans and syncs.
**Consequences.** Deleting the last song of the whole library leaves it shown until restart or the next play. A removal that arrives during a crossfade cuts the fade, as any queue edit does.
