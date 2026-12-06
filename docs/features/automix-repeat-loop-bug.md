# AutoMix End-of-Track Repeat Bug

**Goal:** Fix the reported end-of-track replay that delays or prevents an AutoMix transition.

**Requirements:** Reproduce and trace the transition state across foreground/background playback, buffering and track changes; ensure each track advances once and the next track starts at the intended transition point.

**Constraints:** Do not regress normal playback, seek, repeat-one, shuffle, Bluetooth controls or queue behaviour. Test the reported Android context: background playback, Bluetooth headphones, mobile data and Low quality.

**Reference:** [BitChord issue #1701](https://github.com/kushagrasinghx/BitChord/issues/1701)
