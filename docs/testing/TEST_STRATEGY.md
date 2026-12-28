# AUDIFY test strategy

## Default fast gate

Run `./gradlew fastTest` before submitting routine changes. It runs the shared,
shared UI, and production-debug app JVM unit suites. It does not build an APK,
launch an emulator, or contact live providers.

## Test boundaries

- **Unit (`fastTest`)**: pure logic, parsers, state transitions, policies, and
  deterministic repository behavior. Local MockWebServer fixtures are allowed;
  they test HTTP contracts without depending on an external service.
- **Device (`connectedProdDebugAndroidTest`)**: Android framework, real Compose
  rendering, permissions, media providers, and device lifecycle behavior. Run
  explicitly on a connected device or emulator.
- **Live provider checks**: never put real Genius, music-provider, or scraping
  calls in the default unit suite. No live-provider test is currently wired
  into Gradle; if one is reintroduced, give it a dedicated opt-in task and
  avoid treating provider availability or rate limits as app correctness.

## Reliability rules

- Do not use `Thread.sleep` to coordinate tests. Prefer coroutine virtual time
  for coroutine delays and latches/signals for worker-thread completion.
- Use fixed fixtures and deterministic clocks/random seeds where possible.
- Avoid tests that assert private implementation details instead of observable
  behavior.
- Consolidate only when tests exercise the same contract and edge conditions;
  retain separate regression cases when they protect distinct failure modes.
- Do not delete a test solely because it is slow. Move expensive device or live
  checks to the appropriate explicit tier.

## Purge audit notes

- The live Genius scraping test was removed from the default suite rather than
  retained as an unreliable compatibility gate.
- Source-resolution race tests now use coroutine test scheduling instead of
  wall-clock elapsed-time assertions. Playlist persistence delays already run
  under `runTest` and therefore use virtual time.
- The remaining `Thread.sleep` is in the Android Auto instrumentation helper
  `AndroidAutoMediaLibraryTest.awaitPlayerState`. It polls framework-owned
  player state; replacing it safely requires a player-state callback or an
  instrumentation idling resource, not another sleep/polling primitive.
- The audit found no safe semantic duplicates to delete. Similar-looking
  queue, playback, and motion tests cover different contracts or regression
  edges. Short policy tests remain because they lock observable product
  behavior; test size alone is not evidence that coverage is meaningless.
