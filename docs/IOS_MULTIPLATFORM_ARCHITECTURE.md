# Audify Apple Platform Architecture

**Status:** CP5 portable contracts complete; CP6 Keychain and Apple HTTP transport foundations implemented, pending Apple CI/device verification
**Prepared:** 2026-12-24  
**Last updated:** 2026-12-25
**Development branch:** `platform/ios`  
**Base branch:** `main`  
**Base commit:** `2c0012a68e0660960fbea9011a0917d343e0f240`

This document records the approved architecture and branch rules for bringing Audify to Apple platforms while maintaining one product across Android and iOS. It is an implementation contract for subsequent checkpoints, not a claim that an iOS build or feature port already exists.

## 1. Product objective

Audify is one music product with Android and iOS implementations.

Android remains the reference implementation for existing product behavior. iOS must reach feature and behavior parity with Android: capabilities, settings, defaults, workflows, player behavior, data semantics, error handling, and relevant accessibility behavior must be represented on both platforms.

A platform may need a different implementation because Android and Apple expose different system APIs. That is an implementation difference, not permission to remove or simplify a product capability. Any unavoidable user-visible difference must be described, justified, tested, and explicitly approved before it is accepted.

The product must not become two independently evolving apps.

## 2. Approved UI and application architecture

### 2.1 Primary UI strategy

Use **Compose Multiplatform (CMP) as the primary shared application UI**.

The intent is to share the actual Audify screens and reusable UI components where practical, rather than independently rebuilding the product in SwiftUI. The initial shared UI scope includes the main navigation and the Home, Explore, Library, Search, player, lyrics, queue, and settings surfaces.

Use SwiftUI and UIKit selectively for Apple-specific hosting, lifecycle integration, system presentation, and controls where native behavior materially improves integration or is required by an Apple API. Native components must connect to the same shared product state and must not create a second implementation of product rules.

CMP is stable for Android and iOS according to the official Kotlin Multiplatform documentation. Stability does not imply that Audify's existing UI code is already iOS-compatible; that must be established file by file.

### 2.2 Shared product logic

Use Kotlin Multiplatform (KMP) for portable product logic, including suitable:

- Domain models and identifiers.
- Queue and playlist rules.
- Search and matching rules.
- Lyrics parsing, synchronization calculations, and provider ordering where dependencies permit.
- Settings models, defaults, validation, and migrations where storage semantics can be shared.
- Recommendation and Smart Playlist rules.
- Download manifests, metadata transformations, and other deterministic logic.
- Cross-platform tests and test fixtures.

Prefer dependency-injected platform interfaces for capabilities whose implementation differs by OS. Use `expect/actual` only where it is the clearest fit; do not create a large collection of parallel abstractions without a concrete need.

### 2.3 Platform composition roots

Keep the Android application entry point, Android services, Android permissions, and Android-specific integrations in the existing Android modules.

Create an Apple application host under the repository's `iosApp/` area during the foundation checkpoint. It owns the Xcode project, iOS application lifecycle, capabilities/entitlements, URL handling, native permissions, and system integration. It hosts the shared Compose UI and provides Apple-specific implementations to shared product interfaces.

The precise Xcode project layout and framework-export configuration must be proven in CP2 before broad code migration.

### 2.4 Target module responsibilities

| Existing or planned area | Responsibility |
|---|---|
| `:shared` | Portable product/domain logic. Grow `commonMain` deliberately; add Apple source sets for Apple implementations. |
| `:sharedUi` | Shared Compose UI. Move only genuinely portable UI into `commonMain`; isolate platform-dependent rendering and interactions. |
| `:app` / `core/app` | Existing Android application, Android playback/service integration, permissions, and device APIs. |
| `iosApp/` | Initial SwiftUI iOS application host, Xcode project, and Swift/Objective-C interop. Apple lifecycle, permissions, audio session, and system UI adapters are added as their capabilities are implemented. |
| `core/native` | Existing native components. Evaluate each library for Apple toolchain support, ABI/build requirements, runtime suitability, and licensing before reuse. |
| `desktop/` | Desktop product. It is not the iOS app and is not the source of the iOS UI architecture. |

