# 0131: There is no streaming on the phone

Date: 2026-12-05 · Status: accepted (owner) · Extends 0117, 0130

**Context.** The server holds the whole library, so the phone could stream instead of storing songs.

**Decision.** Every song is stored on the phone. The app plays, scores and mixes without the server. Sync copies files; it never plays from the network. Streaming is only for the desktop app (phase 10).
**Consequences.** The phone needs the free space for the library, which `LibrarySync` checks before it downloads (ADR 0128). Playback has no network code.
