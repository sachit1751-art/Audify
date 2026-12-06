# AutoMix

**Goal:** Create smoother, musically compatible transitions between consecutive tracks.

**Requirements:** Use available tempo and key metadata to choose and time transitions; expose a clear enable/disable control and a predictable transition setting; work with local and supported streaming sources.

**Constraints:** Fall back cleanly when metadata or source capabilities are missing. Respect queue order, seek, repeat, shuffle, explicit track boundaries and user controls; never delay a track solely to force a mix.
