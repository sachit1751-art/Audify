# Audify 1.9.6 (48)

**Release status:** GitHub draft; refreshed production APKs are attached and verified. Publication remains pending manual review.

Audify 1.9.6 focuses on playback reliability, lyrics, Home feed stability, local downloads, and settings usability.

## New highlights

- Added Shazam-powered song recognition. Open the **Search** tab and tap the waveform/recognition icon in the top bar; Audify listens and shows the identified track. Open **History** from the recognition screen to revisit previous matches.
- Recognition results and Recognition History now let you tap album artwork to find and play the track in Audify, or tap the artist name to open that artist's page.
- Recognition now submits progressively earlier match attempts at 2, 3, 5, 8 and 12 seconds; the first valid Shazam result is shown immediately and capture stops instead of waiting for the full recording window.
- Tightened Recognition History spacing and artwork sizing, and simplified the recognition header so the history action is available from the top bar.
- Replay story sharing now uses the actual rendered story screen being viewed, preserving that page's live layout, artwork and listening data in the saved/shared image.
- Fixed Replay story backgrounds to extend edge-to-edge behind system bars while keeping text and controls inside safe areas, removing the visible top and bottom shading seams.
- Refined the top-artist story into a responsive editorial artwork panel, reduced oversized title scale, and removed the duplicate circular portrait treatment.
- Removed the listening-summary CSV save/share actions from Replay; Replay sharing remains image-based.

## Playback and lyrics

- Fixed lyric-line overlap affecting variable-height scripts, including Arabic-script lyrics, while preserving the karaoke highlighting and lyric presentation.
- Kept manual lyric browsing active until the listener explicitly selects **Back to current line**. Returning to the current line resumes automatic lyric following; changing tracks resets the browsing state.
- Improved player-control contrast against artwork-derived backgrounds so controls and inactive lyric lines remain legible.
- Added a Playback setting to turn manual next/previous crossfade off; when enabled, track skips use the crossfade transition.
- Restored the Skip Segment editor's playable-range controls and retained the selected in/out points through playback transitions.
- Removed the duplicate artwork layer inside the lyrics panel so the player backdrop can continue behind the lyrics without a separate hard-edged panel.

## Home feed and Library

- Fixed provider **Quick Picks** being mistaken for Audify's local **My Speed Dial** shelf, including translated provider shelf titles.
- Preserved Quick Picks when the Home feed's **Hide videos** filter is enabled; provider shelf items can be classified as videos internally even though the shelf is a music recommendation shelf.
- Kept the pinned-playlist grid visible when older or custom Library layouts contain a hidden-state flag for that slot.
- Added regression coverage for Quick Picks shelf identification and ordering.

## Local music and downloads

- Included Audify-downloaded tracks in the Local Files scan, including the downloaded collection when broad device-music access is unavailable.
- Combined downloaded tracks with scanned device music while de-duplicating entries.
- Improved local download handling and playlist persistence so local tracks retain their local identity rather than being treated as provider catalogue uploads.

## Downloads settings and appearance

- Clarified the two separate automatic-download settings: **Download songs as you like them** and **Keep Liked Music downloaded**.
- Improved settings-row title wrapping, spacing, and switch alignment for narrow screens and long labels.
- Reduced excess vertical spacing between Settings groups, including Playback and Downloads, for a more compact and consistent settings layout.
- Restored subtle horizontal section dividers consistently across Settings groups.
- Clarified the manual next/previous crossfade switch description, including the difference between blended and immediate track switching.
- Fixed the Sources settings row width constraints so provider status labels and controls remain inside the available layout on narrow screens.
- Kept the YouTube Music sign-in WebView resource cache between login attempts instead of clearing it on every visit, reducing avoidable initial sign-in loading while retaining scoped Google account-cookie handling.
- Used Audify's existing Liquid Glass renderer for settings groups only when Liquid Glass is enabled and the device supports it; otherwise the normal surface remains in use.

## Library, History and Replay refinements

- De-duplicated local playlist entries during load, save, import and merge while preserving playlist order.
- Removed the unwanted black row surface from History song tiles.
- Kept Settings surface colours stable when Liquid Glass is enabled; the effect is limited to the settings groups rather than tinting the whole Settings page.
- Removed the Replay device-counting footer and formatted listening duration using minutes, hours and days where appropriate.
- Removed the special search-only song-row playback treatment so song rows use consistent current-track styling throughout the app.

