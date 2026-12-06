# Audify 1.9.7

**Release notes — 1.9.7**

## Interface consistency and navigation

- Standardized large page headings across Explore, Library and mood-category browsing while preserving the branded Home heading and established navigation layout.
- Unified press feedback for Home section actions, player controls, page back buttons and the top-bar account action. Existing touch targets, control positions, click actions and haptics are preserved.
- Audited media-card interactions across Home, Explore, Library and Search. Existing shared press feedback, long-press menus and card-specific immediate-press treatment are retained rather than replaced with a conflicting gesture model.
- Aligned artist and album detail shelf transitions with shared motion timing and easing tokens. Explore mood-category navigation continues to use the shared category transition and reduced-motion preference.
- Improved accessibility announcements for shared empty and error messages using polite live-region semantics. Existing retry actions and screen-specific recovery behaviour remain unchanged.

## Validation

- Release version metadata and APK artifacts must be verified against the 1.9.7 build before publication.
- Build, automated test and device-level visual validation results should be recorded here after the 1.9.7 release build is produced.
