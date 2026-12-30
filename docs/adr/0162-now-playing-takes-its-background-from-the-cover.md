# 0162: Now playing takes its background from the cover

Date: 2026-12-30 · Status: proposed

**Context.** The sheet had the same surface for every song and did not say what was playing from where.
**Decision.** The background runs from the song's tint (ADR 0160) to the same hue at lightness 0.06. A pinned top row replaces the drag handle. Its "Playing from" name is worked out from the current queue entry (source, mix, lane, playlist) plus lookups; `PlaybackState` carries the ids and the queue file is unchanged. The cover's size is a pure rule that keeps title, seek bar and transport in sight.
**Alternatives.** Saving the source's name with the queue: more data to keep true after a rename.
**Consequences.** A deleted mix or playlist shows as "Mix" or "Playlist". An artist or album name is the current song's. The album stands on the artist's line in the header.
