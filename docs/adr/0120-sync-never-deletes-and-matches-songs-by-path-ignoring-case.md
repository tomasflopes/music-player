# 0120: Sync never deletes, matches songs by path ignoring case, and the server's version wins

Date: 2026-12-16 · Status: proposed · Extends 0117, 0118

**Context.** The phone needs rules to compare the manifest with its songs. Phone storage ignores case and may spell names in NFD. A library restored from a backup can get new modified times on every file.

**Decision.** `SyncPlanner` in `:core:sync` is pure and its plan has no delete action. Songs only on the phone are reviewed there; the owner may keep them. Paths match after NFC, exact first, then ignoring case, one to one, and the plan keeps the phone's spelling. A song is replaced when its size differs, or its modified time differs from the one last synced; the server's version wins. A sync is refused for an empty manifest, one under 90 % of the last sync (the owner may allow it), or paths equal ignoring case. The owner confirms the first sync and any sync with more than 200 replaces.

**Consequences.** A rename on the server is a download plus a song to review. An edit made on the phone is overwritten once it differs in size. A same-size file never synced before counts as unchanged, whatever its content.
