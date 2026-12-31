# 0166: Minutes per day come from quarter-hour buckets, and incomplete history is not compared

Date: 2026-12-30 · Status: proposed · Amends 0089

**Context.** Stats draws listening per day and compares a period with the one before. The log starts mid month.
**Decision.** `listenedPerBucket` sums `ListenedTime.countedMs` per quarter hour; a bucket's local start gives its day, so daylight saving is exact.
A finished period is compared with the whole one before; a running one with the same stretch (same day number and local time).
No comparison when the log starts after the first day of the period before. When the log's first play is in the period,
"new songs" is left out, since nearly every song is new.
**Alternatives.** Day grouping in SQL: SQLite does not know the zone rules. Comparing a running month with a whole one: always a fall.
**Consequences.** December 2026 shows no comparison; January 2027 is the first with one.
**Later.** New songs show no covers but the artists most of them are by (`firstPlayArtists`: at least two, then plays, then name), in the Stats tile and the story.
