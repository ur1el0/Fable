# Architecture Decision Records (ADR) Index

All material architectural, dependency, persistence, and boundary decisions for `fable-android` are recorded here. Agents and contributors must read the relevant accepted ADRs before modifying a boundary.

## Active (Accepted)

| ID | Title | Summary |
| :--- | :--- | :--- |
| [001](001-offline-first-room-sqlite.md) | Offline-First Architecture & Room SQLite Single Source of Truth | Room SQLite (`fable.db`) is the local source of truth for cached stories, chapters, shelf state, and reading sessions. |
| [002](002-jetpack-compose-material3.md) | Jetpack Compose & Material 3 Presentation Baseline | Declarative Compose + Material 3 UI without XML View hierarchies. |
| [006](006-stateflow-unidirectional-data-flow.md) | StateFlow & Unidirectional Data Flow (UDF) | Immutable `StateFlow` UI state exposed from ViewModels with one-way event flow. |
| [007](007-coil-image-caching-pipeline.md) | Coil Image Caching Pipeline & Memory Limits | Bounded Coil 3 image pipeline respecting low-RAM device memory and disk caps. |
| [009](009-ios-product-and-api-contract.md) | Android Product Alignment With Fable-IOS | Aligns Android domain models, UI flows, and FastAPI backend contracts with `fable-ios`; defers client-side scraping. |
| [010](010-ios-parity-and-low-end-android-constraints.md) | iOS Feature Parity & Low-End Android Constraints | Native zero-dependency parity choices (`TextToSpeech`, `MediaSession`, `Canvas`, dynamic server URL) and low-RAM rendering floor. |

## Deferred / Superseded

| ID | Title | Status & Reason |
| :--- | :--- | :--- |
| [003](003-modular-source-extractor-architecture.md) | Modular Source Extractor Architecture | **Deferred (Superseded by ADR 009)** — Catalog/provider extraction lives in the shared FastAPI backend. |
| [004](004-workmanager-for-background-downloads.md) | WorkManager for Background Chapter Downloads | **Deferred (Superseded by ADR 009)** — Chapters are hydrated on demand via the backend API and cached in Room. |
| [005](005-okhttp-and-jsoup-content-pipeline.md) | OkHttp & Jsoup Content Scraping Pipeline | **Deferred (Superseded by ADR 009)** — OkHttp remains for FastAPI JSON calls; Jsoup HTML scraping is unused. |
| [008](008-scoped-storage-and-chapter-persistence.md) | Scoped Storage Sandboxing & Chapter Persistence | **Partially Superseded by ADR 009** — Chapter bodies live in Room (`chapters` table); app-internal scoped storage remains active for Coil cache and exported quote cards. |
