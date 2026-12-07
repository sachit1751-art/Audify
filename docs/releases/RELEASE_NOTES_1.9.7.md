# Audify 1.9.7

**Release notes — 1.9.7**

## Interface consistency and navigation

- Standardized large page headings across Explore, Library and mood-category browsing while preserving the branded Home heading and established navigation layout.
- Unified press feedback for Home section actions, player controls, page back buttons and the top-bar account action. Existing touch targets, control positions, click actions and haptics are preserved.
- Audited media-card interactions across Home, Explore, Library and Search. Existing shared press feedback, long-press menus and card-specific immediate-press treatment are retained rather than replaced with a conflicting gesture model.
- Aligned artist and album detail shelf transitions with shared motion timing and easing tokens. Explore mood-category navigation continues to use the shared category transition and reduced-motion preference.
- Improved accessibility announcements for shared empty and error messages using polite live-region semantics. Existing retry actions and screen-specific recovery behaviour remain unchanged.

## First-run experience

- Added a first-launch welcome screen with an animated shifting RGB gradient and an onboarding flow for listener name, audio quality, catalogue provider and account sign-in.
- Added a replay entry point for the setup flow in Advanced Options.
- Kept onboarding limited to genuinely fresh installs; updating an existing installation does not unexpectedly restart setup. Added regression tests for fresh-install versus upgrade detection.
- Removed the nonfunctional artist-picking step, replaced the drawn Spotify mark with the actual Spotify logo, and rebuilt the final setup summary around the saved sound and catalogue choices.

## Settings and provider identity

- Standardized Settings row icon slots and vertical alignment, including multi-line descriptions and provider artwork.
- Added official-style JioSaavn and YouTube Music logos to source and provider-selection rows while keeping their artwork at a consistent size.
- Replaced the YouTube Music SVG resource with a PNG resource to avoid Android's unsupported SVG decoding path that caused Settings to crash.

## Spotify integration

- Connected Spotify Canvas authentication to the normal in-app Spotify sign-in flow. Audify captures the session cookie and obtains the web-player bearer automatically; separate manual `sp_dc` entry is no longer required.
- Updated Canvas status text in Settings and removed the obsolete manual-token setup screen and controls.
- Refined Spotify Home's “Made for you” response so batched recommendations render as individual vertical picks while other shelf types retain their multi-card layout.
- When Spotify is the selected Home catalogue, the Library tab now shows playlists from the connected Spotify account instead of the YouTube Music library.
- Spotify Canvas is now preferred automatically whenever a Spotify session is connected. Spotify search results are checked against the requested track, artist and available album metadata before their Canvas is accepted, and provider-specific cache keys prevent an older third-party clip from overriding Spotify's result.

## Search and shared screens

- Restored the three-way segmented Search source selector (YouTube, Library and Add-ons) to its previous position below the Search top bar.
- Refined mixed Search results with a horizontal playlist-card shelf and restored the standard song-row interaction for the promoted top track.
- Updated shared desktop Home and Search screen behavior alongside the Android navigation changes.
- Updated localized strings and regression coverage affected by the Settings, Spotify and onboarding changes.

## Updates, storage and loading

- Simplified the update prompt to one primary action for each state, removing duplicate release-page and secondary actions.
- Start the audio-cache index scan when Storage settings are opened, so usage details can populate even before playback has initialized the cache.
- Keep a previously loaded Library visible during refresh and publish Library sections as their parallel requests complete, rather than waiting for every shelf before showing anything.

## Recognition and Spotify

- Reworked the recognition listening indicator into a compact six-bar waveform with an intentionally irregular profile. Its movement follows microphone input rather than relying on a generic looping pulse.
- Bound Spotify Home cache entries to the active Spotify session identity so cached shelves are not reused across account changes.
- Bounded Spotify playlist paging for Home shelves while preserving full-library paging where the complete playlist collection is requested.

## Playback, privacy and dialogs

- Added a persisted vocal-reduction strength control for Karaoke Mode. The control adjusts centre-channel reduction; it is not AI stem separation and cannot remove every vocal or preserve every centre-positioned instrument perfectly.
- Strengthened Incognito Mode guards for search history, listening statistics and local-library play records so new activity is not recorded while Incognito Mode is active. Existing saved history is not automatically erased.
- Replaced translucent/blurred shared account-alert surfaces with solid, theme-aware backgrounds for more readable dialogs, including YouTube Music synchronization.
- Reviewed Network Usage reporting: it continues to show per-app sent, received and total byte counters where Android exposes them. These counters are not a separate Wi-Fi-versus-mobile breakdown.

## Validation

- The Settings SVG crash was reproduced from Android logs, traced to Compose resource decoding, and fixed by shipping the YouTube Music logo as a PNG.
- Release version metadata is 1.9.7 (versionCode 49).
- `:app:compileProdReleaseKotlin` and `:app:testProdDebugUnitTest` completed successfully for the implementation changes.
- `:app:assembleProdRelease` completed successfully; production APKs were generated for ARM64, ARMv7, x86_64 and universal targets.
- The current production APK has not been installed or runtime-tested on a device. The previous 1.9.6 production ARM64 APK installed and launched on a Realme RMX3950 test device; full Settings navigation still needs device-level confirmation.
