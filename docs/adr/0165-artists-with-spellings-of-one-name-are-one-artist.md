# 0165: Artists with spellings of one name are one artist

Date: 2026-12-30 · Status: proposed

**Context.** `Sam The Kid` and `Sam The KId` had two pages, two song counts and two places in Stats.
**Decision.** Artists with the same `artistKey` (ADR 0164, without the `$` variant) are one. At the end of each scan, in the same transaction and before the features, songs move to the spelling with the most songs in the library (tie: lowest id), with its mix seeds and chosen photo (if the winner has none). Losing rows stay, without songs. The search log stays insert-only: its artist ids are mapped to the winner when read.
**Alternatives.** Grouping at read time: every query and screen changes. Folding the name at insert: the first file read picks the spelling.
**Consequences.** The database no longer holds the exact spelling of the tag for those songs, only the file does, so undoing this needs a re-read of those files. A saved queue keeps old ids, used only to space artists in a shuffle.
