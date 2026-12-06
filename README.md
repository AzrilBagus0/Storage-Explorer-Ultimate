# Storage Explorer Ultimate

A fast, offline-first Android file manager built with Kotlin and Jetpack Compose (Material 3).

## Features
- **File browser** — folders-first listing, breadcrumbs, quick places, live filtering, sorting, and hidden-file visibility
- **File operations** — multi-select copy, cut/paste, delete, rename, share, and properties
- **Archives** — ZIP compression, extraction, and ZIP browsing with zip-slip protection
- **Storage analyzer** — used/free space, file-type breakdown, and largest-file listing
- **Built-in editor** — open and save text/code files up to 2 MB
- **Themes** — follow system, light, and dark; Material You colors on Android 12+
- **Privacy** — offline file operations; no network permission is declared by the app

## Build
1. Install Android Studio and JDK 17.
2. Install Android SDK Platform 35.
3. Open this folder in Android Studio and sync Gradle.
4. Run `./gradlew :app:testDebugUnitTest`.
5. Build with `./gradlew :app:assembleDebug`.

## GitHub Actions
- Android CI builds the debug APK and runs unit tests on pushes and pull requests.
- Android Release builds an APK for version tags such as `v1.0.0`.
- The release build is debug-signed; configure production signing before public distribution.

## Permissions
Android 11+ requires the app's All files access setting (`MANAGE_EXTERNAL_STORAGE`). Android 8–10 uses classic storage permissions.

## Not included
Recycle bin/restore, duplicate finder, image/video preview gallery, root access, and FTP/SMB/cloud providers are not implemented in this package.
