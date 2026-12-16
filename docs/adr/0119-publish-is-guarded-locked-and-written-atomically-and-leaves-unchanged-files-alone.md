# 0119: Publish is guarded, locked and atomic, and leaves unchanged files alone

Date: 2026-12-16 · Status: proposed · Extends 0065, 0117, 0118

**Context.** `analyser publish` will run hourly on the Mac mini. An unmounted drive, two overlapping runs, a crash
mid-write or a needless rewrite would each hurt devices that fetch the files.

**Decision.** A `FileLock` on `state/lock` stops a second run (it prints that and exits 0). Before any analysis or
write it exits 1 and changes nothing when no MP3 is found, when the count is under `PublishConfig.minKeptPercent`
(90, exactly 90 passes) of the last manifest's `file_count` (`--allow-shrink` skips that check only), or when the
earlier `manifest.json` or `first-seen.json` cannot be read, which is never reset silently. `ffmpeg` and `ffprobe` are
checked through an injected `ToolsCheck` when there is something to analyse. Analysis resumes from
`state/profiles-v<version>.jsonl`; a song that fails to decode is listed, stays in the manifest and has no profile. A
file that changed during the run is left out and taken by the next run. Each file is written to `<name>.tmp` and moved
with `ATOMIC_MOVE`; `first-seen.json` first, `manifest.json` last. A file whose content equals the published one
(ignoring `generated_at`) is not touched and the run prints "No changes".

**Consequences.** A failing song is retried every run. Shrinking by more than 10 % needs the flag.
