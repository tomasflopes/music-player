# 0147: Steering replaces the automatic songs and keeps a loudness level in the queue

Date: 2026-12-30 · Status: proposed · amends 0078, 0139

**Context.** Changing where a queue is going took a new queue, which restarts a song and leaves a mix.
**Decision.** Calmer, Harder and More like this swap the automatic songs still to come for a batch from the existing refill sources, aimed at one level (step 0.2, within 0.1..0.9, at least 5 songs inside the band).
**State.** The level lives in `PlayQueue` until a new queue starts, with one undo. It is not saved. A swap and its undo move the queue's epoch. The undo returns the old queue less what was played since; removing a song ends it.
**Context kept.** A mix stays that mix (More like this anchors it on the current song); any other queue continues as a radio. A seed that is gone or unprofiled gives way to the current song.
**Fade.** A queue edit no longer cuts a running crossfade. Where a fade is still cut, the incoming song's listening clock starts there.
**Alternatives.** A new radio per tap (restarts the song); an energy formula over the profile (no data to choose it by).
**Consequences.** In a playlist or album the new songs come from the whole library.
