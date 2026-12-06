# Persistent Member Since Date

**Goal:** Keep the user's original membership/listening start date stable across app updates and data migration.

**Requirements:** Store the date as explicit account/profile metadata; include it in backup and restore; preserve it through restart, import, history pruning and device migration.

**Constraints:** Never derive it from the oldest currently retained listening record. For legacy data without a stored date, use a documented, deterministic migration fallback and do not overwrite a known date.