## 3. Current repository facts and migration constraint

At the CP0 baseline, the root Gradle project includes `:shared`, `:sharedUi`, and Android phone/TV/Wear OS modules. It does not yet include an iOS application target.

The existing `:shared` and `:sharedUi` modules declare Android and JVM targets. Their `jvmSharedMain` source sets are shared by JVM consumers, not Apple targets. A large portion of the current UI and data implementation lives in `jvmSharedMain`.

Therefore:

1. Do not assume the existing `jvmSharedMain` code compiles for iOS.
2. Do not move the entire JVM source tree into `commonMain` in one operation.
3. Identify pure Kotlin logic and portable dependencies first; move it with unit tests.
4. Keep Android/JVM-only dependencies and integrations in their respective source sets.
5. Provide Apple-compatible implementations for network, storage, media, and OS services.
6. Migrate UI components in small groups, preserving Android behavior and tests at each step.
7. Maintain a compatibility layer only where both platforms genuinely need the same contract.

The target hierarchy includes `commonMain`, `androidMain`, and `iosMain` (with device and simulator targets such as `iosArm64` and `iosSimulatorArm64`). The module configuration was validated against the current Gradle and Android-KMP plugins in CP2.

## 4. Playback and audio architecture

Audio is a critical product subsystem, not a screen-level port.

Do not attempt to reuse Android Media3/ExoPlayer or `PlaybackService` directly on iOS. Implement an Apple-native playback adapter behind a shared Audify playback contract.

CP2 compared viable Apple playback approaches and recorded an audio-engine direction before implementation. The full implementation must still be evaluated against the complete Audify requirements, not just basic streaming:

- Background playback, lock-screen metadata, transport commands, and interruption handling.
- Queue ownership, restoration, shuffle, repeat, and autoplay.
- Gapless playback, configurable crossfade, and Automix transitions.
- Playback speed, pitch/tempo, silence skipping, and track-specific skip ranges.
- Equalizer, loudness normalization, spatial processing, and vocal reduction.
- Output routing, Bluetooth, AirPlay, USB DACs, format reporting, and high-resolution/lossless output.
- Podcast playback, local files, downloads, and remote sources.
- Audio focus/session lifecycle, route changes, and failure recovery.

The CP2 architecture decision is recorded in [iOS playback engine decision](IOS_PLAYBACK_ENGINE_DECISION.md): use an AVFoundation-first hybrid, with AVPlayer/AVQueuePlayer for supported assets and AVAudioEngine/Audio Units for PCM processing and advanced transitions. This is an architecture direction, not evidence that the full provider/format matrix or feature parity has been proven.

Do not claim bit-perfect output, a particular codec, spatial behavior, or a transition capability unless the iOS implementation can verify it. Hardware- and OS-dependent availability must be reported accurately, and any user-visible limitation requires approval.

## 5. Apple platform adapters

The iOS host and Apple source sets will own platform implementations for the following categories as needed:

- **Audio:** AVAudioSession configuration, interruption and route handling, background audio, Now Playing metadata, and remote transport commands.
- **Storage:** Files app/document picker, local media access, downloads, cache locations, and security-scoped file access/bookmarks.
- **Lifecycle and background work:** app lifecycle, background audio, and any permitted background task behavior.
- **Permissions:** microphone, media/library access if required, Bluetooth-related capabilities if required, notifications, and explicit permission explanations.
- **System integration:** share sheets, URL/universal-link routing, widgets or controls if they are part of the Android parity inventory, haptics, and system presentation.
- **Networking and accounts:** Apple-compatible HTTP engines, cookie/session storage, secure credential storage, and provider authentication flows.

