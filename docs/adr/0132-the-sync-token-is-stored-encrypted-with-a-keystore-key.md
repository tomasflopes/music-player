# 0132: The sync token is stored encrypted with a Keystore key

Date: 2026-12-19 · Status: proposed · Extends 0125

**Context.** Each phone has a bearer token for the mini (ADR 0125). The owner pastes it from the vault into Library sync. The app's data is backed up with `run-as tar` to the MacBook, so a token in plain DataStore would sit in every backup.

**Decision.** `KeystoreSyncTokenStore` encrypts the trimmed token with AES-256-GCM. The key lives in `AndroidKeyStore` under the alias `library-sync-token`, with no user authentication and randomized encryption required. The IV and ciphertext are stored Base64-encoded in the separate `sync` DataStore file. The plain token is never written, logged, shown or put in `toString`. The screen shows only whether a token is saved.
**Failure.** `read()` returns null when decryption fails (a restore to another device or key, a cleared key, corrupt data). The worker then reports "not configured" and the owner pastes the token again. `clear()` removes the stored value and may leave the key.
**Rejected.** Plain DataStore: the token would be readable in every backup.
**Consequences.** A backup restored onto another device loses the token by design. The emulator and the phone both have a Keystore, so the same code runs in tests.
