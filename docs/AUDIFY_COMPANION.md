# Audify Companion

## Purpose
An optional virtual pet that gives listeners a friendly in-app companion without distracting from music playback.

## Locked decisions
- **Placement:** Home, Full Player and Mini-player.
- **Unlocking:** A starter selection is free; additional pets and customizations unlock through cumulative listening milestones.
- **Interaction:** Advanced interactions and distinct pet personalities.
- **Art direction:** A mix of pixel art and cartoon styles.
- **Floating overlay:** Deferred; not part of the initial release.
- **App version:** Do not change `versionCode`, `versionName` or release metadata for this feature.

## Experience
- Idle behaviours: blink, stretch, sit, sleep, look around and perform personality-specific animations.
- Music reactions: dance during playback, relax when paused, and react to track changes.
- Beat-synchronised reactions are allowed only when reliable playback timing or audio-analysis data is available; never simulate unsupported beat detection.
- Interactions: tap reactions, long-press options, drag within supported in-app areas, and small pet-specific play activities.
- Pets may have calm, energetic, playful or other distinct personalities.
- Proposed collection: cat, dog, fox, rabbit, penguin and bear. These are ideas, not a claim that ANeko ships all these species; use verified assets or create original ones.

## Placement
- **Home:** Small companion area that does not obstruct shelves or navigation.
- **Full Player:** Larger companion presentation near the artwork or in a dedicated area.
- **Mini-player:** Compact, low-cost animation.
- **Settings:** Companion management, collection and behaviour controls.
- **Overlay:** Future optional Android feature, with permission, lifecycle and battery considerations; excluded from the first implementation.

## Collection and settings
- Persist selected pet, pet name, unlocked pets, skins, accessories and milestone progress locally.
- Unlocks are based on cumulative listening, not forced daily streaks or punitive mechanics.
- Provide enable/disable, pet selection and naming, collection/locked-pet view, skins/accessories, animation intensity, reaction sensitivity, per-surface visibility and battery-saving controls.
- Avoid paid currency and avoid interrupting playback with reward prompts.

## Technical plan
1. **Audit:** Inspect Audify navigation, Home/player/mini-player architecture, playback state/events, animation conventions and dependencies. Inspect ANeko source and each asset's licence before reuse.
2. **Foundation:** Add a dedicated Companion model, pet/asset registry, animation state machine, settings and local persistence.
3. **Animation:** Build a lightweight sprite animation system supporting both art styles, idle loops and personality profiles.
4. **Playback integration:** React to play, pause, resume and track changes. Add beat reactions only when supported by a reliable signal.
5. **Surfaces:** Integrate the same Companion system into Home, Full Player and Mini-player; do not create separate pet state per screen.
6. **Collection:** Implement pet selection, naming, milestones, skins, accessories and persistent progress.
7. **Validation:** Test lifecycle/process recreation, playback transitions, persistence, all three surfaces, reduced motion, battery/performance and regressions to existing playback/navigation.

## Performance and accessibility
- Companion is optional and must never block, delay or change audio playback.
- Pause or reduce animation when hidden, backgrounded or battery-saving mode is enabled.
- Respect reduced-motion preferences and provide a way to disable animation or the feature entirely.
- Keep Mini-player rendering especially lightweight; avoid unnecessary timers, polling and audio processing.

## ANeko reuse and licensing
Reference project: https://github.com/pass-with-high-score/ANeko

Reuse compatible ANeko code/assets only after checking the exact upstream revision and asset provenance. ANeko is LGPL-2.1; if its code is incorporated, comply with applicable licence requirements, including notices and source-availability obligations for covered modifications. Verify licences for individual pet artwork separately. Attribution alone is not a substitute for licence compliance. Prefer original Audify assets where suitable ANeko assets are unavailable or incompatible.

## Definition of done
- Companion can be enabled/disabled without affecting playback.
- The same active pet and state appear consistently on Home, Full Player and Mini-player.
- Pets have distinct idle behaviours, personalities and supported playback reactions.
- Selection, naming, customization and unlock progress survive app restarts.
- Milestones and locked/unlocked states are accurate.
- Animation is performant, respects reduced motion and offers battery-saving behaviour.
- Existing player, navigation and playback tests pass.
- No floating overlay is shipped in the initial implementation.
- No app version or release metadata is changed.
