# 0139: Mean loudness is a band around the seeds, not an eighth dimension

Date: 2026-12-30 · Status: proposed · Extends 0072, 0076, 0087

**Context.** Bad radio and mix picks have the wrong energy. In a replay of the play log, the gap in mean loudness to the seed separated skipped from kept radio picks best (AUC 0.73); inside 0.1 of the level 37 % were skipped, outside 71 %. The sound vector leaves loudness out.
**Decision.** `SoundSpace.levels` holds log mean loudness, clipped to p1..p99 and scaled to 0..1. Radio, artist radio and mix rank songs within `loudnessTolerance` (0.1, null is off) of a seed, artist mean or liked anchor before all others (`LoudnessBand`). Exploration takes inside songs first. Opening songs, Discover, Rewind and the shuffles are unchanged.
**Alternatives.** A dimension: changes every distance, the outlier guard and the reference lists, and near songs could still be far in level. A hard filter: short batches for quiet seeds (some have only about 200 songs in the band).
**Limit.** Mean loudness also measures how hot the master is, so it can stand for era as much as energy. The sample is small and says almost nothing about mixes; `scripts/skip_eval.py` measures the change.
