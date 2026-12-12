# Fable Android Delivery Phases

This roadmap tracks full `fable-ios` feature parity on Android with low-end device optimization (`minSdk = 24`, 2–3 GB RAM) per ADR 009 and ADR 010. Each phase runs on a scoped feature branch and must pass `./gradlew testDebugUnitTest`, `./gradlew lintDebug`, and `./gradlew assembleDebug` (plus `connectedDebugAndroidTest` when a device/emulator is attached) before moving on.

## Phase 0: Governance Reconciliation & Baseline (Current)
- Reconcile `AGENTS.md`, `CODEX_ANTIGRAVITY_WORKFLOW.md`, `.agents/` docs, and `architecture/decisions/` (`README.md`, ADR 010, deferred ADRs `003`/`004`/`005`/`008`).
- Record baseline `./gradlew testDebugUnitTest lintDebug` results before modifying Kotlin code.

## Phase 1: Low-RAM Foundation, Settings & Dynamic Server URL
- Configure bounded Coil `SingletonImageLoader.Factory` (`ActivityManager.isLowRamDevice` -> 15% memory cap, `RGB_565`, no crossfade, 50–100 MB disk cap).
- Replace loose routing booleans in `FableApp.kt` with a sealed `AppDestination` back stack.
- Add `ServerConfigStore` + dynamic `baseUrlProvider` in `FableApiService` (LAN HTTP in debug only, HTTPS Cloudflare tunnel / Render Cloud in all builds).
- Add `SettingsScreen`: App Theme override (`System` / `Light` / `Dark` wired into `FableTheme`), default reader settings, haptic feedback toggle, image cache size & Clear button, auto-archive completed toggle, Server URL switcher, and live runtime Health Diagnostics (`/api/v1/health` latency, server URL, Room counts, cache size).

## Phase 2: Audio Narrator (`TextToSpeech`) & Reader Ergonomics
- Implement native `AudioNarratorController` (`TextToSpeech` + `UtteranceProgressListener` + `AudioManager` ducking + `MediaSession` controls) with lazy init, sentence chunking under `getMaxSpeechInputLength()`, `0.75x–1.75x` speed, offline-first `VoiceSelectionSheet`, spoken highlight (word range on API 26+, sentence fallback on API 24–25), and `shutdown()` cleanup.
- Add per-window `screenBrightness` slider in `ReaderDisplayOptionsSheet` (restored on exit).
- Add pure-Kotlin EMA `PacingEngine` (WPM + estimated minutes remaining) and fix `ReaderFont.ROUNDED` OEM fallback.

## Phase 3: Highlights, Marginalia, In-Book Search & Quote Cards
- Upgrade Room database `v3 -> v4` with an `annotations` table, exported schema JSON, and tested `Migration(3, 4)`.
- Add paragraph selection/highlighting/marginalia sheet, Markdown export, and `Canvas`-rendered `QuoteCard` (`<= 1080px` off-main-thread `Bitmap` + `FileProvider` share / `MediaStore` save + `recycle()`).
- Add background-threaded (`Dispatchers.Default`) in-book search across cached chapters with snippet jump.

## Phase 4: Dedicated Low-RAM Manga Reader
- Remove the eager `forEachIndexed` manga loop from `ContinuousChapterList`.
- Build `MangaReaderScreen` with one-panel-per-item `LazyColumn` (Webtoon) and `HorizontalPager` (Paged LTR / Manga RTL), 3-zone tap navigation, page scrubber, pinch-to-zoom, night ink-invert color matrix, chapter picker, and official release browser handoff.

## Phase 5: Discovery, Profile & Writer Parity
- Add Standard Ebooks provider support, `GenreDetailScreen` (follow toggle + filters), and `AuthorDetailScreen`.
- Add Delete Account (`DELETE /auth/me`), Edit & Delete published stories (`PATCH`/`DELETE /stories/{id}`), Avatar glyph picker, and Share Profile.
- Add autosaved local Writer drafts (title, genre, chapter title, synopsis, manuscript) and Published confirmation sheet.

## Deferred
- Client-side website scraping, plugin extractors, and WorkManager batch download queues remain deferred per ADR 009 and ADR 010.
