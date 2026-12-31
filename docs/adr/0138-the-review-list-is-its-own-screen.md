# 0138: The review list is its own screen; delete is per song or selection, keep can be undone

Date: 2026-12-25 · Status: proposed · Extends 0120

**Context.** Songs only on the phone may be the only copy. The owner must be able to keep or delete them.
**Decision.** `settings/library-sync/review`, opened by a row on Library sync. To review: keep or delete, one song or a selection, and keep all. There is no delete all. Every delete is confirmed. Kept songs have one action, Review again.
**Rules.** `PhoneOnlyReview` in `:core:sync` is the only code that deletes a song: it needs no sync running and write access, deletes only rows that are pending at that moment, skips paths the server has (dropping their row), removes a row only once the file is gone, and asks for one library scan.
**Another folder.** Rows are relative to the folder last synced. While another is picked the list is hidden and a delete is refused (ADR 0137).
**Selection.** `SelectionState` is generic; here it holds paths.
**Consequences.** Leaving the screen stops a delete between two songs; the rest stays listed. History is untouched.
