# 0158: A lane learns from its own rows; lanes and rotation never learn

Date: 2026-12-30 · Status: proposed

**Context.** A skip often means the wrong moment, and lanes that follow habits would shrink to what already plays.
**Decision.** A lane scores its `lane` rows whose song is in the lane now, by the mix rules of 0085 (`RowLearning`, shared):
banned, liked, played lately, informative rows. The lanes, their centres and the rotation never learn.
A steered lane (0147) picks from the whole library, because a loud lane has too few calm songs; its songs stay `lane`
plays with the lane seed. An off-lane row teaches nothing.
**Alternatives.** Learned centres; a learned rotation; steering inside the lane only.
**Consequences.** A song banned in a lane stays out of that lane only. Extends 0085, 0139, 0147.
