# Fable Android — Agent Entrypoint

This file is the single root contract for both **Codex** and **Antigravity** working in `fable-android`.

## 1. Source of Truth & Authority

- **Binding Authority:** The current Kotlin/Compose codebase and accepted ADRs (`001`, `002`, `006`, `007`, `009`, `010`) in `architecture/decisions/README.md` supersede older planning documents (`architecture/01..12-*.md` and deferred ADRs `003`, `004`, `005`, `008`).
- **Shared Product Contract:** Per ADR 009, the shared FastAPI backend (`fable-ios/backend`) owns catalog providers (Fable Originals, Project Gutenberg, Standard Ebooks, MangaDex), authentication, publishing, and shelf/stats synchronization. Android must never duplicate website scrapers.
- **Sibling Workflow:** Read `CODEX_ANTIGRAVITY_WORKFLOW.md` for writer/reviewer roles, branching, and atomic commit rules, and `.agents/RULES.md` for indexed technical rules.

## 2. Execution Mode

- **Default:** **Autonomous milestone-by-milestone** — implement one scoped milestone on a dedicated branch, run real verification, create separated atomic commits, and pause for user/PR review before starting the next milestone.
- **Guided Override:** Switch to **Guided step-by-step** (6-stage lifecycle: Concept & Rationale -> Pause & Confirm -> Apply Changes -> Verify -> Atomic Commit -> Update Progress) whenever the user requests step-by-step teaching.

## 3. Zero Sugar-Coating & Deliberate Minimalism

- **Smallest Viable Architecture:** Keep the current lean stack (`Kotlin 2.2`, `Jetpack Compose Material 3`, `Room 2.8.5`, `OkHttp 5.3`, `kotlinx.serialization`, `Coil 3.3`, manual DI in `FableApplication`).
- **No Speculative Dependencies:** Do **not** add Hilt/Dagger, Retrofit, WorkManager, Jsoup, `navigation-compose`, ExoPlayer/Media3, or third-party TTS SDKs without an explicit accepted ADR explaining *(a)* the concrete requirement, *(b)* why native Android SDKs cannot meet it, and *(c)* APK/RAM/maintenance cost.
- **Native Parity First:** Implement missing `fable-ios` features using built-in Android SDK APIs (`TextToSpeech`, `AudioManager`, `android.media.session.MediaSession`, `WindowManager.LayoutParams.screenBrightness`, `android.graphics.Canvas` + `FileProvider`/`MediaStore`, and a lightweight sealed `AppDestination` back stack).
- **No God Files:** Split screens/components exceeding ~300 lines into focused domain/feature modules (`ui/screens/components/`, `domain/reading/`, `data/...`). Keep UI declarative and push network/persistence/audio logic into repositories, services, and ViewModels.

## 4. Low-End Device Performance Floor (`minSdk = 24`, 2–3 GB RAM)

- **Coil Memory & Bitmap Bounds:** Configure `SingletonImageLoader.Factory` in `FableApplication` with `ActivityManager.isLowRamDevice` detection (15% memory cache cap on low-RAM devices, 20–25% otherwise; `50–100 MB` disk cache; `RGB_565` bitmap config for opaque images and no crossfade on low-RAM devices).
- **Lazy Rendering Only:** Never render all chapters or all manga panels inside a non-lazy `Column`/`forEach`. Split long prose chapters into paragraph items and render manga one panel per `LazyColumn` / `HorizontalPager` item.
- **No GPU-Heavy Blur:** Never use `Modifier.blur()` for glassmorphism (unsupported below API 31 and expensive on budget GPUs). Use translucent surfaces with subtle borders.
- **TTS Resource Lifecycle:** Lazy-initialize `TextToSpeech` only when playback starts, chunk text below `TextToSpeech.getMaxSpeechInputLength()`, prefer offline voices when available, and call `shutdown()` when leaving the reader or stopping playback.
- **Release Optimization:** Keep `isMinifyEnabled = true` and `isShrinkResources = true` in release builds.

## 5. Security, Privacy & Data Integrity Floor

- **Single Source of Truth:** Room SQLite (`fable.db`) is the local source of truth for cached stories, chapters, account-scoped `shelf_states`, reading sessions, and annotations. Never wipe local user data on transient network errors.
- **Immutable UI State:** ViewModels must keep `MutableStateFlow` private and expose read-only `StateFlow` (`asStateFlow()`).
- **Transport Hygiene:** Release builds enforce HTTPS-only API URLs (`usesCleartextTraffic="false"`). Runtime server switching (`ServerConfigStore`) permits LAN HTTP only in debug builds and must never run an on-device tunnel daemon.
- **No Secrets or PII in Logs/Git:** Never log bearer tokens, passwords, reset tokens, or raw PII. Never commit `.env`, `.jks`/`.keystore` files, or local SQLite dumps.
- **Zero Production Test Bundling:** Never ship unit/contract test classes inside release APKs for diagnostics; use live runtime checks (`/api/v1/health`, Room row counts, Coil cache size) instead.

## 6. Verification & On-Demand Skills

- **Real Verification Commands (run from repo root):**
  - `./gradlew testDebugUnitTest`
  - `./gradlew lintDebug`
  - `./gradlew assembleDebug`
  - `./gradlew connectedDebugAndroidTest` *(when an emulator or physical device is connected)*
- **No Phantom Passes:** Never report a check, test, or build as passing unless that exact command ran after the final edit and succeeded.
- **On-Demand Skill Playbooks:** Do not preload skills on normal prompts. When doing security/OWASP audits, production audits, anti-slop UI polish, bloat cleanup, or reverse-engineering, read `/mnt/shared/obsidian-vault/30-Reference/Agent-Playbooks.md` and load only the matching playbooks from `/mnt/shared/.agent-skills`.
