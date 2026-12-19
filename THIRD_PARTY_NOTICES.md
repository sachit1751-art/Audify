# Third-party source notices

##  MOTION lyrics renderer

The `core/app/src/main/java/com/motion/lyrics/` renderer is adapted from the
project: <https://github.com/rezapranata089-bit/>.

The upstream repository and this project are licensed under GNU GPL version 3.
The Audify adaptation retains the upstream implementation's attribution in the
source files and is distributed under the same license. The renderer is wired
to Audify's existing `LyricLine` timing model and player settings.

##  Home layout and elastic refresh adaptations

The Home layout persistence model/editor and elastic pull-to-refresh interaction
in `shared` and `sharedUi` are adapted from the  project:
<https://github.com/rezapranata089-bit/>.

These adaptations are distributed under GNU GPL version 3, consistent with
's upstream licence and Audify's project licence. The implementations
are integrated with Audify's existing Home shelf model, preferences and
Compose navigation rather than copied as standalone screens.

## Audire music recognition

The music-recognition implementation under
`core/app/src/main/java/com/music/audify/recognition/` and the recognition UI
in `core/app/src/main/java/com/music/audify/ui/screens/RecognizeScreen.kt` are
adapted from Audire: <https://github.com/alexmercerind/audire> (upstream
revision `410b816ea129df06b7c3c7b3f147165f15ac0b6a`). Audire is distributed
under GNU GPL version 3. Its copyright and attribution are retained in the
adapted source headers; the full licence is in `LICENSE`.

The native Shazam signature generator in
`core/app/src/main/rust/shazam-signature-jni/` is adapted from
<https://github.com/alexmercerind/shazam-signature-jni>, itself derived from
SongRec (<https://github.com/marin-m/SongRec>). The imported upstream revision
is `d0fbc1f610319d318ebf3579f1c0633d052b5129`. It is licensed under GNU GPL
version 3 or later. The corresponding Rust source, Cargo manifest/lockfile and
licence are included.

Recognition sends a short PCM audio sample to Shazam's discovery endpoint
for matching. Microphone permission is requested only after the user taps
Identify song. Captured audio is held in memory for the request and is not
persisted by Audify. The recognition-history store is separate from Audify's
playback history and playlists.

## Prism Sing / Spleeter vocal separation

The on-device vocal-separation pipeline under
`core/app/src/main/java/com/music/audify/playback/sing/` is adapted from
Prism: <https://github.com/Yigder/Prism> (Sing implementation). Prism is
licensed under GNU GPL version 3; this adaptation is distributed under the
same licence, consistent with Audify's project licence. Audify-specific
changes include integration with its Media3 playback decks, audio processor
chain, model download/store, and track lifecycle. The model archive is
downloaded from Prism's `models-v1` release and SHA-256 verified before use.

The best-part selection algorithm in
`shared/src/jvmSharedMain/kotlin/com/music/audify/data/lyrics/BestPart.kt`
is adapted from Prism's `BestPart.kt` and `BestParts.kt` implementation
(<https://github.com/Yigder/Prism>). The adaptation uses Audify's existing
Innertube client and synced-lyrics model; the surrounding player integration
and heatmap cache are Audify-specific.

## Redomi provider artwork

The provider logo artwork under core/app/src/main/res/drawable-nodpi/ic_provider_*.webp was copied from [Redomi](https://github.com/acszo/Redomi), which is distributed under GNU GPL version 3. The applicable licence is included in this repository as LICENSE. Provider names and logos are trademarks of their respective owners.
