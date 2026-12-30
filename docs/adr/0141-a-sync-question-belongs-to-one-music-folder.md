# 0141: A sync question belongs to one music folder

Date: 2026-12-30 · Status: proposed · Amends 0137

**Context.** A waiting question was tied to the manifest only. Asked in folder A and answered after picking folder B, "Start sync" copied songs into B without asking about B.
**Decision.** `ConfirmationKey` puts the music root's `treeUri` in front of the manifest key. The engine uses it for the question and for both answers, so an answer from another folder asks again. The controller gives no pending decision while another folder is picked, and the screen then shows no numbers from that run.
**Kept.** The saved question is hidden, not deleted: going back to the folder shows it again. Field names and the report JSON are unchanged.
**Alternatives.** Clearing the question on a folder change: every way of picking a folder would have to do it, and going back would lose it.
**Consequences.** A question saved by an older build matches no folder; the next run asks again.
