# PawCare Clinic — Implementation & Verification Plan

## Phase Breakdown & Acceptance Gates

### Phase 0 — Baseline Setup & AI-Driven Documentation
- Establish repository hygiene with `.gitignore` excluding `.env`, `build/`, `.gradle/`, `node_modules/`, and `dist/`.
- Record an unmodified starter baseline commit before feature work.
- Author project guardrails ([AGENTS.md](../AGENTS.md)), functional/API specification ([docs/spec.md](./spec.md)), and this milestone plan ([docs/plan.md](./plan.md)).
- **Acceptance Gate:** `git log --oneline` shows a clean baseline, and `git status --ignored --short` confirms `.env` remains untracked.

### Phase 1 — MySQL Schema Evolution
- Extend `pawcare-clinic/database/init.sql` with `reschedule_count`, `total_fee`, `loyalty_code`, `discount`, `final_amount` (including safe defaults and backfill for completed seed stay `#5 Max`).
- Add the `reschedule_logs` table referencing `stays(id)` with cascade delete while keeping all 9 original seed stays unchanged.
- **Acceptance Gate:** Re-importing `init.sql` into MySQL 8 (`pawcare_db`) succeeds cleanly and returns expected schema and seed rows.

### Phase 2 — Backend Services & REST APIs (Problems 1–3)
- Implement domain entities, JPA repositories, DTO records, `StrictDateParser`, `SystemDateProvider`, `StayService`, `ReportService`, REST controllers (`StayController`, `ReportController`, `HealthController`), centralized error handling (`ApiException`, `GlobalExceptionHandler`), and `JacksonConfig` (`ACCEPT_FLOAT_AS_INT = false`).
- Enforce transactional consistency (`@Transactional` + `PESSIMISTIC_WRITE`) for booking, cancellation, rescheduling, and completion.
- **Acceptance Gate:** `gradle compileJava` completes cleanly with zero compiler errors under Java 17 and Gradle 8.x.

### Phase 3 — React Frontend Integration
- Create `frontend/src/api/pawcareApi.js` and modular UI components (`RescheduleModal`, `HistoryModal`, `CompleteModal`, `DailyReportCard`, `utils/format.js`) integrated into `App.jsx` and `styles.css`.
- Connect listing, search/filter, stay creation, cancellation, rescheduling with persistent history, completion with optional `PAW10`, and daily capacity/revenue reporting.
- **Acceptance Gate:** `npm install` and `npm run build` in `pawcare-clinic/frontend/` succeed with zero build errors.

### Phase 4 — Automated Tests, Security Review & Live End-to-End Checks
- Build comprehensive JUnit 5 + Mockito + `@WebMvcTest` (`MockMvc`) test suites covering Problems 1–3 and every boundary case.
- Conduct independent code and security review (OWASP checks, strict validation, LIKE wildcard escaping, concurrency locks, `.env` isolation).
- Run live Spring Boot (`PAWCARE_TODAY=2026-12-20`) with MySQL 8 and verify every success/error API path and UI flow end-to-end.
- **Acceptance Gate:** All backend tests pass (`gradle test --rerun-tasks`), live API responses match `docs/spec.md`, and frontend flows persist correctly across page reload with zero console errors.

### Phase 5 — Agent Diff Critique (`sample-agent.diff`) & Submission Audit
- Review `sample-agent.diff` strictly in read-only mode and document the 3 critical defects, production impact, and exact fixes in `submission.md`.
- Record verified runtime outputs, environment versions, build results, and Git audit logs in `submission.md`.
- **Acceptance Gate:** `sample-agent.diff` is untouched, working tree is clean via `git status`, and no secrets or build artifacts are tracked.