Request permissions only when the associated user-initiated capability is used. Do not request broad access as a shortcut.

## 6. Provider and dependency portability

Many current Audify integrations rely on Android/JVM libraries, including OkHttp, Jsoup, NewPipe Extractor, Android WebView hooks, and JVM-specific code. These cannot be assumed to work in Kotlin/Native.

For each provider and integration, the CP1/CP2 portability audit must identify:

1. Existing product behavior and exact current source of truth.
2. Protocol/API and authentication method.
3. Current JVM/Android dependencies.
4. Apple-compatible implementation path (shared Ktor core with a Darwin engine where suitable, a native Apple client, or another approved implementation).
5. Session, cookie, DRM, device-check, rate-limit, and regional constraints.
6. Tests and device/provider verification needed.

Do not silently remove a source, substitute a different catalogue, weaken authentication, bypass verification, or claim unsupported provider parity. Respect provider terms and current API restrictions.

## 7. Native code and third-party licensing

Existing Rust/C/C++ libraries are candidates for reuse, not automatically portable dependencies. Evaluate build targets, C ABI/Swift interop, memory ownership, threading, performance, and all transitive licenses.

Preserve Audify's existing GPL-3.0 licensing and third-party notices. Any new dependency or imported code must pass a license and attribution audit before use. A compatible top-level license does not automatically resolve every transitive or asset-specific obligation.

Do not copy BitChord code or assets as part of this architecture. If an external implementation is later considered, review its exact revision, license, notices, and dependency graph first.

## 8. Toolchain and Macless build policy

The repository baseline inspected for CP0 is:

| Tool | Current pin |
|---|---|
| Gradle wrapper | 9.7.0 |
| Kotlin Multiplatform plugin | 2.4.21 |
| Android Gradle Plugin | 9.3.1 |
| Compose Multiplatform | 1.12.2 |
| Android compile SDK | 37 |
| Android target SDK | 36 |
| Android minimum SDK | 26 |

The published Kotlin Multiplatform compatibility table lists Kotlin 2.4.20–2.4.21 with Gradle up to 9.7.0, AGP up to 9.3.1, and Xcode 26.4. Keep this existing toolchain intact for the iOS proof unless a later checkpoint identifies a concrete compatibility blocker.

For the initial hosted Apple build, pin a GitHub-hosted macOS 26 runner and explicitly select an installed Xcode 26.4.x toolchain (26.4.1 where available). Do not use a floating `macos-latest` Xcode selection. Do not switch to the Xcode 27 runner while Kotlin 2.4.21 is pinned: the current compatibility table associates Xcode 27 with Kotlin 2.5.0. Any toolchain upgrade must be evaluated as a complete Gradle/Kotlin/AGP/Compose/Xcode/dependency set and verified on both Android and iOS.

Development and editing can continue from Windows. Xcode compilation, archive/signing operations, and simulator execution require macOS, which will be supplied by GitHub-hosted macOS CI. The user's physical iPhone is the required real-device validation target. Simulator success is not a substitute for testing on the iPhone.

The iOS CI pipeline must eventually build the iOS device framework/app, build and run simulator tests, run shared tests, and preserve Android build/test checks. Signing credentials must be handled through protected GitHub secrets and must never be committed.

## 9. Branch and merge policy

### Active branch

All Apple-platform work for this effort happens on:

`platform/ios`

It was created from the exact `main` commit recorded at the top of this document.

### Rules

1. Do not develop directly on `main`.
2. Do not push feature commits to `main`.
3. Keep `platform/ios` as the long-lived integration branch for this project.
4. When Android changes land on `main`, bring them into `platform/ios` deliberately and regularly. Prefer an ordinary merge of `main` into `platform/ios` over rewriting shared branch history.
5. Run relevant Android checks after synchronizing `main`; a shared-code change must not regress Android.
6. Do not force-push or rewrite the branch history.
7. Keep the final pull request from `platform/ios` into `main` unmerged until the acceptance criteria below are met.
8. The final integration must be reviewed against the latest `main`, not only the original CP0 base.

