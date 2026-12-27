# Audify Privacy Policy

**Effective date: 27 December 2026**  
**Applies to:** Audify Android phone, tablet and Android TV builds that use the Android application code in this repository. Other Audify clients may have separate data practices.

Audify is an independently developed music player. This policy explains what the Android app stores, what it sends to other services when you use connected features, and the choices available to you. Audify does not sell personal information and the Android app does not include third-party advertising.

This policy describes the app's current implementation, not the separate privacy policies of music providers, hosting platforms, Android, or other services. Those services process information under their own terms and policies.

## 1. Information kept on your device

Audify stores information needed to operate and remember your choices. Depending on the features you use, this can include:

- App preferences, theme and custom-background choices, playback settings and local app state.
- Search history, favourites, playlists, listening history and Replay/listening statistics.
- Download and cache metadata, recognition results, and references to local music files.
- Account connection details, provider session credentials and tokens for services you choose to connect.
- Feedback issue numbers, titles and links for reports you submit through the app.

Local music remains in the device folders you select. Audify accesses audio through Android media access or the folder permissions you grant. It does not need access to every file on your device to play music from a folder you selected.

### Credentials and backups

Provider credentials are stored in app-private storage. The app has encrypted credential stores using Android Keystore-backed protection, with compatibility storage where needed. Credentials and provider tokens are excluded from Audify's backup export. Android system backup is disabled for the app.

If you create an in-app backup, it is a file you explicitly choose where to save. It can contain app preferences (excluding credentials), favourites, listening history, playlists and listening-statistics data. It does not include downloaded audio, the audio cache or artwork cache. Treat the exported JSON file as personal data: anyone who obtains it may be able to read the included listening and library information. Automatic recovery snapshots are kept in app-private storage on the device; the app retains up to five recent snapshots.

## 2. Information sent to online services

Audify does not run its own music-streaming catalogue or account platform. When you search, stream, fetch metadata or use a connected feature, the app sends the request needed to the relevant third-party service. Depending on the feature and the providers currently enabled, request data can include search terms, song/artist/album identifiers, playlist actions, playback-related requests, provider authentication data, and ordinary network information such as your IP address and request headers.

Services used by supported features can include YouTube/YouTube Music, Spotify, Apple Music or Apple metadata services, TIDAL, JioSaavn, Shazam, lyrics and artwork providers, GitHub for updates and feedback, Discord, Last.fm, ListenBrainz, and the server configured for Listen Together. This list may change as integrations are added, removed or become unavailable. A user-configured source or addon may send requests to a server chosen by that user; review that service's policy before connecting it.

Audify does not control third-party services. They may independently collect IP addresses, device or browser information, account identifiers, usage information, or other data as described in their own policies. Signing in through a provider may also involve that provider's own login page, cookies or session handling.

## 3. Optional features and data they use

### Music recognition

When you explicitly start music recognition, Audify requests microphone permission and captures a short audio sample to create an audio fingerprint for matching. The fingerprint and recognition request metadata are sent to Shazam's recognition service. Audify's current recognition implementation does not read your device's GPS location; it includes generated location-like request values rather than your actual coordinates. The microphone is used for the recognition action, not as a continuous background recorder. The service receives the recognition request and normal network metadata.

### Listening history and scrobbling

Listening history and Replay statistics are stored locally by Audify. If an available scrobbling integration is connected and enabled, track metadata and listening events may be sent to Last.fm or ListenBrainz. You can disable scrobbling or disconnect the relevant account in the app. Information already received by those services must be managed through their own account/privacy controls.

### Listen Together

When you create or join a Listen Together room, the configured session server processes the room code, participant/presence state, playback state and synchronization messages needed to run the session. Other participants may see the display name and playback information shown in the room. The server may be operated by the Audify project or may be an address you configured yourself. Do not use a public room for information you do not want other participants to see.

### Discord Rich Presence

If you enable Discord Rich Presence, Audify can share currently playing track information and playback status with Discord so it can appear in your Discord presence. Discord processes this under its own policies. Disable the integration in Audify if you do not want to share listening activity there.

### Lyrics, artwork, video and discovery

