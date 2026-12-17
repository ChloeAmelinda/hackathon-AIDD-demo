# PawCare Clinic — Implementation & Verification Plan

## Milestone Breakdown

### M0 — Repository Baseline & AI-Driven Documentation
- Initialize Git repository with strict `.gitignore` blocking `.env`, `build/`, `.gradle/`, `node_modules/`, `dist/`.
- Create unmodified baseline commit (`chore: initial starter-kit baseline`).
- Author `AGENTS.md`, `docs/spec.md`, and `docs/plan.md`.
- **Verification:** `git log --oneline`, `git status --ignored --short` confirms `.env` is ignored and untracked.

### M1 — Database Schema Extension
- Update `pawcare-clinic/database/init.sql` to add `reschedule_count`, `total_fee`, `loyalty_code`, `discount`, `final_amount` (with defaults + backfill for `COMPLETED` seed #5 `Max`) and create `reschedule_logs` table with FK to `stays(id)`.
- Preserve all 9 original seed stays verbatim.
- **Verification:** Execute `init.sql` against MySQL 8 (`pawcare_db`) and query `stays` & `reschedule_logs`.

### M2 — Backend Implementation (Problems 1, 2, 3)
- Build `entity/`, `repository/`, `dto/`, `util/StrictDateParser`, `service/SystemDateProvider`, `service/StayService`, `service/ReportService`, `controller/StayController`, `controller/ReportController`, `exception/ApiException`, `exception/GlobalExceptionHandler`, and `config/JacksonConfig` (disallow float-to-int coercion).
- **Verification:** `gradle.bat compileJava` succeeds with 0 errors using Gradle 8.14.3 and Java 17.

### M3 — Frontend React Integration
- Add `frontend/src/api/pawcareApi.js` and modular components / updated `App.jsx` + `styles.css`.
- Connect create stay, search/filter stays, cancel stay, reschedule modal + persistent history panel, complete stay modal with optional `PAW10`, and daily capacity/revenue report card.
- **Verification:** `npm install` & `npm run build` in `pawcare-clinic/frontend/` pass with 0 errors.

### M4 — Automated Testing, Independent Review & Live End-to-End Verification
- Write JUnit 5 + Mockito + `@WebMvcTest` (`MockMvc`) test suites covering Problems 1–3 and all edge cases.
- Run independent `security-code-reviewer` audit (OWASP, input validation, concurrency, `.env` safety).
- Run live Spring Boot (`PAWCARE_TODAY=2026-12-20`) against MySQL 8 and execute real API & browser UI checks covering every success and error case.
- **Verification:** `gradle.bat test` passes 100%, live API responses match spec 100%, React UI works end-to-end with persistence across reload and 0 console errors.

### M5 — Problem 4 Critique, Evidence Documentation & Final Git Audit
- Document the 3 critical bugs in `sample-agent.diff` into `submission.md` (without editing `sample-agent.diff`).
- Populate real runtime inputs/outputs in `submission.md` (Sections 1–6) and environment versions.
- Run final `git log --oneline`, `git diff --stat`, `git status` audit ensuring clean working tree and zero secret/artifact leaks.