This is the agreed project workflow. CP0 does not change repository-wide branch protection settings.

## 10. Feature-parity contract

The [machine-readable Android/iOS feature registry](../ios-parity/features.yml) and its [workflow/validation guide](../ios-parity/README.md) are the source of truth for parity tracking. CP1 establishes stable feature IDs, Android evidence, Apple scope, parity states, and a pull-request impact check.

Each feature must account for more than a screen existing. Its contract must include, where applicable:

- User-visible capability and entry points.
- Settings, defaults, persistence, and migration behavior.
- Data models and provider/source semantics.
- Core interactions, gestures, keyboard/accessibility behavior, and navigation.
- Playback, lifecycle, background, and system integration.
- Loading, empty, unavailable, permission, offline, and error states.
- Export/import, local data, and privacy behavior.
- Relevant tests and device-level acceptance criteria.

A feature is not considered complete on iOS because a placeholder, disabled control, or visually similar screen exists.

Any difference must have a written platform rationale, an impact statement, a test, and explicit approval. The target is complete parity, not a permanently accepted reduced feature set.

## 11. Final merge acceptance criteria

The branch may be considered ready for merge only when all of the following are true:

- The Android feature registry has no missing iOS counterparts.
- Every required feature is implemented and tested, not merely marked as known or deferred.
- All accepted platform-specific differences have explicit approval and supporting tests.
- Shared logic tests pass.
- Android debug/release-equivalent build and relevant tests pass after the final merge from `main`.
- iOS device and simulator builds pass in pinned macOS/Xcode CI.
- iOS tests pass, including playback and lifecycle coverage.
- The app has been installed and exercised on the user's physical iPhone.
- Playback, output routes, background audio, permissions, local files/downloads, integrations, and other capability-specific scenarios have been verified.
- No secrets, signing materials, generated binaries, or unlicensed third-party material have been committed.
- The final diff, dependency changes, application identifiers, privacy declarations, and release configuration have been reviewed.
- The user explicitly approves the final merge.

## 12. Checkpoint boundaries

### CP0 — Architecture and repository preparation

- Create the dedicated branch from the current `main` baseline.
- Record the approved architecture, source-set constraints, toolchain pins, branch rules, and final merge gates.
- Do not change Android behavior, app versions, dependencies, Gradle targets, or the Android build configuration.

### CP1 — Feature registry

- Completed on `platform/ios`: `ios-parity/features.yml` contains 159 stable feature IDs across 15 categories, with Android evidence, platform scope, and parity state.
- Added the registry guide, integrity validator, 10 regression tests, and a GitHub Actions check requiring feature IDs and an iOS action for product-code pull requests.
- Recorded not-current roadmap items and separate Apple Watch/Apple TV targets without counting them as existing iPhone capabilities.

### CP2 — Multiplatform technical proof

- Add the initial iOS device/simulator targets and a SwiftUI host that embeds the shared Compose controller.
- Move the pure `QueueWindow` playback state machine and its regression suite from JVM-only source sets into `commonMain` / `commonTest`; make the existing shared server clock and model helpers genuinely multiplatform-safe.
- Move the shared motion-token UI foundation into `commonMain` and render a small Compose proof screen from the iOS host.
- Establish pinned macOS 26 / Xcode 26.4.1 CI, including device/simulator framework builds, simulator tests, and host-app build.
- Run Android unit tests and build the Android debug app in a separate CI job.
- Record the AVFoundation-first playback architecture direction before beginning the full playback port.