Requests for lyrics, artwork, animated cover content, video, recommendations or catalogue metadata can disclose the relevant track, artist, album or search query to the provider serving that feature. A user-configured addon can receive the request data needed to fulfil its function.

### Feedback and bug reports

If you submit a bug report or feature suggestion from the app, the report is sent to the Audify feedback service and published as a GitHub issue in the public Audify repository. No Audify account, email address, GitHub login, account ID or app-generated user ID is required. The submission includes the app version and platform. Device model, Android version and audio-route details are included only if you opt into optional diagnostics. Raw logs, music history, local files and credentials are not included by the feedback feature.

The feedback service processes the request IP address for abuse prevention: it hashes the source IP for rate limiting and does not place the raw IP in the public GitHub issue. Cloudflare and GitHub still process network and service metadata as part of delivering the request. Report text and opted-in diagnostics become public; do not include passwords, tokens, account details or other private information. Screenshots and file attachments are not submitted through this feature.

Audify stores the issue number, title and issue URL locally to show your submitted reports. It retrieves issue status and replies only when you refresh the report; it does not continuously poll in the background.

### Updates and connected devices

Update checks contact the Audify GitHub release service. Wear OS, Android Auto, casting and other connected-device features exchange the playback commands and media information needed for the feature with the paired device, receiver or relevant platform service.

## 4. Permissions

The Android app declares permissions for internet access, local audio access, microphone access for user-started recognition, notifications, audio settings, Bluetooth device information for output selection, and vibration. It also uses background execution permissions needed for media playback and downloads. The app does not declare an Android location permission for music recognition.

You can review or revoke runtime permissions in Android Settings. If you revoke a permission, the feature that depends on it may stop working. Android and device manufacturers may apply additional permission and background-execution controls.

## 5. Analytics, advertising and sale of information

The current Android app project does not intentionally integrate a general-purpose advertising or user-analytics SDK. It does include feature-specific network requests to music providers, recognition services, optional integrations and the feedback/update services described above. Those services may collect their own technical or usage data.

Audify does not sell personal information. It does not use your listening history for Audify-operated targeted advertising. This statement does not limit the independent data practices of third-party services you choose to use.

## 6. Retention and deletion

Information stored only on your device remains there until you remove it using the app's controls, clear the app's storage, or uninstall the app. Automatic recovery snapshots are maintained locally with a limit of five recent files. Exported backups remain wherever you saved or copied them; deleting the app does not delete copies saved elsewhere.

For connected services, retention is controlled by the relevant provider. Disconnecting an account or disabling an integration in Audify stops future use by the app but may not delete information already received by that provider. Use that provider's account and privacy tools for deletion requests.

Feedback submitted as a GitHub issue is public and may remain in GitHub's systems, including copies, notifications or forks, according to GitHub's policies. If a report contains personal information, contact the project maintainer through GitHub to request review; removal from GitHub or third-party systems cannot be guaranteed by Audify.

## 7. Children's privacy

Audify is a general-purpose music player and is not designed as a service for children or to knowingly collect children's personal information. Connected music accounts, public feedback and social features may be subject to age requirements set by the relevant providers. Parents or guardians should supervise use of third-party accounts and online features.

## 8. Security

Audify uses Android app-private storage, Android Keystore-backed protection for supported credential stores, and HTTPS for its configured online services where supported. The app disables Android system backup. These measures reduce exposure but cannot guarantee absolute security. Keep your device protected, do not share exported backups, and never post credentials or private listening data in public feedback.

## 9. Changes to this policy

This policy may change when Audify's features, integrations or data practices change. The effective date at the top will be updated when the policy is revised. Review it periodically, especially after major app updates.

## 10. Contact and privacy requests

For general questions, use the [Audify GitHub repository](https://github.com/sachit1751-art/Audify). Do not post sensitive personal information, account credentials or private data in a public issue. For information held by a third-party provider, contact that provider directly through its privacy controls.

Audify is an independent third-party client and is not affiliated with or endorsed by Google, YouTube, Spotify, Apple, TIDAL, Shazam, Discord, Last.fm, ListenBrainz or other music providers. Product and service names belong to their respective owners.
