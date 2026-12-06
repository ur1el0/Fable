# Fable Android Product Requirements

## Product Intent

Fable Android is the native Kotlin and Jetpack Compose client for the shared Fable product. It provides full feature parity with `fable-ios` for discovery, reading, audio narration, annotations, shelf sync, writing, and account management while staying fast and memory-safe on low-end Android devices (`minSdk = 24`, 2–3 GB RAM).

Android and iOS share the Fable FastAPI service (`fable-ios/backend`) for catalogs, provider integrations, authentication, publishing, and cross-device shelf and reading-stat synchronization.

## Audience

- Readers discovering and reading curated prose and manga (including on budget Android hardware).
- Readers who need previously cached stories, chapters, and highlights available offline.
- Writers who create an account, draft manuscripts, and publish or manage stories on Fable.

## Product Requirements

### Discovery, Providers, and Catalogs
- Support Fable Originals, Project Gutenberg, Standard Ebooks, and MangaDex catalogs via the shared FastAPI API.
- Support `GenreDetailScreen` (genre follow toggle + All/Popular/Editor's Pick/Quick Reads filters) and `AuthorDetailScreen` (writer biography/works discovery).
- Cache catalog metadata in Room so previously fetched stories remain accessible when network refreshes fail.
- Hydrate chapter bodies on demand and preserve existing cached chapter content on partial or failed refreshes.

### Prose Reader, Audio Narration & Ergonomics
- Support Scroll and Paginated (tap-to-turn) layouts, 4 font styles (`Serif`, `Sans`, `Rounded`, `Mono`), `80%–150%` font scaling, 6 reading themes (`White`, `Paper`, `Sepia`, `Charcoal`, `Midnight`, `OLED`), and 3 line spacings, persisted locally.
- Provide native `TextToSpeech` narration (`0.75x–1.75x` playback speed, offline-first voice picker, spoken passage highlighting, `AudioManager` ducking, and `MediaSession` lock-screen/notification controls) with lazy initialization and deterministic `shutdown()` cleanup.
- Provide per-window screen brightness adjustment inside Display Options without extra permissions.
- Track adaptive reading velocity (WPM EMA) and estimated minutes remaining (`PacingEngine`).
- Support background-threaded in-book search across cached chapters with snippet previews and jump-to-passage.
- Support Room-persisted paragraph highlights and marginalia notes (`annotations`), Markdown export, and `Canvas`-rendered Quote Card sharing/saving.

### Manga Reader (Low-RAM Safe)
- Provide a dedicated lazy `MangaReaderScreen` supporting Webtoon vertical scroll, Paged LTR, and Manga RTL modes, 3-zone tap navigation, page scrubber, pinch-to-zoom, night ink-invert filter, chapter selector, and official licensed release browser handoff.
- Render strictly one panel per lazy item with bounded Coil memory/disk caching (`RGB_565` and disabled crossfade on low-RAM devices).

### Library, Shelf, Settings & Diagnostics
- Show cached stories scoped by `ownerId` (`guest` when signed out), supporting bookmarks, progress, completion, and auto-archive completed toggle.
- Reconcile local shelf changes and reading-session outbox records with the shared backend when signed in.
- Provide `SettingsScreen`: App Theme override (`System` / `Light` / `Dark`), default reader settings, haptic feedback toggle, Coil image cache usage + clear cache, runtime Backend Server URL switcher (LAN HTTP in debug, HTTPS Cloudflare tunnel / Render Cloud in all builds), and live runtime health diagnostics (`/api/v1/health` latency, server URL, Room counts, cache size).

### Accounts & Writer's Studio
- Support registration, sign-in, password reset, profile editing (with avatar glyph selection and profile sharing), sign-out, and permanent account deletion (`DELETE /auth/me`).
- Support autosaved local Writer drafts (title, genre, chapter title, synopsis, manuscript), story publishing, Published confirmation sheet, and editing/deleting published stories (`PATCH`/`DELETE /stories/{id}`).

## Explicit Non-Goals (Current Scope)
- **No On-Device Tunnel Daemon:** `cloudflared` runs on the developer host (`fable-ios/scripts/start_wireless_server.sh`), never inside the Android app.
- **No Production Test Bundling:** Never embed unit/contract test runners into release APKs for diagnostics.
- **No Client-Side Website Scraping or WorkManager Batch Queues:** Deferred per ADR 009/010.
- **No GPU Blur Effects:** Never use `Modifier.blur()` in UI chrome.