**CP2 status:** complete on `platform/ios` at `cd2d293df` (with the CI command correction at `c810c29d`). The successful macOS CI run [#4](https://github.com/sachit1751-art/Audify/actions/runs/51671560068) verified the pinned Apple toolchain, iOS device/simulator framework compilation, shared and simulator tests, and the SwiftUI host build. The separate Android job passed shared/JVM tests, Android unit tests, and the debug app build.

### CP3 — Shared lyric-timing foundation

- Move the deterministic `LyricClock` timing state machine from `jvmSharedMain` into `commonMain`; it uses only common Kotlin math and primitive arrays.
- Move its regression suite from `jvmTest` into `commonTest`, using `kotlin.test` so the same timing contract can be exercised on Android/JVM and Kotlin/Native.
- Keep monotonic-clock sampling in the caller/platform layer. `LyricClock` receives timestamps; it does not own or assume a platform clock API.
- Preserve behavior with the existing delayed-reading, playback-speed, seek, pause/resume, and discontinuity cases covered by the regression suite.
- Validate common metadata, JVM tests, Android tests/build, and pinned macOS iOS simulator tests before treating this slice as complete.

**CP3 status:** complete on `platform/ios` at `6260d05f1`. The 16 `LyricClockTest` cases pass on JVM; common metadata compilation and Android regression/build checks pass. The successful macOS CI run [#5](https://github.com/sachit1751-art/Audify/actions/runs/51815689162) verified iOS device and simulator framework compilation, shared and simulator tests, and the SwiftUI host build. The Android regression job also passed. This is shared logic groundwork, not a completed user-facing iOS feature.

### CP4 — Shared lyric offset and seek mapping

- Extract `adjustedLyricsPosition` and `adjustedLyricsSeekTarget` from the JVM-only `PlayerLyrics.kt` screen into `commonMain` as a standalone deterministic calculation.
- Preserve the existing offset sign convention and the shared 0.75×–1.25× speed clamp; the seek conversion remains the inverse mapping used by lyric-row and player-side-panel seeks.
- Move the existing regression suite from `jvmTest` into `commonTest` and add lower/upper speed-clamp coverage so JVM and Kotlin/Native execute the same contract.
- Keep the Compose player UI, playback-position sampling, and platform audio implementations in their existing source sets.
- Validate common metadata, shared/JVM tests, Android unit tests, and Android debug assembly locally; require the pinned macOS workflow to validate Kotlin/Native compilation and simulator tests before marking CP4 complete.

**CP4 status:** complete on `platform/ios` at `6d0a1d63e`. The `sharedUi` common metadata compilation passed, and all six `LyricsOffsetTest` cases passed through the JVM test target. Shared JVM tests, Android unit tests, and `assembleDevDebug` passed locally. The successful macOS CI run [#6](https://github.com/sachit1751-art/Audify/actions/runs/51841520879) verified iOS device and simulator framework compilation, shared and simulator tests, and the SwiftUI host build; the Android regression job passed as well. No user-facing iOS lyrics feature is considered ported by this calculation-only migration.

### CP5 — Portable settings and source identity contracts

- Move `AudioQuality`, `LastPlayerScreen`, `LibrarySort`, and `LibraryViewType` into `shared/commonMain`. These are persisted or shared product-state enums and their names/order must remain stable for existing Android preferences and policy.
- Move `SourceTrackKeys` into `shared/commonMain` so parsing the queue's `src:<configId>::<trackId>` identity is one shared contract for Apple and Android.
- Add `commonTest` coverage for persisted enum names/order and `AudioQuality` metadata, plus valid, malformed, and nested-separator source-key cases.
- Keep Android preference storage, provider resolution, and platform source registry implementations in their existing Android/JVM source sets. This checkpoint shares data contracts, not the storage or provider adapters.
- Do not move helpers that depend on Java normalization/Locale or JVM coroutine dispatchers as part of this slice; those need separate portable implementations and tests.
- Validate common metadata, shared JVM tests, shared UI JVM tests, Android unit tests/build, and pinned macOS iOS framework/simulator tests.

**CP5 status:** complete on `platform/ios` at `8d4f8d592`. Common metadata compilation, all shared JVM tests (including the new portable settings and source-key tests), shared UI JVM tests, Android unit tests, and `assembleDevDebug` passed locally. The successful iOS Multiplatform workflow [#7](https://github.com/sachit1751-art/Audify/actions/runs/51847876855) verified Kotlin/Native device/simulator framework compilation, shared and simulator tests, the SwiftUI host build, and Android regression checks. The feature registry workflow [#6](https://github.com/sachit1751-art/Audify/actions/runs/51847876888) also passed. No end-user iOS features are considered complete by this domain-contract migration.

### CP6 — Apple platform foundations

- Audit the Android source of truth for networking, provider authentication, secure credential storage, local files/document access, and permissions before selecting Apple APIs.
- Record platform-specific dependencies and behavior that must be preserved, including OkHttp transport semantics, Google account/session state, WebView cookie handling, Keychain requirements, SAF grants, and local-network privacy.
- Define Apple-compatible boundaries without moving JVM-only providers wholesale or changing Android persistence behavior incidentally.
- Implement Keychain-backed credential storage, Apple networking transport, provider sign-in/session flows, and document/file access in separately testable slices.
- Add privacy usage descriptions, entitlements, and background capabilities only when the corresponding feature is implemented and its API requires them.
- Validate on pinned macOS CI and a physical iPhone; simulator compilation alone does not prove Keychain, WebKit cookie, security-scoped file, or local-network behavior.

**CP6 initial audit:** the Android behavior audit is recorded in [iOS platform foundations audit](IOS_PLATFORM_FOUNDATIONS_AUDIT.md). It identified a shared OkHttp/JVM transport boundary; Android `AuthStore` and WebView-owned Google/Spotify sessions; `listenbrainz_token` and `spotify_spdc_token` currently stored in ordinary settings preferences; SAF-backed folder/document grants; and Android-only runtime permissions.

**CP6 first implementation slice:** `iosApp/iosApp/KeychainCredentialStore.swift` now provides Keychain read/write/update/delete with explicit errors and device-only, after-first-unlock accessibility. It is not connected to provider sign-in yet. The macOS host-app build passed in [CI run #8](https://github.com/sachit1751-art/Audify/actions/runs/51854178407); physical-device behavior remains to be verified. See the audit log for scope and acceptance checks.

**CP6 second implementation slice:** an iOS-only Ktor Darwin transport factory now uses Apple's `NSURLSession`, with explicit socket-timeout, redirect, per-host connection-limit, and injectable WebDAV authorization behavior. Its MockEngine regression tests cover credential scoping and caller-supplied Authorization headers. No provider or playback call has been migrated yet. The iOS 16.0 deployment target is unchanged; the Skiko 0.150.2 simulator ICU warning is tracked for a coordinated Compose/Skiko upgrade rather than a forced transitive override.

No Android user-facing application feature is considered ported to iOS yet.

## 13. Reference documentation

- [Kotlin Multiplatform compatibility guide](https://kotlinlang.org/docs/multiplatform-compatibility-guide.html)
- [Compose Multiplatform compatibility and platform status](https://kotlinlang.org/docs/multiplatform/compose-compatibility-and-versioning.html)
- [Kotlin Multiplatform source-set structure](https://kotlinlang.org/docs/multiplatform/multiplatform-discover-project.html)
- [Android KMP library plugin](https://developer.android.com/kotlin/multiplatform/plugin)
- [GitHub-hosted Xcode 27 runner announcement](https://github.blog/changelog/2026-10-15-xcode-27-runner-image-generally-available/)

---

**Checkpoint baseline:** CP0 recorded the architecture and branch policy. CP1 added the parity registry. CP2 proved the iOS target, Compose framework, SwiftUI host, and CI path. These foundations do not by themselves establish user-facing feature parity; the Android feature registry remains the acceptance contract.
