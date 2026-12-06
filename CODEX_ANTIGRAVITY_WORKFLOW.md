# Codex ↔ Antigravity Collaboration Workflow

This document defines how **Codex** and **Antigravity** collaborate safely on `fable-android`.

## 1. Writer vs. Read-Only Reviewer Split

- **Default Assignment:**
  - **Codex:** Lead Planner & Read-Only Reviewer (architecture critique, milestone scoping, diff/security/test review).
  - **Antigravity:** Implementer & Verifier (writes code/tests on feature branches, executes Gradle/ADB verification, prepares atomic commits).
  - *(Roles may be inverted explicitly by the user for a given task.)*
- **Single-Writer Rule:** Never let both agents edit the same worktree simultaneously. Use a separate branch or git worktree if parallel exploration is needed.
- **Shared Memory Sync:** Read `get_shared_thread` at session start and call `append_shared_turn` after completing any substantive milestone or review.

## 2. Branching & Pull Request Discipline

- **No Direct Pushes to `main`:** Every change happens on a dedicated branch (`feat/<scope>`, `fix/<scope>`, `refactor/<scope>`, `chore/<scope>`). Inspect `git status -sb` before editing.
- **Remote Push Gate:** Do not push branches or open PRs unless explicitly asked; prepare local commits and an **emoji-free**, markdown-formatted **PR Title and Body** ready to paste.
- **Destructive / Release Gate:** Production releases, live backend changes, destructive database resets, or schema removals require explicit user confirmation.

## 3. Milestone Execution Contract

1. **Scope Check:** Confirm the milestone fits accepted ADRs (`architecture/decisions/README.md`) and low-end device constraints (`AGENTS.md`). If code/test reality conflicts with the plan, stop, record the evidence, and propose a minimal ADR/plan update before improvising.
2. **Implement & Test Together:** Keep tests in the same commit as the behavior they verify (positive + negative/edge cases).
3. **Verify Before Claiming:** Run `./gradlew testDebugUnitTest`, `./gradlew lintDebug`, and `./gradlew assembleDebug` (plus `connectedDebugAndroidTest` when a device/emulator is attached). Log exact commands and observed counts.

## 4. Atomic Separated Commits

Use Conventional Commits (`feat`, `fix`, `refactor`, `perf`, `docs`, `chore`, `ci`) with a concise scope: `type(scope): imperative summary`.

- **Separate by Architectural Concern:** Never bundle schema migrations, domain logic, network/API changes, UI screens, and docs into one commit:
  - `feat(schema): ...` / `fix(migrations): ...` — Room entities, DAOs, migrations, exported `app/schemas/*.json`, migration tests
  - `feat(domain): ...` / `fix(domain): ...` — Domain models, pure logic (e.g., pacing, pagination), repository contracts + unit tests
  - `feat(data): ...` / `fix(api): ...` — `FableApiService`, DTOs, stores/repositories, Coil config + repository/API tests
  - `feat(ui): ...` / `perf(ui): ...` — Compose screens/components, theme tokens, ViewModels + UI/ViewModel tests
  - `docs(adr): ...` / `docs(governance): ...` — ADRs, `AGENTS.md`, `.agents/` docs, runbooks
- **Explicit File Manifests:** Never run blind `git add -A` or `git add .`. Always list exact repository-relative paths in separate `git add <paths>` and `git commit -m "..."` commands, then verify with `git log --stat`.
