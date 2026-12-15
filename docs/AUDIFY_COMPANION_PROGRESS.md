# Pixel Cat Companion — Development Handoff

Last updated: 2026-12-14

## Current scope

Implement the first Audify Companion: one small pixel-art cat based on the user's white long-haired cat. Do not expand into other pet species or collection/progression systems until the cat is stable. No new image-generation calls; use the existing approved sprite artwork and the user's supplied cat photos as the visual reference.

## Product decisions

- Keep the companion visually small and integrated with Audify.
- Target sizes: navigation 34 dp, mini-player 32 dp, full-player 38 dp, welcome intro 56 dp.
- Paused/stopped: cat rests above the bottom navigation.
- Playing: cat moves above the mini-player/music bar.
- Full player: cat sits on the progress bar.
- Companion is enabled by default, with a persistent Settings toggle to disable it.
- Preserve the original glass navigation layout and all existing swipe/tap behaviour. Do not resize or rewrite `GlassNavBar` to place the cat.
- No commit or push without the user's approval.

## Existing implementation

- Branch: `feat/pixel-cat-companion`.
- Sprite resource: `core/app/src/main/res/drawable-nodpi/cat_companion_sheet.png`.
- Sprite sheet is 128×128 px, 4×4 cells, 32×32 px per frame. The previous resource was fully transparent; it was replaced with the existing non-transparent 4×4 artwork already created during earlier companion work. No new artwork was generated in this work session.
- `PixelCatSprite` now draws a single source cell with Compose `Canvas.drawImage`, explicit source offset/size and `FilterQuality.None`. Do not scale the whole atlas into the viewport.
- `PixelCatController` handles idle/yawn/sleep/wake, playback listening, periodic tail reaction, blinking, gaze, pet emotes and player enter/exit transitions.
- MainActivity ticks the controller only while the app is foregrounded and the companion is enabled (currently 250 ms cadence so short blink/transient states are not held for a full second).
- Settings key: `cat_companion_enabled`; default is `true`.
- Welcome intro is persisted using `cat_companion_intro_shown`.
- Non-glass navigation uses `FloatingBottomBar` for the paused cat and `MiniPlayer` for the playing cat.
- Glass navigation uses a sibling overlay in `MainActivity`; the original `GlassNavBar.kt` is intentionally left untouched. Paused cat is aligned to the bottom of the measured bar container; playing cat is aligned to its top.
- Full-player cat is rendered in `PlayerControls` near the progress slider.
- Full-player companion movement is driven by a target fraction on the scrubber; Compose animates the cat between targets at display refresh rate rather than moving it in 250 ms controller steps.
- Tapping any visible companion sprite triggers a deterministic playful-emote cycle, so the user can reach every tap emote instead of relying on a low-probability random roll.

## Recent fixes

1. Replaced the transparent sprite atlas with the existing valid 4×4 asset.
2. Fixed atlas rendering by cropping one 32×32 source frame instead of drawing all 16 frames.
3. Used nearest-neighbour filtering for crisp pixel edges.
4. Reduced the cat's sizes to the targets above.
5. Fixed the idle timer reset when opening the player, and reset the tail-wag schedule when playback starts.
6. New activity cancels stale transient poses; scrub gaze is clamped to the viewport range.
7. Added blink timing and animated jump/hop translation/scale.
8. Navigation visibility now follows playback: nav cat when paused, mini-player cat when playing.
9. Glass navigation integration is a sibling overlay so the cat does not participate in the bar's measurement or drag surface.
10. Corrected semantic pose mappings: player entry uses the stretch frame, wake uses sleepy, and progress rest uses bread/loaf mode rather than reusing the idle frame.
11. Added progress-bar wandering: the cat starts near its current resting point, walks to a different randomized position, rests there for about 8–15 seconds, then wanders again while playback is active. The path stays within 12–88% of the seek-bar width.
12. The walking pose has a small step/bob animation; the cat's position is animated independently of the seek slider, and tapping/scrubbing interrupts the walk at the cat's current rendered position.
13. Made the full-player and mini-player cats tappable, not only the paused navigation-bar cat.
14. Tap emotes now cycle through Blep, Paw Wave, Surprised, Bread Mode, Stretch, Impatient, Sleepy and Music Dance. Dance lasts 5.2 seconds with a repeated sway/bounce animation.

## Tests and build

Latest successful command:

```powershell
.\gradlew.bat :sharedUi:jvmTest :app:assembleDevDebug -x minifyDevDebugWithR8 -x lintVitalAnalyzeDevDebug -x lintVitalReportDevDebug -x lintVitalDevDebug --console=plain
```

Result: `BUILD SUCCESSFUL`. `:sharedUi:jvmTest` completed successfully: 89 tests, 0 failures, 0 errors, 0 skipped (15 controller tests). `git diff --check` is clean. The APK is `core/app/build/outputs/apk/dev/debug/app-dev-arm64-v8a-debug.apk` (arm64 debug APK, about 53.7 MB).

The build command above skips the DevDebug R8 minification task to keep iterative builds practical; a full minified/release-equivalent build has not yet been run for this latest state.

## Device verification status

- The connected OPPO device received a DevDebug install during this pass and launched successfully without a new fatal exception.
- A screenshot confirmed the full-player cat appears on the progress slider after the latest source-frame renderer. The cat was initially at the centre; the new wander movement could not be conclusively inspected because the phone switched to WhatsApp while ADB verification was in progress.
- Final glass-navigation placement, paused/playing handoff, tap-emote sequence and the animated progress-bar walk have **not yet been conclusively visually verified on the latest APK**. The user was actively using the phone, so stop ADB interaction rather than disrupting their foreground app. Ask them to inspect the current build or re-test when the device is available.
- Do not change `GlassNavBar.kt` to force the cat into view. Inspect the MainActivity overlay scope/visibility and bitmap CompositionLocal first.

## Known limitations / next work

1. Confirm the cat is visible in the actual GlassNavBar branch with the setting enabled. Verify paused nav position and playing mini-player position separately.
2. Confirm the full-player cat sits on (not above or over) the progress bar after the latest `-19.dp` adjustment.
3. Verify navigation taps/swipes and player gestures with the cat enabled; confirm the cat's clickable hit area is limited to the sprite.
4. The 16 distinct atlas cells are now all represented by `PixelCatPose`; several semantic transition poses still intentionally reuse related cells (tail-wag currently shares the dance cell, and hop shares alert). A dedicated tail-wag sprite frame is not present in the current atlas.
5. Add a proper tail-wag frame and track-change reaction only after valid artwork is available.
6. Add the requested rare/secret emotes after naming them with the user before implementation; proposed names/triggers have not yet been approved.
7. Test the welcome intro and ensure the 56 dp cat does not cover onboarding or controls.
8. Re-install the latest APK and verify progress-bar walking, tap emotes, glass-nav visibility and gesture passthrough when the phone is available.
9. Run a full minified build and inspect the final diff before considering a commit.

## Safety rails

- Never change existing playback controls, navigation measurements, swipe routing or `GlassNavBar.kt` unless a separate confirmed bug requires it.
- No large cat; keep the sizes above unless the user explicitly changes them.
- No image generation. No placeholder sprite sheets.
- Keep missing/invalid art from crashing the app.
- Do not claim device verification unless the actual screen has been inspected after installing the current APK.
- Do not commit or push without explicit approval.
