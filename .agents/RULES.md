# Fable — AI Coding Agent Rules & Reference Index

All agent sessions must consult and adhere to the project standards defined across these documents:

## Source of Truth

Root `AGENTS.md`, `CODEX_ANTIGRAVITY_WORKFLOW.md`, accepted ADRs (`architecture/decisions/README.md`, especially ADR 009 and ADR 010), and the current Android source define the accepted architecture. Older `architecture/01..12-*.md` docs and deferred ADRs (`003`, `004`, `005`, `008`) are historical only unless a new ADR reintroduces them.

* **Root Agent Entrypoint:** `AGENTS.md`
* **Codex / Antigravity Split & Git Rules:** `CODEX_ANTIGRAVITY_WORKFLOW.md`
* **ADR Index:** `architecture/decisions/README.md`
* **Product Requirements Document:** `.agents/PRD.md`
* **System Architecture Overview:** `.agents/ARCHITECTURE.md`
* **Engineering Phases & Roadmap:** `.agents/PHASES.md`
* **Master Engineering Backlog:** `.agents/backlog.md`
* **Operational Playbooks & Gradle Commands:** `.agents/SKILLS.md`
* **Domain & Technical Glossary:** `.agents/GLOSSARY.md`
* **Troubleshooting Runbook:** `.agents/TROUBLESHOOTING.md`
* **Data Privacy & Security Policy:** `.agents/SECURITY.md`

### Technical Rules (`.agents/rules/`)
* `rules/01-architecture.md`: Offline-first Clean Architecture, UDF, and Room single source of truth.
* `rules/02-kotlin-compose.md`: Compose state hoisting, recomposition efficiency, and stability.
* `rules/03-room-database.md`: Room schema migrations, DAO queries, transactions, and Flow streams.
* `rules/04-testing.md`: Unit testing standards, Turbine for Flows, and Compose UI tests.
* `rules/05-git-workflow.md`: Conventional atomic commits and branch hygiene.
* `rules/06-reader-engine-and-parsing.md`: Reader layout, lazy rendering, progress persistence, and low-RAM rules.
* `rules/07-background-workers.md`: **Deferred (per ADR 009/010)** — WorkManager batch downloads are not active in the current codebase.
