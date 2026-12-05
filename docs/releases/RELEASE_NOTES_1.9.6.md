# Audify 1.9.6 (48)

**Release status:** GitHub draft. The existing 1.9.6 release assets remain attached; this follow-up is a local test build and does not publish or replace those assets.

Audify 1.9.6 consolidates the recognition, playback, library, Replay, settings and reliability work delivered since 1.9.5.

## Recognition

- Added Shazam-powered recognition from the Search tab, with Recognition History.
- Recognition attempts run progressively at 2, 3, 5, 8 and 12 seconds. The first valid result is displayed immediately and capture stops; it no longer waits for the full recording window.
- Recognition results and history support opening the matched track in Audify from its artwork and opening the artist page from the artist name.
- Simplified the recognition header and refined Recognition History spacing and artwork sizing.

## Player, playback and lyrics

- Added the artwork-anchored mesh backdrop to the default fullscreen player. Its colour field continues from the artwork's lower edge; the prepared blur remains available for lyrics, queue and fallback states.
- Improved player-control contrast over artwork-derived backgrounds.
- Added a Playback setting to disable manual next/previous crossfade; the setting description distinguishes blended skips from immediate switching.
- Fixed lyric-line overlap for variable-height scripts, including Arabic-script lyrics. Manual lyric browsing now remains active until **Back to current line** is selected; track changes reset the browsing state.
- Removed the duplicate artwork layer inside the lyrics panel.
- Restored playable-range controls in the Skip Segment editor and preserved the selected in/out points through playback transitions.

## Replay

- Replay sharing now captures the actual rendered story page, preserving its live layout, artwork and listening data.
- Extended Replay story backgrounds behind system bars while keeping content within safe areas.
- Refined the top-artist story layout, title scale and portrait treatment.
- Removed CSV export, the device-counting footer and the special search-only song-row playback treatment. Listening duration now uses minutes, hours and days where appropriate.

## Home, Library and local music

- Corrected provider Quick Picks classification and preserved that shelf when **Hide videos** is enabled.
- Kept pinned playlists visible with older or custom Library layouts.
- De-duplicated local playlist entries during load, save, import and merge without changing playlist order.
- Included Audify downloads in Local Files scans, including when broad device-music access is unavailable; combined downloaded and scanned tracks without duplicates.
- Preserved local track identity and media metadata through backup/restore, including tracks without provider video IDs, while retaining compatibility with older backups.
- Prevented a blocked legacy audio-cache migration from deleting the only remaining offline-track copy; added `.dsf` and `.dff` discovery.

## Settings and sign-in

- Clarified the separate automatic-download settings and improved settings-row wrapping, spacing and switch alignment.
- Standardized subtle section dividers and compact group spacing across Settings; constrained Sources rows to the available width.
- Limited Liquid Glass rendering to eligible Settings groups when enabled, without tinting the entire Settings page.
- Retained the YouTube Music sign-in WebView resource cache between attempts to avoid unnecessary initial loading, while preserving scoped Google account-cookie handling.

## Automix and platform reliability

- Fixed model-readiness and interrupted-download cleanup so the installed `beat_this_int8.onnx` model is not deleted.
- Added visible Automix model-download progress and readiness status.
- Added the missing transport/model dependencies needed for the shared recognition source set to compile on the TV target. The working Shazam recognition implementation was not changed.
- Added regression coverage for Quick Picks ordering, playlist identity, backup metadata, DSD discovery and cache-migration safety.

## Version and release validation

- Android version: **1.9.6 (versionCode 48)**; package ID: `com.music.audify`.
- The previously attached phone, Android TV and Wear OS APKs were built from the 1.9.6 source and verified against the approved Audify signing certificate. Their existing checksums remain in `SHA256SUMS.txt`.
- The artwork-mesh follow-up compiled for JVM and Android release, and the production phone APK variants were rebuilt locally. The universal test APK verifies with APK Signature Scheme v2 and the approved signing certificate; package/version metadata remains `com.music.audify`, **1.9.6 (48)**.
- Validation for this follow-up: `:sharedUi:jvmTest` and `:app:testProdDebugUnitTest` passed (1,485 tests total, zero failures or errors). Production `lintVital` and release packaging completed successfully.
- The release build uses compressed native-library packaging across the phone ABIs. This reduces download size; it does not imply an equivalent reduction in installed storage.
- Social-domain/server design work and Worker CI changes are groundwork only; they are not shipped social features or a production Worker deployment.
