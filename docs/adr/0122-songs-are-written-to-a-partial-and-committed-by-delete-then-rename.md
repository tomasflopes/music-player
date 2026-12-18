# 0122: Songs are written to `<name>.<version>.partial` and committed by delete then rename

Date: 2026-12-18 · Status: accepted · Extends 0121

**Context.** A rename over an existing file does not work on the folder grant, and a download can be cut at any point. A stale partial must never replace a newer song, for example after a retag of the same size.

**Decision.** `LibraryWriter.writePartial` writes `<name>.<version>.partial` beside the target and syncs it; `commit` checks the size, deletes the old file and renames. `version` is the manifest's `modified_ms`. `PartialRecovery.plan` (pure) runs at the start of every sync: commit a partial of the manifest size and version, resume a smaller one, discard one that is larger, of another version, or not in the manifest. It never deletes a song, only `.partial` files.

**Consequences.** After a kill between the delete and the rename the song is missing under its name, and the whole new file sits in its `.partial`. The next sync commits it without a download. The song keeps its `song.id` and history (measured). A `.partial` is never listed as a song (ADR 0123).

**Phone run (2026-12-18).** Killed inside a replace: only the whole `.partial` was left; on restart `PartialRecovery` planned Commit, the target had the new content, no partial was left, and `song.id` was kept.
