---
trigger: always_on
---

# Reader Engine & Low-RAM Rendering Guidelines

These rules govern Compose text rendering, lazy pagination, manga panels, native audio narration, and reading progress persistence in Fable Android per ADR 009 and ADR 010.

*(Note: Client-side HTML scraping and Jsoup sanitization are deferred per ADR 009; the shared FastAPI backend supplies sanitized story/chapter payloads.)*

---

### 1. Lazy Rendering & Memory Bounds
- **Rule**: Never render unbounded chapters or manga image lists eagerly inside a non-lazy `Column` or `forEach` loop.
- **Practice**:
  - Split long prose chapters by paragraph inside `LazyColumn` so Compose recycles off-screen text blocks.
  - Render manga panels strictly one panel per item in `LazyColumn` (Webtoon) or `HorizontalPager` (Paged LTR / RTL).
  - Never use `Modifier.blur()` on reader overlays or glass surfaces (`minSdk = 24`, expensive on low-end GPUs).

---

### 2. Reader Layout & Progress Persistence
- **Rule**: Reading progress must be calculated and saved off the main thread without disk thrashing.
- **Practice**:
  - In **Paging Mode**, track `currentPage` and `totalPages`, packing pages deterministically via `ReaderPagePacker`.
  - In **Continuous Scroll Mode**, track `firstVisibleItemIndex` and scroll offset, debouncing Room writes (`>= 500ms`–`900ms`).
  - Restore exact chapter and scroll/page position when reopening a cached story offline.

---

### 3. Native Audio Narration (`TextToSpeech`)
- **Rule**: Avoid third-party TTS/player bloat and prevent memory or audio-focus leaks.
- **Practice**:
  - Lazy-initialize `android.speech.tts.TextToSpeech` only when the user starts playback, and always call `stop()` + `shutdown()` when leaving the reader or stopping narration.
  - Chunk chapter text by sentence below `TextToSpeech.getMaxSpeechInputLength()`.
  - Request `AudioManager` transient/playback focus with ducking and wire `MediaSession` transport controls without extra dependencies.

---

### 4. Ergonomics & Accessibility
- **Rule**: Preserve comfortable reading controls across all screen sizes and `minSdk = 24+` devices.
- **Practice**:
  - Support dynamic font scaling (`80%–150%`), font styles (`Serif`, `Sans`, `Rounded`, `Mono`), line spacing, and 6 themes (`White`, `Paper`, `Sepia`, `Charcoal`, `Midnight`, `OLED`).
  - Restore `WindowManager.LayoutParams.screenBrightness` to `BRIGHTNESS_OVERRIDE_NONE` when leaving the reader.
  - Maintain `>= 48.dp` touch targets on reader controls.
