# iOS Platform Foundations Audit

**Checkpoint:** CP6 — Apple platform foundations
**Status:** Initial audit complete; first Apple Keychain adapter implemented, pending macOS CI/device verification
**Branch:** `platform/ios`

This audit records the current Android behavior that an iOS implementation must preserve. It is a migration plan, not a claim that these capabilities already work on iOS.

## 1. Networking and provider transport

### Current implementation

- `shared/src/jvmSharedMain/.../data/Http.kt` owns the shared OkHttp client used by the JVM/Android provider layer.
- The client uses 20-second connect and 30-second read timeouts, retries eligible connection failures, a tuned dispatcher and connection pool, and a WebDAV authorization interceptor.
- YouTube Music/InnerTube, Spotify library/import, lyrics providers, and other integrations use OkHttp directly or Ktor configured with the OkHttp engine. Some stream/download paths also depend on the same client configuration.
- The shared module deliberately places this code in `jvmSharedMain`; iOS compiles `commonMain`, not this source set. `shared/build.gradle.kts` currently declares `ktor-client-okhttp` and other JVM-oriented dependencies in `jvmSharedMain`.
- `SpotifyLibrary.Auth` is already an injected contract for obtaining, refreshing, and invalidating Spotify web-player tokens. The Android login/token implementation is based on WebView and is not itself portable.

### iOS boundary

- Use a Kotlin/Native-compatible Ktor Darwin engine or a native Apple networking adapter where Ktor cannot preserve the required behavior. Do not put OkHttp in Apple source sets.
- Preserve request headers, cookies, redirects, timeouts, cancellation, response/body streaming, range requests, retry policy, and concurrency deliberately. A basic GET-only client is not an acceptable substitute for the existing transport.
- Keep provider parsing and deterministic request construction in shared Kotlin only after their dependencies are portable. Keep Apple cookie/WebKit access and platform transport setup in `iosMain`/the iOS host.
- Re-evaluate the Android-specific single-client DNS/connection-pool rationale on Apple. Do not assume the same connection-pinning behavior applies to AVFoundation or URLSession.

## 2. Authentication and session state

### Current implementation

- `core/app/.../auth/AuthStore.kt` persists YouTube/Google cookies, multiple account sessions, active account/profile selection, channel identity, WebDAV password, and SMB password.
- `AccountSessions.kt` defines the account/profile data model and JSON persistence shape. `BrowserSession` in `WebSession.kt` installs and clears Google cookies in Android WebView's separate cookie jar.
- YouTube sign-in and channel switching use Android WebView; Spotify login/token acquisition also uses Android WebView. The shared Spotify library consumes an injected `SpotifyLibrary.Auth` contract.
- WebDAV and SMB passwords are written through `AuthStore`; `AppSettings` publishes an in-memory credential snapshot to the network layer so the HTTP client does not read preferences itself.
- Audit finding: `listenbrainz_token` and `spotify_spdc_token` are currently read from and written to ordinary `audify_settings` preferences, not `AuthStore`. They are excluded from backup export, but exclusion from export is not encryption at rest. Review these as a credential-hardening item; do not silently change Android persistence as part of the iOS port.

### iOS boundary

- Use Keychain for secrets. Do not use `UserDefaults`, a plain preferences file, or a silent plaintext fallback for credentials.
- Keep non-secret preferences and account/profile metadata separate from cookies, passwords, and bearer/session tokens.
- Preserve account multiplicity, active account/profile selection, channel identity, session invalidation, and sign-out semantics. Sign-out must clear the relevant app-owned web session as well as the persisted credential, without indiscriminately clearing unrelated provider sessions.
- Implement the browser session using an Apple-supported web authentication/session approach only after validating provider compatibility. `WKWebView` cookie storage and `ASWebAuthenticationSession` are not drop-in equivalents to Android WebView; cookie extraction, persistence, provider restrictions, and account-switch behavior require explicit tests.
- Choose Keychain accessibility after background requirements are mapped. Credentials needed by background audio or permitted background tasks may need to remain accessible after the first device unlock; device-only protection and locked-device behavior must be tested.

