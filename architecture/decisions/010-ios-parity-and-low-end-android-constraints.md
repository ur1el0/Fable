# ADR 010: iOS Feature Parity & Low-End Android Constraints

## Status
Accepted

## Context
[ADR 009](009-ios-product-and-api-contract.md) aligned Fable Android with the shared Fable product and FastAPI contract, and recent UI work implemented core tabs and display options. However, several `fable-ios` features remain missing on Android: audio narration (`AVSpeechSynthesizer` + voice picker + lock-screen media controls), runtime server/tunnel switching, per-screen brightness, adaptive reading pacing, highlights/marginalia/quote cards, in-book search, a dedicated manga reader, Settings/Diagnostics, and full profile/writer management.

Meanwhile, Android targets `minSdk = 24` and must run smoothly without Out-Of-Memory (OOM) crashes or frame drops on low-end devices (2–3 GB RAM, budget GPUs). Two existing gaps threaten low-end stability today: `FableApplication` leaves Coil's `ImageLoader` unconfigured, and `ContinuousChapterList` renders all manga panel URLs eagerly inside a single `Column` loop (`forEachIndexed`).

## Options Considered
1. **Third-party library stack:** Add ExoPlayer/Media3, `navigation-compose`, Hilt, Retrofit, and a cloudflared/tunnel wrapper or Compose screenshot library.
   - *Rejected:* Adds megabytes of APK bloat, reflection/DI overhead, and multi-module complexity that violate deliberate minimalism for features already built into Android SDKs.
2. **Native Android SDK parity + bounded memory architecture (Chosen):** Keep the existing minimal stack (`Kotlin 2.2`, `Compose M3`, `Room 2.8.5`, `OkHttp 5.3`, `Coil 3.3`, manual DI) and implement missing iOS parity using zero-dependency native Android APIs and explicit low-RAM guardrails.

## Decision
1. **Zero New Dependencies for Parity Features:**
   - **Audio Narrator:** Use `android.speech.tts.TextToSpeech` with `UtteranceProgressListener`, `AudioManager` audio focus/ducking, and native `android.media.session.MediaSession` (`minSdk = 24 >= 21`) for lock-screen/notification controls. Lazy-initialize `TextToSpeech` only when playback begins, chunk utterances below `TextToSpeech.getMaxSpeechInputLength()`, prefer offline voices (`!voice.isNetworkConnectionRequired`), fall back from word-range highlighting (`onRangeStart`, API 26+) to sentence highlighting on API 24–25, and call `shutdown()` on stop/exit.
   - **Wireless & Tunnel Connectivity:** Keep `cloudflared` / `start_wireless_server.sh` on the host machine (`fable-ios/scripts/start_wireless_server.sh`). Never run a tunnel daemon on the phone. Add a runtime `ServerConfigStore` (`SharedPreferences`) and `baseUrlProvider: () -> String` in `FableApiService` supporting LAN IPs (debug only), HTTPS `*.trycloudflare.com` tunnel URLs, Render Cloud preset, and reset-to-default. Release builds remain HTTPS-only (`usesCleartextTraffic="false"`).
   - **Reader Ergonomics:** Implement per-window brightness via `WindowManager.LayoutParams.screenBrightness` (zero extra permissions; reset to `BRIGHTNESS_OVERRIDE_NONE` when leaving the reader), pure-Kotlin EMA `PacingEngine`, and background-threaded (`Dispatchers.Default`) in-book search with bounded results.
   - **Annotations & Quote Cards:** Store highlights and marginalia in a Room `v4` `annotations` table with a tested migration. Render shareable Quote Cards directly via native `android.graphics.Canvas` to a capped-width `Bitmap` (`<= 1080px`) off the main thread, sharing via `FileProvider` and saving via `MediaStore`, then `recycle()`ing the bitmap.
   - **Navigation:** Replace loose boolean routing flags in `FableApp.kt` with a lightweight sealed `AppDestination` back stack instead of adding `navigation-compose`.
   - **Runtime Diagnostics (No Bundled Test Runner):** Replace iOS's `SystemDiagnosticsSheet` (which bundles unit-test assertions into the app binary) with a live runtime diagnostics screen measuring `/api/v1/health` latency, active server URL, Room entity counts, and Coil disk/memory cache usage. Keep unit tests strictly in `src/test`.
2. **Low-End Device Performance Floor:**
   - **Bounded Coil `ImageLoader`:** Implement `SingletonImageLoader.Factory` in `FableApplication`, checking `ActivityManager.isLowRamDevice`: cap memory cache at `15%` of available app memory (`20–25%` otherwise), cap disk cache at `50–100 MB`, enable `Bitmap.Config.RGB_565` for opaque covers/panels, and disable crossfade animations on low-RAM devices.
   - **Lazy Prose & Manga Rendering:** Split long prose chapters by paragraph inside `LazyColumn`, and move manga playback into a dedicated lazy `MangaReaderScreen` (Webtoon `LazyColumn` / Paged LTR & RTL `HorizontalPager`, one panel per item) to eliminate the eager `forEachIndexed` OOM hazard.
   - **No GPU Blur:** Prohibit `Modifier.blur()` across overlays and bottom bars; use translucent surfaces with hairline borders instead.

## Trade-offs & Cost
- **Positive:** Zero new Gradle dependencies, minimal APK size growth, full `minSdk = 24` compatibility, and predictable memory bounds on 2–3 GB RAM devices.
- **Negative:** Native `TextToSpeech` voice quality depends on the OEM/Google TTS engine installed on the device, and `Canvas`-drawn quote cards require maintaining one custom layout routine alongside Compose previews.
- **Migration Risk:** Room `v3 -> v4` migration for `annotations` must ship with exported schema JSON and `MigrationTestHelper` verification.

## Consequences
- All 5 parity phases in `.agents/PHASES.md` must conform to this native, zero-bloat architecture.
- Manga stays enabled in Fable Android, gated on resolving the eager decoding bug via lazy `MangaReaderScreen` in Phase 4.
- Any proposal to introduce a new third-party library requires an explicit superseding ADR.
