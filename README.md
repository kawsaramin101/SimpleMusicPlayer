# Simple Music Player

A clean, lightweight, offline-first Android music player built with **Kotlin**, **Jetpack Compose**, **Material 3 Expressive**, and **Jetpack Media3**.

Designed to feel fluid, tactile, and effortless — with your newest songs always one tap away.

---

## Features

- **Top Tabs (`Songs` & `Playlists`)**
  - **Songs:** Automatically scans local audio via `MediaStore` sorted **newest first** (`DATE_ADDED DESC`) with live `ContentObserver` updates when new tracks are added.
  - **Playlists:** Create, rename, and delete custom playlists persisted locally; add/remove tracks via a bottom sheet; play or shuffle any playlist from its detail view.
  - Smooth horizontal swipe navigation between tabs backed by `HorizontalPager` and Material 3 Expressive spring physics.
- **Persistent Bottom Music Player**
  - Floating mini-player anchored at the bottom with album artwork (Coil 3), track info, shape-morphing play/pause button, skip controls, and live progress indicator.
  - **Swipe left/right** on the mini-player to skip to the next or previous track with spring snap-back.
  - Tap to expand smoothly into a full-screen **Now Playing** sheet (with drag-down to dismiss, tactile scaling artwork, interactive scrubber, shuffle, and repeat modes).
- **Background Playback (Jetpack Media3)**
  - Powered by `ExoPlayer` inside a `MediaSessionService` (`PlaybackService`) with audio focus handling, headphone-unplug pause (`handleAudioBecomingNoisy`), and system lock-screen / notification controls.
- **Material 3 Expressive Design**
  - Built on `MaterialExpressiveTheme` with `MotionScheme.expressive()` spring animations.
  - Dynamic Color support on Android 12+ (Material You) with an expressive fallback palette for older versions.
  - Edge-to-edge layout across light and dark themes.

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| Language | Kotlin 2.2 |
| UI Framework | Jetpack Compose (Compose BOM `2026.12.00`) |
| Design System | Material 3 Expressive (`androidx.compose.material3`) |
| Audio Playback | Jetpack Media3 (`ExoPlayer` + `MediaSessionService`) |
| Image Loading | Coil 3 (`coil-compose`) |
| Local Library | Android `MediaStore` + `ContentObserver` |
| Playlist Storage | Atomic local JSON persistence (`JsonFilePlaylistStorage`) |
| Async & State | Kotlin Coroutines & `StateFlow` |
| Build System | Gradle Kotlin DSL + Version Catalog (`libs.versions.toml`) |

---

## Project Structure

```text
SimpleMusicPlayer/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│   │   │   ├── java/com/kerneltweakers/simplemusicplayer/
│       │   │   ├── MainActivity.kt               # Edge-to-edge Compose host
│       │   │   ├── SimpleMusicApp.kt             # Application container
│       │   │   ├── data/
│       │   │   │   ├── model/                    # Song & Playlist immutable models
│       │   │   │   ├── local/                    # MediaStoreScanner & JsonFilePlaylistStorage
│       │   │   │   └── repository/               # PlaylistRepository
│       │   │   ├── playback/                     # Media3 PlaybackService & PlaybackController
│       │   │   └── ui/
│       │   │       ├── theme/                    # MaterialExpressiveTheme, colors, typography
│       │   │       ├── state/                    # MusicPlayerViewModel & UI state
│       │   │       ├── screens/                  # HomeScreen, SongsTab, PlaylistsTab, PlaylistDetailScreen
│       │   │       └── components/               # ExpressiveMiniPlayer, ExpandedPlayerSheet, AlbumArtwork, Dialogs
│       │   └── res/                              # App icons, strings, themes
│       └── test/java/com/kerneltweakers/simplemusicplayer/      # Unit tests (PlaylistRepositoryTest, SongModelTest)
├── gradle/
│   ├── libs.versions.toml                        # Centralized dependency versions
│   └── wrapper/gradle-wrapper.properties
├── build.gradle.kts
├── settings.gradle.kts
└── README.md
```

---

## Getting Started

### Prerequisites
- **Android Studio** (Ladybug or newer recommended)
- **JDK 21**
- **Android SDK 36** (Min SDK 26 / Android 8.0)

### Build & Run
1. Open the `SimpleMusicPlayer` directory in Android Studio.
2. Let Gradle sync dependencies from `gradle/libs.versions.toml`.
3. Select an Android emulator or physical device (API 26+) and click **Run**.
4. Grant audio permission when prompted to load your local songs.

Or from the command line (once Gradle wrapper is initialized):
```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```
