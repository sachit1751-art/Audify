# Audify Companion — Implementation Specification

> **Implement this feature end-to-end in Audify.** This document is the source of truth for scope, behaviour, architecture expectations and acceptance criteria. Do not stop after a mock-up, proposal or isolated component. Audit the repository, implement every in-scope requirement, integrate it into the real app, test it and report any genuine blocker.

## 1. Product goal

Build **Audify Companion**, an optional interactive virtual pet that accompanies listeners inside Audify. It should add personality and a sense of company while keeping music playback, navigation, accessibility and performance as the priorities.

## 2. Non-negotiable decisions

| Decision | Required scope |
|---|---|
| Placement | Home, Full Player and Mini-player |
| Unlocking | Starter pets available immediately; additional pets/customizations earned through cumulative listening milestones |
| Interaction | Advanced: tap, long-press, drag where appropriate, pet activities and personality-specific reactions |
| Art direction | Mixed pixel-art and cartoon styles |
| Floating overlay | **Not in initial scope**; future phase only |
| App version | Do not change `versionCode`, `versionName`, release metadata or version labels |

Do not reinterpret these decisions, silently drop a surface, or substitute a static illustration for the interactive feature.

## 3. Required user experience

### 3.1 Pet states and animation
Implement a reusable animation/state system with, where assets permit:
- Idle: blink, look around, sit, stretch, yawn and sleep.
- Interaction: notice tap, react, play, become curious and return to idle.
- Playback: lively/dancing animation while playing; relaxed/resting animation while paused or stopped.
- Track transition: a brief, non-disruptive reaction when the current track changes.
- Lifecycle: pause or reduce animation when the pet is not visible, the app is backgrounded, or battery-saving behaviour applies.

Use deterministic state transitions and sensible idle variation. Avoid rapid random animation switching, excessive timers, busy loops or animations that compete with controls.

### 3.2 Music awareness
Use Audify's real playback/session state as the source of truth. Handle play, pause, resume, stop and track changes, including provider changes and lifecycle restoration where supported by the existing player architecture.

Beat-synchronised or audio-reactive behaviour is optional and conditional: implement it only if the app exposes a reliable, permitted timing/audio-analysis signal. Never claim beat detection or fabricate beat events. Do not capture, store or transmit raw audio for this feature.

Music reactions must never seek, pause, skip, change volume, alter the queue or otherwise control playback unless the user explicitly invokes an existing playback control.

### 3.3 Advanced interaction
- **Tap:** trigger a context-appropriate reaction.
- **Long-press:** expose pet actions/details without blocking standard accessibility actions.
- **Drag:** allow repositioning only within a safe, bounded area on supported surfaces; persist position only if it remains useful across layout changes. Do not let dragging intercept player controls.
- **Pet activity:** provide a small set of lightweight, optional interactions/animations. No separate full game is required.
- **Personality:** each pet definition can select its own idle weights, reactions, animation sets and temperament. Personality must be data-driven, not duplicated screen-specific code.
- Provide accessible labels, focus behaviour and non-gesture alternatives for essential actions.

## 4. Pets, art and collection

### 4.1 Initial collection
Design the system to support at least these proposed species: **cat, dog, fox, rabbit, penguin and bear**. These are Audify product choices, not a claim that ANeko already supplies all six. A pet is only considered available when valid, licensed animation assets exist. If a species has no cleared assets, create original artwork or clearly mark it as pending; do not ship broken or misleading placeholders.

Provide a starter selection immediately. Additional pets, skins, accessories and animation variations may be unlocked by cumulative listening milestones. Keep the pet catalogue extensible so new species and asset packs do not require rewriting player integration.

### 4.2 Mixed visual direction
Support both pixel-art and cartoon assets in one collection. Keep consistent presentation rules for scale, alignment, transparent padding, frame dimensions, animation speed and background treatment. Do not stretch sprites or mix incompatible frame timings. Prefer sprite sheets or another lightweight format already compatible with the project.

### 4.3 Customization
Users can:
- Select an unlocked pet and give it a name.
- Inspect available, locked and unlocked pets.
- Equip and unequip unlocked skins/accessories.
- See clear, accurate unlock requirements and progress.
- Return to the default appearance at any time.

Do not add paid currency, purchases, loot boxes, forced daily streaks, expiring rewards, punitive loss mechanics or intrusive reward prompts.

## 5. Listening milestones and progression

