# 0152: An undo that can no longer do anything is withdrawn

Date: 2026-12-30 · Status: proposed

**Context.** The snackbar kept "Undo" after its action had stopped working: a steering swap or a dragged song after a new queue, a playlist removal after the playlist was deleted.
**Decision.** `UndoSlot.offer` takes a `usable` flow and `withdrawWhenUseless(id)` expires the offer on its first false; `UndoViewModel` runs it for the pending offer, so the snackbar goes away. Conditions: steering and queue removal need the same queue epoch; a move also needs the song still draggable back; a playlist removal needs the playlist. Amends 0046.
**Alternatives.** Each screen calling `expire` when it starts a queue: every new way to start one would have to remember it. A message after the tap: too late.
**Consequences.** A removed queue song is no longer put into a different queue. The next undoable action must say when it stops working.
