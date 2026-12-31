# 0175: The public repository holds no detail of private machines

Date: 2026-12-31 · Status: proposed

**Context.** The repository is public. It named the owner's machines, addresses and where things are kept.
**Decision.** No detail of private machines is committed: host names, addresses, user names, home folders, serial numbers, service names, schedules or backup places. Operating notes live outside the repository. Scripts read such values from a git-ignored `scripts/local.env`. `scripts/check-private.sh` stops a push that holds one.
Accepted ADRs may be edited to remove such detail; a decision, its reasons and its measurements stay.
**Alternatives.** A private repository: the code is meant to be public. Superseding the ADRs: the old text would keep the detail.
**Consequences.** Whoever runs a server writes their own notes; `docs/library-server.md` says only what the app needs from it.
