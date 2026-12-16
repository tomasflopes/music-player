# 0118: The manifest lives in `:core:sync` and first seen starts from the modified time

Date: 2026-12-16 · Status: proposed · Extends 0057, 0117

**Context.** The Mac tool writes the manifest and the phone and desktop read it, so the format needs one owner. The phone will create files at the paths it lists, and a hostile or damaged manifest must not write outside the music folder.

**Decision.** New pure-Kotlin module `:core:sync` (depends on `:core:model` only) holds `Manifest`, `ManifestCodec` and `ManifestFormatException`. One JSON object, `manifest_version` 1, with `generated_at`, `profiler_version`, `music_root`, `file_count`, `total_bytes` and `files` (`path`, `size`, `modified_ms`, `first_seen_ms`), sorted by path, NFC paths with `/`, times in epoch ms. `read` throws when the JSON is malformed, the version is not 1, the counts do not match the list, a path repeats, or a path is empty, absolute, or has an empty, `.` or `..` segment. First seen is kept in `state/first-seen.json` and never pruned. On the first publish a song gets its file's modified time, capped at now, so the whole library does not look new. Afterwards an unknown path gets the current time, a known path keeps its value (also after a retag), and a rename is a new path.

**Consequences.** A rename resets "recently added". A later format change needs `manifest_version` 2.
