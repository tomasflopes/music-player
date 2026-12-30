# 0157: Lane plays are logged as `lane`, and a queue refills by lane and day

Date: 2026-12-30 · Status: proposed

**Context.** A lane queue must keep extending after midnight and after a restart, and its plays must be told apart.
**Decision.** New `PlaySource.LANE("lane")`, counted as app-chosen like a mix. Queue entries carry the packed `LaneDay`
(lane id and epoch day), as they carry a solo seed. Queue file version 5 adds the lane table; it also reads version 4,
as a queue with no lane seeds, so the update keeps the saved queue.
No database change: the lane of a row follows from its song.
**Alternatives.** A lane id column in the log; a mix row per lane.
**Consequences.** An app without this source can't read a log that has lane rows (`PlaySource.fromWire` throws), so going
back needs a backup or a build that knows the source.
