# Fable Android

Offline-first Android literature and manga reader built with Kotlin 2.2, Jetpack Compose (Material 3), and Room SQLite (`minSdk 24`, `targetSdk 36`). Companion to `fable-ios` and `fable-pwa`, integrating with the shared FastAPI backend for catalog discovery, accounts, community publishing, and shelf synchronization.

## Implemented Features

- **Offline-First Local Library (`FableDatabase` v4):** Room SQLite stores cached stories, chapters, account-scoped `shelf_states`, reading sessions, reading stats, and passage annotations (`AnnotationEntity`), retaining local library and progress data offline.
- **Multi-Source Discovery (`ExploreScreen`, `GenreDetailScreen`, `AuthorDetailScreen`):** Browse and search **Fable Originals**, **Project Gutenberg**, **Standard Ebooks**, and **MangaDex** via the shared backend catalog endpoints without client-side HTML scraping.
- **Prose Reader (`StoryReaderScreen`):** Continuous scroll and paginated book layouts (`ReaderPagePacker`, `ReaderProgressMapper`), 6 reader themes (`WHITE`, `PAPER`, `SEPIA`, `CHARCOAL`, `MIDNIGHT`, `OLED`), 4 fonts (`SERIF`, `SANS`, `ROUNDED`, `MONO`), adjustable font scale (`80%–150%`), line spacing, and persisted reader brightness.
- **Audio Narration & Annotations:** Native Android `TextToSpeech` narrator (`AndroidAudioNarrator`, `SpeechChunker`), in-book search (`InBookSearchSheet`), passage highlights and marginalia (`ReaderAnnotationSheets`), and low-RAM `Canvas` quote-card image export (`QuoteCardRenderer`) shared via `FileProvider`.
- **Manga Reader (`MangaReaderScreen`):** Lazy panel rendering for low-RAM devices with `MangaChapterPolicy` tap zones, progress tracking, and external URL safety checks.
- **Writer Studio & Account Lifecycle (`WriteScreen`, `AccountScreen`, `SettingsScreen`):** Local writer drafts (`SharedPreferencesWriterDraftRepository`), story create/edit/delete, authentication, reading statistics, runtime debug server URL switching (`SharedPreferencesServerConfigRepository`), and HTTPS App Links (`/s/`, `/u/` on `fable-api-cbo8.onrender.com`).

## Architecture & Directory Layout

- `app/src/main/java/com/example/fable/FableApplication.kt` — Manual dependency injection and low-RAM-aware Coil 3 `SingletonImageLoader.Factory`
- `app/src/main/java/com/example/fable/ui/` — Compose screens, reusable components, Material 3 theme/palettes, `FableApp` destination back stack, and `StateFlow` ViewModels (`FableViewModel`, `AccountViewModel`, `SettingsViewModel`)
- `app/src/main/java/com/example/fable/domain/` — Domain models, reading engines (`PacingEngine`, `ReaderPagePacker`, `ReaderPassageMatcher`, `ReaderProgressMapper`, `SpeechChunker`, `MangaChapterPolicy`), and repository interfaces
- `app/src/main/java/com/example/fable/data/` — Room entities/DAOs/migrations, `OkHttp` + `kotlinx.serialization` API client (`FableApiService`), `AndroidAudioNarrator`, `QuoteCardRenderer`, `SecureSessionStore`, and repository implementations
- `app/src/test/` & `app/src/androidTest/` — JVM unit tests (JUnit, Turbine, Coroutines Test) and instrumented Compose/Room migration tests
- `architecture/decisions/` — Accepted ADRs (`001`, `002`, `006`, `007`, `009`, `010`) and deferred ADRs

## Prerequisites & Setup

- **JDK 17** (Temurin 17 used in CI)
- **Android SDK** (`compileSdk` 37, `targetSdk` 36, `minSdk` 24)
- **Gradle Wrapper** (`./gradlew`, AGP `9.2.1`, Kotlin `2.2.10`, KSP `2.3.6`)

Debug builds default `BuildConfig.FABLE_API_BASE_URL` to `http://10.0.2.2:8001/api/v1/` and can be overridden via `-PfableApiBaseUrl=...`. Release builds require `-PfableReleaseApiBaseUrl=https://<host>/api/v1/`, validated by the `validateReleaseApiBaseUrl` Gradle task.

## Build, Lint & Test Commands

```bash
# Run JVM unit tests and Android lint
./gradlew :app:testDebugUnitTest :app:lintDebug

# Build debug APK and compile instrumentation tests
./gradlew :app:assembleDebug :app:compileDebugAndroidTestKotlin

# Run instrumented tests on a connected emulator or device
./gradlew :app:connectedDebugAndroidTest

# Build minified release APK (HTTPS /api/v1/ URL required)
./gradlew :app:assembleRelease -PfableReleaseApiBaseUrl=https://api.example.invalid/api/v1/
```

## Security & Performance Notes

- **Transport & Deep Links:** Release builds enforce `android:usesCleartextTraffic="false"` and reject non-HTTPS or private/loopback API hosts. `AndroidManifest.xml` registers `autoVerify="true"` HTTPS App Links for `/s/` and `/u/`.
- **Low-End Device Floor (`minSdk 24`):** Uses lazy Compose lists/pagers, avoids `Modifier.blur()`, caps Coil memory cache based on `ActivityManager.isLowRamDevice`, and shuts down `TextToSpeech` when narration stops or the reader closes.
- **Release Optimization:** `isMinifyEnabled = true` and `isShrinkResources = true` are enabled for `release` builds with rules in `app/src/main/keepRules/rules.keep`.

## License

MIT
