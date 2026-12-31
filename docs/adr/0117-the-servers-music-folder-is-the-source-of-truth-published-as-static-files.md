# 0117: The server's music folder is the source of truth, published as static files

Date: 2026-12-16 · Status: proposed · Extends 0003, 0057

**Context.** Phase 8 puts the library on more than one device. The server already holds the full music folder and runs the analyser (ADR 0003). The owner decided on 2026-12-16 that this folder is the truth and that sync must never delete a song from a phone.

**Decision.** The server publishes two static files, `manifest.json` (the song list) and `profiles.jsonl` (the sound profiles, in the ADR 0056 export format). Devices fetch them with plain HTTP GET; there is no app server and no database. Sync only adds and updates: a song missing from the manifest is never removed from a phone. Songs that exist only on the phone are reviewed there by the owner. `analyser publish` (ADR 0119) prepares the files; serving them is a separate step.

**Consequences.** Any static file server will do, and a stopped server costs nothing but a stale list. The phone cannot ask the server to do work. A song the owner removes from the server stays on the phones until the owner removes it there.
