# Audify 1.9.6 (48)

**Release status:** GitHub draft. The refreshed phone, Android TV and Wear OS APKs are built from the validated 1.9.6 source and are being staged for draft-release replacement.

Audify 1.9.6 consolidates the recognition, playback, library, Replay, settings and reliability work delivered since 1.9.5.

## Recognition

- Added Shazam-powered recognition from the Search tab, with Recognition History.
- Recognition attempts run progressively at 2, 3, 5, 8 and 12 seconds. The first valid result is displayed immediately and capture stops; it no longer waits for the full recording window.
- Recognition results and history support opening the matched track in Audify from its artwork and opening the artist page from the artist name.
- Recognition result navigation now returns to the Shazam-ready screen before leaving Search; starting another recognition requires tapping the recognition control again.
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
- Fixed player audio-quality metadata visibility so codec, sample-rate, bitrate and quality labels obey **Show player audio status**.
- Hardened upgrade preference handling: first-install defaults are not seeded over an updated installation, and an existing explicit high-performance choice is preserved even when older builds lack the newer migration marker.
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
- Phone, Android TV and Wear OS production packages are provided as universal, ARM64, ARMv7 and x86_64 APKs, each verified against the approved Audify signing certificate.
- Validation for this follow-up: phone, Android TV and Wear OS production release builds completed; phone, TV, Wear OS and shared-module unit tests passed; production lint completed with zero errors. All twelve APKs were checked for package ID, versionCode/versionName and the approved production signing certificate. Upgrade/reinstall onboarding and settings migration have regression tests.
- The release build uses compressed native-library packaging across the phone ABIs. This reduces download size; it does not imply an equivalent reduction in installed storage.
- Social-domain/server design work and Worker CI changes are groundwork only; they are not shipped social features or a production Worker deployment.