Use **cumulative eligible listening time** as the primary progression measure. Count only actual playback time reported by Audify's trusted playback/session layer; do not count paused time, buffering, duplicate callbacks, repeated lifecycle events or time when no track is playing. Avoid counting the same elapsed interval twice.

- Define milestone thresholds centrally in one configuration/registry, not scattered through UI code.
- Make unlock calculations deterministic and testable.
- Persist progress locally and restore it after app restart/process recreation.
- Grant each milestone once; repeated events must not duplicate rewards.
- Show current progress and the exact requirement for the next unlock.
- Do not make rewards dependent on a specific provider, account tier or network connection unless the existing app architecture makes that unavoidable and the limitation is clearly surfaced.
- Do not upload listening history or pet data to a server for this feature.

Choose sensible initial thresholds based on the existing app's UX conventions and document them in code. Keep them easy to adjust without changing progression logic.

## 6. Placement and UI requirements

Use **one shared Companion feature/state**, rendered appropriately in three locations. Do not create independent pet identities or progression state for each screen.

### Home
- Show a compact companion area that fits the existing Home design.
- Do not cover shelves, cards, navigation, loading/error states or important actions.
- Support a sensible empty/disabled state and a route to Companion management.

### Full Player
- Show a more expressive companion presentation near the artwork or in a dedicated available area.
- Preserve artwork, lyrics, queue, transport controls, gestures and existing player layout priorities.
- Pet interactions must not steal taps intended for playback controls.

### Mini-player
- Show a compact representation with simplified animation.
- Keep touch targets and existing mini-player navigation/playback actions intact.
- Use reduced animation work compared with the Full Player.

### Companion settings and collection
Add a discoverable Companion management entry in the existing Settings/navigation conventions. Include:
- Master enable/disable.
- Active pet selection and naming.
- Pet collection with locked/unlocked status and milestone progress.
- Skin/accessory selection and equipped state.
- Visibility toggles for Home, Full Player and Mini-player.
- Animation intensity or reduced-animation setting.
- Music reaction sensitivity/behaviour setting where meaningful.
- Battery-saving option.
- Clear explanation that floating overlay is not available in this phase.

Use Audify's established design system, typography, spacing, theme support, navigation patterns and localization approach. Add all user-facing strings to the appropriate resource/localization system; do not hardcode visible text in composables/views.

## 7. Settings, persistence and data model

Create a cohesive, testable domain model. Exact class names and storage technology must follow the repository's existing architecture. The model should represent:
- Pet identity/species, display name, personality and asset/animation references.
- Unlock state and unlock requirement.
- Equipped skin/accessories.
- Current active pet.
- Companion enabled state and per-surface visibility.
- Animation/reaction/battery preferences.
- Cumulative eligible listening progress and granted milestone IDs.

Persist user choices and progression using the app's established local persistence layer. Handle defaults, missing/corrupt values and schema evolution safely. Add migrations only if the selected persistence mechanism requires them. Never reset unrelated app settings or existing user data.

## 8. Architecture and integration rules

Before coding, inspect the actual repository and identify:
1. Home, Full Player and Mini-player entry points.
2. The authoritative playback state/event source and track identity.
3. Existing UI toolkit, animation utilities, design tokens and navigation patterns.
4. Existing settings and local persistence abstractions.
5. Existing test conventions, build variants and module boundaries.
6. ANeko source/assets and exact licence/provenance for anything considered for reuse.

Then implement the feature in the appropriate existing modules. Keep domain/progression logic independent from screen rendering. Prefer a shared state holder/repository and reusable pet renderer over three separate implementations. Follow current dependency-injection, lifecycle, coroutine/reactive-state and error-handling conventions.

Do not introduce a new framework, large dependency or parallel architecture when the project already has a suitable solution. Do not refactor unrelated areas. Preserve all existing playback/provider functionality and user customizations.

## 9. ANeko reuse, asset provenance and licensing

Reference: https://github.com/pass-with-high-score/ANeko

ANeko may be evaluated for reusable code, sprite formats or compatible assets; it is not a requirement to copy the whole app. Before importing anything:
- Inspect the exact upstream revision and its licence files/notices.
- Confirm each individual artwork/skin's provenance and licence; repository-level code licensing does not automatically prove every asset is reusable.
- Record required attribution and preserve applicable copyright/licence notices.
- If incorporating LGPL-2.1 code, comply with all applicable LGPL obligations, including relinking/replacement requirements and source availability for covered modifications as required by the licence.
- Keep licence notices and any required source/offer materials in the repository.
- Do not treat attribution alone as licence compliance.

