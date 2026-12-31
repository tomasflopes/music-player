# 0151: The mapped library is kept in memory and shared

Date: 2026-12-30 · Status: proposed · builds on 0026, 0140

**Context.** Every `observeSongs()` collector queried and mapped the whole library again (ADR 0026 maps on every emission): 205 ms for 14,283 songs on a phone, paid by every batch and list, partly on the main thread.
**Decision.** `SharedSongReader`, one per process, wraps `RoomSongReader` and shares only `observeSongs()`: mapped on `Dispatchers.Default`, conflated, `shareIn(Lazily, replay = 1)`. Once used, it is rebuilt once per change to `song`, `artist` or `album`, also when nobody looks (as 0140 keeps the sound space). A failed read is logged and retried after 5 s; the last list stays, and before the first list callers wait.
**Alternatives.** Store the shown artist at scan time (schema change, still a query per call). A stamp as in 0140 (a query per call, easy to miss a change). `WhileSubscribed` with a kept replay serves a stale list for good.
**Limit.** Right after a write `first()` may give the previous list until the rebuild is done. No production caller writes and reads back at once. A refill in that moment can still pick a just-removed song.
**Cost.** 6.8 MB for 14,000 songs (emulator); one rebuild in a scan of the emulator's 30 songs.