## 3. Files and local media access

### Current implementation

- Android uses Storage Access Framework document/tree pickers for local music folder selection, download destinations, backup import/export, and selected theme images.
- Folder selections retain persistable URI grants. Replacing a folder releases an old grant only when no other setting still uses it.
- Selected wallpaper images are copied into app-private no-backup storage, validated, and cleaned up on failure or superseded selection.
- Android also supports MediaStore-wide local audio access through the platform media permission, separately from user-picked folders.

### iOS boundary

- Use `UIDocumentPickerViewController` / SwiftUI document import-export APIs for user-selected files and folders. Handle security-scoped URLs and bookmark refresh/expiration explicitly.
- Distinguish a user-picked folder from broad media-library access. Do not request broad Photos or media-library permission when a document picker is sufficient.
- Copy files into the app sandbox when durable app ownership is required; otherwise retain a validated security-scoped bookmark and coordinate access for every read/write.
- Define separate contracts for local media enumeration, a user-selected folder, app-managed downloads, backup files, and app-private caches. A URL string must not be treated as a durable filesystem path.
- Preserve import/export validation, atomic replacement, cancellation cleanup, file-size bounds, and recovery behavior.

## 4. Permissions and capabilities

### Current implementation

The Android manifest declares internet/network-state, microphone (requested only when recognition starts), local audio read access, notifications, Bluetooth device discovery/name access, wake lock, foreground-service types, and other Android-only system integrations. Android's selected-folder/document flows provide URI-scoped access without broad storage permission.

### iOS boundary

- Network access generally does not require a runtime permission prompt. Local-network access for user-configured LAN servers (such as SMB/WebDAV) may require the iOS local-network privacy declaration and runtime consent; validate this against the actual connection/discovery implementation before adding keys.
- Request microphone access only if/when the matching recognition feature is invoked, with a clear `NSMicrophoneUsageDescription`.
- Use document-picker grants for files/folders. Add Photos, Media Library, Bluetooth, or notification capabilities only when a concrete parity feature needs them and its Apple API requires them.
- Do not copy Android permissions mechanically into `Info.plist`. Add each usage description, entitlement, background mode, or capability only alongside its implementation and user-facing rationale.
- The current iOS `Info.plist` has no privacy usage descriptions or Apple capabilities beyond its basic app configuration. This is expected for the current placeholder host, not evidence that future features need no declarations.

## 5. Recommended implementation order

1. Define common, platform-neutral contracts for credential storage and file/document access only where real consumers are ready to use them. Keep Android adapters in Android modules and Apple adapters in Apple source sets/the iOS host.
2. Implement and test Keychain-backed credential storage first, including update, delete, missing-item, access-denied, and locked-device behavior. Preserve Android's current `AuthStore` behavior until a separate Android security change is approved.
3. Establish an Apple networking engine and test transport behavior (headers, cookies, redirects, cancellation, timeout, range/streaming responses, and WebDAV auth) before migrating providers.
4. Port authentication flows one provider at a time, beginning with session persistence and explicit sign-in/sign-out lifecycle tests; do not claim YouTube or Spotify parity based only on a Keychain wrapper.
5. Implement document and local-file adapters, then validate picker grants, bookmark persistence, file replacement, backup import/export, and downloads on a real device.
6. Add privacy declarations and entitlements as each capability becomes executable; verify denial, limited access, revocation, and re-prompt paths.

## 6. CP6 implementation log

### Secure credential storage — first slice

