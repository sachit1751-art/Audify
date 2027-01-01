# Audify Desktop packaging

## Supported packaging in this repository

- **Windows:** Inno Setup installers for x86, x64 and ARM64, branded `Audify-Setup` artifacts.
- **macOS:** a universal `.app` bundle and DMG for Apple Silicon and Intel.
- **Linux:** `.deb`, `.rpm`, and AppImage packages for x86_64 and ARM64, plus a Flatpak bundle.
- **NixOS / Home Manager:** modules exposed as `programs.audify` (source package integration).

GitHub Actions workflows `desktop-windows.yml`, `desktop-macos.yml`, and
`desktop-linux.yml` build platform artifacts and upload them as workflow artifacts. These are
CI artifacts, not published releases. `desktop-release.yml` builds all platforms when the desktop
version changes on `main`, or when a `desktop-v*` tag is pushed, then publishes their artifacts as
a GitHub Release. `desktop-nightly.yml` also builds Windows, macOS and Linux nightly artifacts.
The macOS workflow currently
produces unsigned DMGs unless signing credentials are configured; local packaging does not prove
Gatekeeper acceptance.
The AppImage bundles the application files but relies on compatible host graphics, audio and
desktop integration libraries. Flatpak is the more isolated Linux distribution format.
The DEB package declares both pre-t64 and t64 runtime package alternatives for Debian/Ubuntu
compatibility; RPM dependencies use Fedora-style package names.
Stable self-updates use the Windows installer, the universal macOS DMG, and architecture-matched
AppImages. DEB and RPM installs are managed by their package managers; until a repository is
published, users install newer release packages manually. Flatpak bundles are also distributed
as release assets, but without an Audify OSTree remote they require manual bundle updates. The
NixOS / Home Manager module follows the package supplied by the user's Nix configuration.

For signed and notarized macOS releases, configure these repository Actions secrets:
`APPLE_CERTIFICATE_P12_BASE64`, `APPLE_CERTIFICATE_PASSWORD`, `APPLE_SIGNING_IDENTITY`,
`APPLE_ID`, `APPLE_APP_SPECIFIC_PASSWORD`, and `APPLE_TEAM_ID`. The certificate must be a
Developer ID Application certificate. Without them, CI intentionally creates an unsigned test DMG.

The existing Flatpak application ID and on-disk settings directory are intentionally retained for
upgrade continuity. Changing either would make existing installations appear to be a separate app
or lose their current configuration. The visible application name, desktop entry, executable and
bundle output are Audify.

## NixOS / Home Manager

Import `packaging/nix/nixos.nix` or `packaging/nix/home-manager.nix`, then configure
`programs.audify`. Supply the desktop package through `programs.audify.package`.
Existing Nix configurations should use the `programs.audify` option.

The module wraps the package's `audify` executable and can merge TOML settings. Existing user
configuration data is intentionally preserved for upgrade continuity.

## Flatpak build and publishing

`packaging/flatpak/flatpak-builder.yaml` builds the app locally. `build-flatpak.sh` creates a
local bundle named `audify.flatpak`. The repository does not currently publish an Audify OSTree
remote, so no installable `.flatpakref` or `.flatpakrepo` is shipped. CI builds a local bundle.
To export bundles from a
published OSTree repository, set `AUDIFY_FLATPAK_REPO_URL` and
`AUDIFY_FLATPAK_GPG_KEY` (base64-encoded) before running `export-bundles.sh`.

## Arch Linux (AUR)

The inherited AUR templates pointed at upstream repository and release assets. They have been
removed rather than republished under Audify names with broken download URLs. Add AUR packages
only after Audify has Linux release artifacts and a maintained publishing workflow.

## Upgrade compatibility

Some historical package IDs, persisted setting keys, credential namespaces and data paths remain
unchanged so existing installations can upgrade without losing settings or stored credentials.
Treat these as compatibility interfaces; change them only with a migration plan and upgrade tests.
