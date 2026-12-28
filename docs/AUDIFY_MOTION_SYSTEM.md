# Audify Motion System

## Goal

Create one coherent motion language across Audify Phone, Android TV, and Wear OS. Motion should make navigation, playback, and interactions feel responsive and intentional—not add animation for its own sake.

## Current state

Audify already has useful motion primitives, including shared phone motion tokens, press and icon interactions, navigation transitions, TV focus motion, and platform-native Wear OS gestures. The main issue is fragmentation: timings, easing, transition patterns, and reduced-motion handling are defined and applied through several independent code paths.

## Direction: Audify Motion 1.0

Centralize the motion contract while preserving platform-specific behavior:

- **Motion tokens:** shared duration, easing, spring, distance, and scale definitions.
- **Navigation motion:** consistent forward/back, tab, screen, dialog, and sheet transitions.
- **Component motion:** reusable press, toggle, selection, expand/collapse, and feedback interactions.
- **Music motion:** coordinated artwork changes, player expansion, queue updates, lyrics, and playback-state transitions.
- **Accessibility motion:** consistently respect the app's reduced-motion setting and relevant system accessibility preferences.

Suggested timing tiers are starting points, not rigid rules: instant (0 ms), quick (120 ms), standard (200 ms), navigation (280 ms), and expressive (380 ms). Choose the shortest duration that communicates the state change clearly.

## Rollout

1. **Foundation:** define the shared tokens and reusable motion APIs; document platform-specific adaptations.
2. **Phone:** apply the system across navigation and major surfaces—Home, Explore, Search, Library, artist/album pages, Player, mini-player, lyrics, Settings, downloads, dialogs, and sheets.
3. **TV:** align timings and transition semantics while retaining focus-aware scaling, elevation, and remote-control feedback.
4. **Wear OS:** align motion principles while preserving native swipe navigation, compact layouts, and system animation preferences.
5. **Validation:** test forward and reverse transitions, rapid input, playback continuity, reduced motion, and performance on each target.

## Principles and completion criteria

- Reuse established motion instead of layering competing animations onto existing components.
- Keep transitions predictable and directionally consistent; Back should reverse the navigation relationship naturally.
- Never delay playback, block input, or make essential content wait for decorative motion.
- Keep motion subtle, purposeful, and appropriate to each form factor.
- Reduced-motion behavior must be consistent across screens and platforms.
- Avoid dropped frames, unnecessary recomposition, and animation-driven state bugs.

The work is complete when the major app flows use the shared motion contract, platform-specific interactions remain natural, accessibility preferences are honored, and builds plus targeted regression checks pass for Phone, TV, and Wear OS.

## Implementation progress — 28 December 2026

### Implemented in the current local worktree

- Shared semantic duration tiers and a tested 300 ms blur-text reveal token.
- Keyed list-item motion on Library, Explore, Search, Listening History, Local Music, and Smart Playlists.
- Reduced-motion handling for the Home heading blend, detail action reveals, sort-menu indicator, player drawers, lyrics-offset sheet, and Mix View popup.
- TV recognition now uses a finite listening-state scale response rather than a perpetual pulse, and its state transition respects the TV reduced-motion preference.
- Existing TV focus and Wear OS motion remain platform-specific; Wear OS artwork, press, and volume transitions already respect the system animator scale, and buffering animation is disabled when system animations are off.
- Shared cover-flight and cover-bound transitions respect the app reduced-motion preference.

### Validation completed

- `:sharedUi:jvmTest` passed.
- `:app:compileProdDebugKotlin` was force-run and **failed** on unrelated existing worktree errors: unresolved `R.string.bulk_playlist_add_summary` in `MainActivity.kt`, missing `SpotifyImporter.searchYouTubeMusicCandidates` in `SpotifyImportAlert.kt`, and `SongItem` parameter mismatches plus unresolved string symbols in `DetailScreen.kt`. These are outside the motion changes and need separate reconciliation.
- `:tv:compileProdDebugKotlin` passed.
- `:wearos:compileProdDebugKotlin` was checked and reported up-to-date; no Wear source was recompiled in that run.
- `git diff --check` passed.

### Still outstanding before calling the system complete

- Profile frame pacing and GPU cost on physical phone, TV, and Wear OS hardware.
- Exercise rapid tab changes, interrupted sheet dismissal, back gestures, and playback-track changes on devices.
- Continue auditing raw animation specs in the player controls, video surfaces, and older shared components; not every legacy animation has been migrated to semantic tokens yet.
- Confirm system animator-scale changes while Wear OS is already running, rather than only at composition time.

This is an implementation checkpoint, not a claim that all motion work is finished. No APK was built, and nothing was committed or pushed.