If compatibility or rights are unclear, do not import that item. Use original Audify-created assets or a clearly licensed alternative.

## 10. Performance, battery, privacy and accessibility

- Companion is optional and must not delay app startup, playback start, seeking, track transitions or navigation.
- Do not run animation loops when the pet is off-screen or the app is inactive.
- Avoid polling playback state when a reactive event/state source exists.
- Avoid unnecessary audio analysis, network calls, wake locks, background services and battery-intensive work.
- Mini-player uses the lowest practical rendering cost.
- Respect system/app reduced-motion preferences; offer a way to reduce or disable animation.
- Ensure adequate contrast, touch targets, semantic labels and screen-reader access.
- Keep pet settings, names and progression local. No analytics, tracking, account linking, microphone access or raw audio collection is required.
- Fail safely: missing assets or animation errors must not crash screens or affect playback.

## 11. Explicitly out of scope for this implementation

- Floating/always-on-top Android overlay, overlay permission prompts or background pet service.
- A standalone game, social pet sharing, leaderboards or cloud synchronization.
- Purchases, subscriptions, paid currency, loot boxes or advertising.
- Mandatory beat detection or raw audio capture.
- Changes to existing audio providers, playback engines or unrelated app features.
- Any app version bump or release metadata change.

Keep the design extensible so a floating overlay can be considered in a separate future task, without building overlay infrastructure now.

## 12. Required implementation sequence

1. **Audit and plan:** inspect the repository, document integration points and asset/licence findings; identify risks before editing.
2. **Foundation:** implement domain models, pet registry, shared state, local settings and progression persistence.
3. **Animation and assets:** implement the reusable renderer/state machine, idle behaviours and personality configuration; add only cleared assets.
4. **Playback reactions:** connect authoritative playback and track-change events; implement reliable, testable reactions.
5. **UI integration:** add Home, Full Player and Mini-player presentations using the same shared state.
6. **Collection and settings:** add pet selection, naming, unlocks, customization, visibility and battery/accessibility controls.
7. **Verification and polish:** run formatting/static checks and relevant unit, UI and build-variant tests; fix regressions and inspect the final diff.

Do not stop after step 1 or deliver only a plan. Complete all steps that can be completed in the repository. If a real blocker prevents a requirement, finish the rest, identify the exact blocker and do not claim the blocked work is complete.

## 13. Testing requirements

Add tests appropriate to the project's existing test stack. At minimum verify:
- Playback state maps to the correct pet reaction.
- Track changes trigger one reaction, not duplicate reactions.
- Paused/buffering/stopped time does not increase listening progress.
- Duplicate callbacks and lifecycle recreation do not double-count time or rewards.
- Milestones unlock exactly once at the configured thresholds.
- Pet choice, name, equipment, preferences and progress persist and restore.
- Disabled/per-surface-hidden Companion does not render or animate on that surface.
- Reduced-motion and battery-saving modes reduce animation work.
- Missing/invalid assets fail gracefully.
- Tap/long-press/drag do not break player controls or accessibility.
- Existing playback, navigation and provider tests remain green.

Run the relevant project tests and compile/build checks for affected modules and variants. Report the exact commands and pass/fail results. Do not claim a test passed if it was not run or its result was unavailable.

## 14. Definition of done

The task is complete only when:
- All three required surfaces are integrated and use the same active pet/state.
- The user can enable/disable, select, name and customize pets.
- The starter collection works and milestone-based unlocks/progress are real and persistent.
- Idle, interaction and playback reactions work with licensed/verified assets.
- Settings and accessibility/performance controls work.
- No playback, navigation or existing feature regression is introduced.
- Tests and affected builds pass, or remaining failures are explicitly documented with cause.
- Licence notices and asset provenance are handled correctly.
- No floating overlay has been implemented.
- No app version or release metadata has changed.

## 15. Final implementation report

When finished, report:
1. What was implemented, grouped by architecture, UI, playback, collection and settings.
2. Key files/modules changed.
3. Assets reused or created and their licence status.
4. Tests/build commands run and exact outcomes.
5. Known limitations or blocked requirements.
6. Confirmation that floating overlay remains deferred and app version metadata is unchanged.

**Do the implementation, not just the documentation. Preserve unrelated user changes and keep the final diff limited to this feature.**