## Reliability audit fixes

- Preserved local playlist tracks during backup restore even when they have no provider video ID; local URI/path identity now supports deduplication and removing the correct track.
- Included local playback identity and media metadata (URI, path, date-added/date-modified and track number) in backup round-trips, while keeping older backups compatible.
- Prevented a blocked legacy audio-cache migration from deleting the only remaining copy of offline tracks.
- Added `.dsf` and `.dff` to local audio file discovery.
- Added regression coverage for playlist identity, backup metadata restoration, DSD file discovery and cache migration safety.
- Added the missing transport/model dependencies required for the shared recognition source set to compile on the TV target; the working Shazam recognition implementation itself was not modified.

## Automix

- Fixed model-readiness checks and interrupted-download cleanup from deleting the installed `beat_this_int8.onnx` model.
- Added visible Automix model download progress and readiness status in Settings.

## Build and validation status

- Android version: **1.9.6 (versionCode 48)**.
- Refreshed all four phone APK variants (universal, ARM64, ARMv7 and x86_64), plus the universal Android TV and Wear OS APKs from the same source commit.
- All six refreshed APKs report the expected package ID and version and verify against the approved Audify signing certificate (SHA-256 `4bde8155328a9a8659ce6b75d1a0df2e4811c0ccdc555a52ccb3df2a4be94e21`). SHA-256 checksums are attached as `SHA256SUMS.txt`.
- Android unit tests for app, TV and Wear OS, plus shared and shared UI JVM tests, completed successfully in the local release validation run.
- Release packaging and R8 completed for phone, TV and Wear OS. The production `lintVital` gates passed; the broader `lintProdRelease` report still contains seven errors (recognition microphone permission annotation, local-media indentation, Compose locale observation and four untranslated Automix status strings) and 65 warnings. These broader lint findings are recorded rather than represented as a clean lint run.
- Production release APKs were built with compressed native-library packaging while retaining all three ABIs.
- Verified APK download sizes against the preserved pre-compression 1.9.6 artifacts:

  | Variant | Previous | Current | Saved |
  |---|---:|---:|---:|
  | Universal | 170.24 MiB | **85.08 MiB** | 85.16 MiB (50.02%) |
  | ARM64 | 74.66 MiB | **44.07 MiB** | 30.59 MiB (40.98%) |
  | ARMv7 | 59.43 MiB | **41.94 MiB** | 17.49 MiB (29.43%) |
  | x86_64 | 84.00 MiB | **47.13 MiB** | 36.87 MiB (43.89%) |

- All 45 native-library entries in the universal APK are compressed. The APK retains the Android `extractNativeLibs` install-time extraction behavior, so this primarily reduces download size; it does **not** promise an equivalent reduction in installed storage.
- Compared with the preserved pre-compression APKs, each variant has the same ZIP entry set and the same native-library paths; no APK entries were missing or added. All three ABIs retain 15 native libraries each. APK signatures verify with APK Signature Scheme v2, and the certificate SHA-256 matches the pre-compression build. Package identity remains `com.music.audify`, version **1.9.6 (48)**.
- The universal APK's largest remaining payloads are ONNX Runtime, Discord SDK, Conscrypt, FFmpeg, DEX files and bundled Wear OS APK. These are retained because they provide existing features or runtime components. No duplicate large font/image/native-resource hashes were found in the inspected APK entries.
- `:sharedUi:jvmTest`, `:app:compileProdReleaseKotlin` and `:app:assembleProdRelease` completed successfully in the release build invocation; the first two tasks were up-to-date. Release packaging, resource shrinking and R8 completed.
- Installed the universal production APK over the existing Audify installation on the connected RMX3950 using `adb install -r`; package/version metadata verified as `com.music.audify` 1.9.6 (48), and the launcher activity invocation returned successfully. This confirms installation and launch dispatch only; playback, recognition, native-library runtime behavior and crash-free operation have not yet been fully acceptance-tested on-device.

## Not included as shipped app features

- The merged social-domain work and Phase 1 server design are groundwork/documentation, not a completed social backend or user-facing social feature release.
- Worker CI changes improve automated checks; they do not mean a production Worker deployment occurred as part of this app release.
