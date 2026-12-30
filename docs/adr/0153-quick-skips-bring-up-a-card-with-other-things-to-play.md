# 0153: Three quick skips bring up a card with other things to play

Date: 2026-12-30 · Status: proposed

**Context.** A burst of quick skips means he is looking for something, in the wrong mode. The scorer only softens them.
**Decision.** A card "Looking for something else?" shows in Now playing and above the mini-player. The burst is `BrowsingBursts` with `BurstRule`, over the last 5 minutes of the log, read again at each song. It offers up to 3 of: the other mixes (last played first), Discover, Rewind, Shuffle all, without what is playing, each started as from Home. Once per burst; gone after a choice, on close, after 30 s of one song or on a new queue. Two closes on one local day keep it away until the next (DataStore). `HelperConfig` holds the numbers. The card writes nothing to the log.
**Alternatives.** A second burst rule in the player: two answers to one question. A dialog or a notification: interrupts. A card inside the Now playing list: off screen, or it pushes rows under his finger.
**Consequences.** In Now playing it covers the bottom of the queue while it shows. What was offered is forgotten when the process dies.
