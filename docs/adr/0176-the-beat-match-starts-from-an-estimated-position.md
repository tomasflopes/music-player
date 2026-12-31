# 0176: The beat match starts from an estimated position and allows for the player's start delay

Date: 2026-12-31 · Status: proposed

**Context.** Two click tracks on the emulator, nine runs: the incoming song was 99 to 289 ms late. `currentPosition` stands still and then jumps about 256 ms there, and a player's first sound comes 16 to 50 ms after `playWhenReady`.
**Decision.** `PositionClock` takes `now - position / speed` at each look, keeps the smallest of the last 2 s (early positions run ahead) and starts again on a pause, a speed change or a step back over 600 ms. The engine finds the switch point with it. A plan with both beat grids is started `startLagMs` (40) early; the engine measures the real delay 4 s into the overlap, ignoring the first second, and uses it next time, within 0 to 250 ms. It is kept in memory only, as every output has its own delay. A pause, seek, speed change or shorter overlap teaches nothing. Talking outro and crossfade start unchanged.
**Alternatives.** A shorter tick: the position itself stands still. Phase lock (0096): 5 ms per second, gives up above 40 ms. A fixed delay: differs per output.
**Consequences.** The first transition on a new output may be off by the difference in delay. The transition lab reads both positions through the clock and shows a phase error only after 4 s, with the measured delay and the largest raw step.
