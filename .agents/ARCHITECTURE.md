# Fable Android — System Architecture

## 1. High-Level Architecture

Fable Android follows an offline-first Clean Architecture pattern with Unidirectional Data Flow (UDF), aligned with the shared FastAPI backend (`fable-ios/backend`) per ADR 009 and ADR 010:

- **UI Layer (`ui/`):** Declarative Jetpack Compose + Material 3 screens (`LibraryScreen`, `ExploreScreen`, `WriteScreen`, `ShelfScreen`, `StoryDetailScreen`, `StoryReaderScreen`, `AccountScreen`), observed via immutable `StateFlow<UiState>` from `FableViewModel` and `AccountViewModel`.
- **Domain Layer (`domain/`):** Pure Kotlin models (`Story`, `Chapter`, `GenreCategory`, `Writer`, `ReaderPreferences`, `ReadingStats`, `UserProfile`), reading helpers (`ReaderPagePacker`, `ReaderProgressMapper`), and repository interfaces (`StoryRepository`, `AccountRepository`, `ReadingStatsRepository`, `ReaderPreferencesRepository`).
- **Data Layer (`data/`):**
  - **Local (`data/local/`):** Room SQLite (`FableDatabase`, currently v3) as the single source of truth (`stories`, `chapters`, `shelf_states`, `reading_sessions`, `reading_stats`), plus `SharedPreferences` for reader/server preferences and encrypted/private session & device identity stores (`SecureSessionStore`, `DeviceIdentityStore`).
  - **Remote (`data/remote/`):** OkHttp 5.3 + `kotlinx.serialization` (`FableApiService`) talking to the shared FastAPI `/api/v1/` endpoints.
  - **Manual DI (`FableApplication.kt`):** Constructs singletons directly without Hilt/Dagger overhead.

## 2. Mobile Infrastructure & Runtime Environment

- **Language & Build:** Kotlin `2.2.10`, Gradle Kotlin DSL (`gradle/libs.versions.toml`), KSP for Room schema export (`app/schemas/`).
- **SDK Targets:** `minSdk = 24` (Android 7.0), `targetSdk = 36`, `compileSdk = 37`.
- **Concurrency:** Kotlin Coroutines & `StateFlow` / `Flow`.
- **Image Pipeline:** Coil 3.3 (`coil-compose`, `coil-network-okhttp`) configured via `SingletonImageLoader.Factory` with low-RAM device bounds (ADR 010).
- **Native Parity APIs (Zero Extra Dependencies):** Built-in `android.speech.tts.TextToSpeech`, `AudioManager`, `android.media.session.MediaSession`, `WindowManager.LayoutParams.screenBrightness`, and `android.graphics.Canvas` for quote card rendering.

## 3. Explicitly Not Used in This Stack

Per ADR 009 and ADR 010, the following are **not** in the codebase and must not be added without an explicit superseding ADR:
- **Jsoup / Client-Side Web Extractors:** Provider integrations (Project Gutenberg, Standard Ebooks, MangaDex) live in the shared FastAPI backend.
- **WorkManager Batch Download Workers:** Chapters are fetched on demand and cached in Room.
- **Compose Navigation / Hilt / Retrofit / ExoPlayer / On-device Tunnel Daemons:** Avoided to keep APK size, startup time, and memory usage low on 2–3 GB RAM devices.

## 4. Security & Low-End Device Boundaries

- **Transport Security:** `usesCleartextTraffic="false"` in main `AndroidManifest.xml` (release builds require HTTPS); debug manifest permits LAN HTTP for local FastAPI development.
- **Account Scoping:** `shelf_states`, `reading_sessions`, and `reading_stats` are scoped by `ownerId` (`guest` when signed out), never leaking one user's state into another's.
- **Low-RAM Rendering:** No `Modifier.blur()`, no unbounded image caches, and no eager non-lazy loops over chapter text or manga panels.
