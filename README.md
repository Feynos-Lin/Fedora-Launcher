# Feynos Launcher (Fedora-Launcher)

A Fedora KDE Plasma–inspired launcher for Android, written in Kotlin + Jetpack Compose.

Floating Plasma panel, Kickoff menu, KRunner search, virtual desktops with Overview,
system tray with notification centre and media controls, Edit Mode, real Android widgets
plus Plasma-style built-in widgets, Breeze Dark/Light theming, icon packs, gestures,
backup/restore and in-app updates from GitHub releases.

## Build
Every push to `main` builds a release APK with GitHub Actions and publishes it as a
GitHub release tagged `v<version.txt>`. Bump `version.txt` and update `RELEASE_NOTES.md`
for each release; the app offers the update to installed copies.

Signing: set repo secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
Without them the build is signed with a throwaway debug key (in-app updates won't install over it).

## Optional permissions (asked in-app)
- **Notification access** – notification centre, badges, media controls
- **Accessibility (Lock & Power helper)** – double-tap to lock, power menu, screenshots
- **Default home app**
