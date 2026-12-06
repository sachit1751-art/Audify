# Spotify Two-Way Like Sync

**Goal:** Keep liked-track state aligned between Audify and Spotify when the user explicitly enables sync.

**Requirements:** Sync likes and unlikes in both directions; use reliable track matching, conflict handling, loop prevention and retryable offline writes; show connection and sync errors.

**Constraints:** Off by default. Respect Spotify permissions and API limits; never silently overwrite an unmatched track or couple like sync to play reporting.
