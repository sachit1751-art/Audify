# AutoMix End-of-Track Repeat Bug

Track the reported bug where AutoMix repeatedly replays the final few seconds of a track before transitioning. The report also notes that AutoMix appears inconsistent on some tracks.

Reproduction context: playback continued in the background on Android, using Bluetooth headphones and mobile data with Low audio quality. Investigate transition timing, buffering/read-ahead and background playback state; verify reliable, gap-free transitions across tracks and network conditions.

Reference: [BitChord issue #1701](https://github.com/kushagrasinghx/BitChord/issues/1701)
