# 0183: A swipe removes once, read from the swipe state

Date: 2027-01-01 · Status: proposed

**Context.** `confirmValueChange` was asked on every crossing and at every slide end, so one swipe removed up to four times; vetoing `Settled` left the row's gestures off.
**Decision.** `SwipeToRemove` calls once per touch, when the swipe's target leaves `Settled`, and snaps back 400 ms after the slide ends if the row is still there. Its state is not saved, so a row brought back starts at rest. A row's key counts the later copies of its song, so a removed row's key never passes to the next copy.
**Alternatives.** `onDismiss` (removes only after the slide). Queue entry ids in `PlaybackState` (a wider change for the same result).
**Consequences.** No deprecated API; dragging back after half way still removes, as before.
