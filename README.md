# Simple Music Player

A clean, lightweight, offline-first Android music player built with **Kotlin**, **Jetpack Compose**, **Material 3 Expressive**, and **Jetpack Media3**.

Designed to feel fluid, tactile, and effortless — with your newest songs always one tap away.

---

## Core Experience

- **Top Tabs (`Songs` & `Playlists`)**
  - **Songs:** Automatically sorted **newest first** (`DATE_ADDED DESC`) so newly added tracks are always at the top.
  - **Playlists:** Organize your local library into custom playlists.
  - Smooth horizontal swipe navigation between tabs backed by `HorizontalPager` and Material 3 Expressive spring physics.
- **Persistent Bottom Music Player**
  - Anchored floating/docked mini-player at the bottom with album artwork, track info, expressive play/pause morphing button, skip controls, and live progress indicator.
  - Expands smoothly into a full-screen **Now Playing** sheet with spring-based motion.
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
| Local Persistence | Room (Playlists) & Android `MediaStore` (Local Audio) |
| Async & State | Kotlin Coroutines & `StateFlow` |
| Build System | Gradle Kotlin DSL + Version Catalog (`libs.versions.toml`) |

---

## Project Structure

```text
SimpleMusicPlayer/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/simplemusicplayer/
│       │   ├── MainActivity.kt               # Edge-to-edge Compose host
│       │   ├── SimpleMusicApp.kt             # Application class
│       │   ├── data/
│       │   │   ├── model/                    # Song & Playlist immutable models
│       │   │   └── repository/               # MediaStore & Playlist repositories
│       │   ├── playback/                     # Media3 PlaybackService & controller
│       │   └── ui/
│       │       ├── theme/                    # MaterialExpressiveTheme, colors, typography
│       │       ├── state/                    # MusicPlayerViewModel & UI state
│       │       ├── screens/                  # HomeScreen, SongsTab, PlaylistsTab
│       │       └── components/               # Bottom MiniPlayer & ExpandedPlayerSheet
│       └── res/                              # App icons, strings, themes
├── gradle/
│   ├── libs.versions.toml                    # Centralized dependency versions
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

Or from the command line:
```bash
./gradlew assembleDebug
```

---

## Roadmap

- [x] **Phase 1:** Project scaffold, Material 3 Expressive theme, Top Tabs (`Songs` / `Playlists`), and interactive Bottom Music Player shell
- [ ] **Phase 2:** `MediaStore` audio scanner (newest songs first) + runtime audio permission flow
- [ ] **Phase 3:** Jetpack Media3 `PlaybackService` for background audio, notification controls, and real playback
- [ ] **Phase 4:** Room database for creating, editing, and playing custom playlists
- [ ] **Phase 5:** Swipe-to-skip gestures, dynamic album-art color extraction, and automated tests
