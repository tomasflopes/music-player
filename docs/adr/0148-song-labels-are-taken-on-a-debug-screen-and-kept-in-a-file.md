# 0148: Song labels are taken on a debug screen with its own player and kept in a file

Date: 2026-12-30 · Status: proposed

**Context.** Later sound models need a yardstick: the owner's ratings of energy and mood for a spread of songs.
**Decision.** A debug-only screen (ADR 0019) rates 60 songs (k-means on the sound space, at most 2 per artist), 10 of them twice, 20 marked test, without showing what plays.
**Playback.** Its own ExoPlayer with audio focus and no session: the app's player pauses by focus, and no play, queue or taste data is written.
**Storage.** One JSON file in the app's files folder (temp file and rename), not the database; export as JSON Lines, songs named by path and size.
**Alternatives.** Tables in Room (a schema change for data only debug builds use); playing through the app's queue (it would be logged as listening).
**Consequences.** Release builds have none of it. Uninstalling loses labels that were not exported.