- Added `iosApp/iosApp/KeychainCredentialStore.swift`, an app-scoped generic-password Keychain adapter with read, write/update, and delete operations.
- Missing items return `nil` on read; deleting an already-missing item succeeds. Other Security framework failures are surfaced as typed errors rather than hidden.
- Credentials use `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`: available to permitted background work after the first unlock, but not migrated to another device through backup/restore.
- The adapter is intentionally not wired into sign-in yet. Provider session semantics and the shared authentication boundary must be designed before replacing Android `AuthStore` consumers.
- No Android credential behavior, preferences, or backup rules were changed. No plaintext fallback exists in this Apple adapter.
- macOS Xcode host-app build passed in CI run [#8](https://github.com/sachit1751-art/Audify/actions/runs/51854178407), including compilation of `KeychainCredentialStore.swift`. Physical-device checks remain pending for write/read/update/delete, reinstall/restore expectations, and locked-device/background access.

### Apple HTTP transport — first slice

- Added an iOS-only Ktor Darwin client factory in `shared/src/iosMain`. Darwin uses Apple's `NSURLSession`; the existing OkHttp client and Android provider behavior remain in `jvmSharedMain` unchanged.
- The factory keeps non-2xx responses available to callers, follows redirects, applies a 30-second socket-inactivity timeout, and sets the per-host connection limit to 16 through `NSURLSessionConfiguration`.
- Ktor's Darwin engine does not implement `connectTimeoutMillis`. The Apple client therefore does not claim to reproduce Android's 20-second connect timeout. It also leaves whole-request timeout unset for streaming responses.
- URLSession owns connection pooling and idle-connection lifetime; there is no claim of matching OkHttp's shared pool, DNS/address affinity, or 64-request global dispatcher. Automatic retries are not enabled globally; provider-specific retry behavior must be ported and tested deliberately, especially for POST/PROPFIND operations.
- WebDAV authorization is an injected host-to-header callback. It only adds a header when the request has no explicit Authorization header; the callback must return a credential only for the configured server. The adapter does not read preferences or Keychain directly.
- Added common MockEngine tests for configured-host credentials, preservation of explicit Authorization, and no credential on an unrelated host. The same tests run on JVM and iOS simulator.
- This is transport infrastructure only. No provider or playback request has been switched to it; AVFoundation media playback remains a separate transport path.
- Pending validation: macOS Kotlin/Native build and simulator tests, then iPhone verification of URLSession behavior and WebDAV authentication against a real configured server.

### iOS 16 linker-warning tracking

- The current Compose dependency graph resolves `org.jetbrains.skiko:skiko-iossimulatorarm64` 0.150.2. CI's `libicu.icudtl_dat.o` warning matches [JetBrains issue SKIKO-1234](https://youtrack.jetbrains.com/issue/SKIKO-1234), which describes a data-only ICU object carrying an 18.5 simulator minimum while the remaining archive objects have lower minimums. JetBrains reports the fix in Skiko 0.157.0 and later.
- Keep the app deployment target at iOS 16.0. Do not force a Skiko version independently of the pinned Compose Multiplatform graph; upgrade the compatible Compose/Skiko set together and re-run Android and iOS regression checks.

## 7. Acceptance gates

- No credential is written to plaintext iOS preferences or files.
- Keychain failures are surfaced safely; there is no silent downgrade to plaintext.
- Sign-in, account switching, channel switching, token refresh/invalidation, and sign-out preserve the Android product semantics where the provider permits them.
- Provider transport tests cover all required HTTP behavior, including streaming/range access used by playback and downloads.
- User-selected files remain accessible only through valid sandbox/bookmark/security-scope rules; revocation and moved-file cases are handled.
- Permission prompts are contextual and least-privilege; denial does not crash unrelated app features.
- iOS device and simulator CI passes, followed by real-iPhone testing for Keychain, WebKit cookies, document access, and local-network behavior.

## 8. Explicit non-goals for this audit

- No broad migration of `jvmSharedMain` provider implementations.
- No change to Android credential persistence or settings behavior.
- No claim that YouTube/Spotify login, local music scanning, SMB, WebDAV, or downloads are already available on iOS.
- No broad iOS permissions, entitlements, or background modes added before the matching capability exists.
