# iOS playback engine decision

**Status:** CP2 architecture decision; implementation and capability parity are not yet proven.

## Decision

Use Apple's AVFoundation audio stack as the native iOS playback foundation, behind the existing platform-neutral Audify playback contract. Do not port Android Media3 or `PlaybackService` to Kotlin/Native.

The implementation is a deliberately hybrid AVFoundation design:

1. **Transport and ordinary media playback:** start with `AVPlayer` / `AVQueuePlayer` for supported remote and local file-based assets, subject to a source-format and authentication spike. `AVPlayer` is a transport controller for a single current asset; `AVQueuePlayer` supplies a native item queue, but neither becomes the owner of Audify's semantic queue, shuffle, repeat, restoration, or autoplay policy.
2. **PCM processing and advanced transitions:** use `AVAudioEngine`, `AVAudioPlayerNode`, and mixer nodes where Audify needs scheduled PCM, overlapping sources, gain curves, DSP, or custom processing. A source/decoder path must be demonstrated before claiming this can handle every existing Audify provider and format.
3. **Operating-system integration:** use `AVAudioSession` for playback category, interruptions, and route lifecycle; use MediaPlayer's Now Playing and remote-command APIs for lock-screen and external transport integration. These are adapters around the shared playback contract, not queue owners.

## Why this direction

- AVPlayer supports local and remote file-based media, including MP3 and HTTP Live Streaming, and exposes transport/time observation. It is the lowest-risk Apple-native starting point for ordinary playback and AirPlay-compatible media routes.
- AVAudioEngine is Apple's graph-based real-time audio system. Player nodes can schedule buffers or file segments, while mixers and audio units provide a path for overlapping PCM and processing that a transport-only player does not expose.
- AVAudioSession is the system boundary for audio behavior, interruption notifications, and route changes. The app must handle those lifecycle events explicitly and report the actual state.
- A hybrid avoids forcing every use case into one abstraction: AVPlayer for supported assets, and an engine/decoder pipeline only where PCM access is required. It also makes the cost of source compatibility explicit rather than assuming every Android stream URL is an AVPlayer-compatible asset.

## Alternatives considered

| Candidate | Strengths | Gaps for Audify | Decision |
|---|---|---|---|
| AVPlayer / AVQueuePlayer only | Native remote/local asset playback, transport observation, queue primitive, AirPlay integration | No exposed PCM graph for Audify's advanced DSP and sample-level transition pipeline; AVQueuePlayer is not the product queue | Not sufficient alone |
| AVAudioEngine only | PCM scheduling, mixers, real-time graph, built-in/custom processing | Requires a reliable decoder and buffering pipeline for every remote provider, local format, and download; more implementation and lifecycle complexity | Use for advanced processing, not as an unproven universal source loader |
| Third-party portable engine | Could reuse codecs or DSP across platforms | No current candidate has passed repository, Kotlin/Native, ABI, licensing, format, background, and device review | No dependency selected |

## Required proof before the full playback port

- Build a source compatibility matrix for YouTube Music, Spotify-backed sources, addon sources, local files, and downloads, including authentication/cookies, redirects, expiry, regional restrictions, and supported MIME/container/codec combinations.
- Prototype representative remote and local assets through the selected path. Verify seek, buffering, cancellation, and error recovery rather than testing only a public MP3 URL.
- Demonstrate two-source overlap and a controlled gain ramp through the PCM path before marking crossfade, gapless, or Automix as supported.
- Verify background playback, lock-screen metadata, remote commands, interruptions, Bluetooth/AirPlay/USB route changes, and restoration on a physical iPhone.
- Measure output format and sample-rate behavior. Do not claim bit-perfect or high-resolution output, codec support, spatial processing, or a specific transition capability without measured evidence.
- Reassess whether one source pipeline can feed both AVPlayer and AVAudioEngine without duplicating provider authentication and buffering logic. If not, select a single PCM pipeline only after decoder and provider compatibility are proven.

## Non-goals of this decision

- This does not port playback or change Android behavior.
- This does not declare any iOS parity registry item complete.
- This does not approve reduced feature scope. Any capability that cannot be implemented must be raised for an explicit product decision.
- This does not add a third-party playback dependency or copy external engine code.

## Apple references

- [AVPlayer](https://developer.apple.com/documentation/avfoundation/avplayer)
- [AVAudioEngine](https://developer.apple.com/documentation/avfaudio/avaudioengine)
- [AVAudioPlayerNode](https://developer.apple.com/documentation/avfaudio/avaudioplayernode)
- [AVAudioSession](https://developer.apple.com/documentation/avfaudio/avaudiosession)
- [Handling audio interruptions](https://developer.apple.com/documentation/avfaudio/handling-audio-interruptions)
