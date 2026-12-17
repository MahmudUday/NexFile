# NexFile

A fast, private, offline file manager for Android. Built with Kotlin and Jetpack Compose.

## Features

- Browse internal storage with list and grid views, breadcrumbs and quick access
- Open, copy, cut, paste, rename, delete, share and view file details
- Multi-select with a context action bar
- Recursive search across storage
- Zip and extract archives
- Storage analyzer: usage by file type, largest folders and largest files
- Recycle Bin: deleted items can be restored or removed forever
- Built-in text editor for text and code files (with rename and unsaved-change guard)
- Dark, custom "Obsidian" theme
- Works fully offline, no ads, no tracking, no internet permission

## Download APK

1. Open the **Releases** page: https://github.com/MahmudUday/NexFile/releases
2. Open the release tagged **latest**.
3. Download **NexFile.apk** and install it on your Android phone (Android 8.0 or newer).
4. On first launch, tap **Allow file access** and turn on "All files access" for NexFile.

Every push to `main` builds a new APK automatically with GitHub Actions.
The build machine keeps a cached signing key, so newer builds install over older ones.
If Android ever says "App not installed", uninstall the old NexFile first and install again.

## Build locally

You need JDK 17, the Android SDK (platform 35, build-tools 35) and Gradle 8.9.

```bash
gradle assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

Without a release keystore the release APK is signed with the debug key, so it is fine for testing.

## Project structure

```
app/src/main/java/com/nexfile/app/
  MainActivity.kt          Permission flow and app entry
  data/                    File repository, trash, zip, analyzer, recents, prefs
  ui/BrowserState.kt       UI state data classes
  ui/FilesViewModel.kt     Browser state and file operations
  ui/screens/              Files, Recents, Analyzer, Trash, Settings, Editor, Permission
  ui/theme/                Obsidian Dark colors
  ui/components/           Shared UI pieces
.github/workflows/         Automatic APK build and release
```

## Permissions

- `MANAGE_EXTERNAL_STORAGE` (Android 11+): full file access, needed by a file manager.
- `READ/WRITE_EXTERNAL_STORAGE` (Android 10 and older).

The app has no internet permission. No data leaves the device.
Deleted files are kept in the app's own Recycle Bin folder so they can be restored.
