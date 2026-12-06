# Unlimited Listening History

**Goal:** Preserve the user's complete available listening history instead of silently truncating it to a rolling 36-month window.

**Requirements:** Retain all valid records during import, backup, restore, sync and normal operation; include older records in lifetime statistics and Replay; report malformed or rejected records explicitly.

**Constraints:** Do not silently delete, rewrite or duplicate history. Migrations must be backward-compatible and safe for existing users; large histories must not block startup or playback.
