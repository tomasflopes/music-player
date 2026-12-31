# 0178: A queue entry carries one refill seed

Date: 2026-12-31 · Status: proposed

**Context.** A queue entry, a play request and a removed entry each held one nullable id per kind of seed. A new kind meant a new field in every one of them and in every place that copied them.
**Decision.** They hold `seed: RefillSeed?`. A new kind changes `RefillSeed`, `PlaybackCommands` and `QueueCodec`. `Discover` and `Shuffle` seeds are never kept on an entry: the queue derives them from its source and its shuffle. `QueueCodec` alone splits a seed into its stored tables, and its format stays version 5. A stored entry with more than one id means the mix, then the song, then the lane.
**Alternatives.** A field per kind: the compiler does not point at the places a new kind has to reach.
**Consequences.** Play, refill, steer and restore send a seed with the same bundle keys. A stored lane that cannot be read means no seed, and the next save no longer writes its number.
