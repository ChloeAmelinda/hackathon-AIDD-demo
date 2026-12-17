# PawCare Clinic — AI Engineering Guardrails & Repository Rules

This document defines mandatory, verifiable engineering rules for every human developer and AI agent contributing to `pawcare-clinic` (Hackathon 01).

## 1. Security Boundaries & Protected Files
- **NEVER** read, open, print, log, or commit `pawcare-clinic/.env` or expose real database credentials anywhere in code, logs, or docs.
- **NEVER** edit or reformat `sample-agent.diff`; it is the immutable review baseline for Problem 4.
- **NEVER** track generated artifacts or dependency folders (`backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, `frontend/dist/`). Always inspect `git status` before staging commits.
- Every database query MUST use parameterized bindings (Spring Data derived queries or `@Query` with named parameters). Raw SQL string concatenation is strictly prohibited.

## 2. Deterministic System Date
- The clinic reference date is fixed at `TODAY = 2026-12-20`, configured exclusively through `pawcare.today` (`${PAWCARE_TODAY:2026-12-20}`).
- Business services MUST obtain the current date via `SystemDateProvider` and MUST NOT invoke `LocalDate.now()` directly.
- Keep the default date `2026-12-20` intact in `application.properties` and `database/init.sql`.

## 3. Code Structure, Naming & Dependencies
- Use clear, consistent English identifiers across all source files, classes, methods, variables, JSON payloads, and MySQL columns.
- Maintain the layered package layout under `com.pawcare`:
  - `config/` — framework configuration (`CorsConfig`, `JacksonConfig`)
  - `controller/` — REST endpoints (`HealthController`, `StayController`, `ReportController`)
  - `dto/` — API request/response models (never return JPA entities directly from controllers because `spring.jpa.open-in-view=false`)
  - `entity/` — JPA domain entities and enums (`Stay`, `RescheduleLog`, `KennelType`, `StayStatus`)
  - `exception/` — `ApiException` and `GlobalExceptionHandler`
  - `repository/` — Spring Data JPA repositories
  - `service/` — business logic and clock abstraction (`StayService`, `ReportService`, `SystemDateProvider`)
  - `util/` — shared helpers (`StrictDateParser`)
- Do not add unnecessary third-party libraries to `backend/build.gradle` or `frontend/package.json`.

## 4. Validation, Error Contract & Concurrency
- Parse all date inputs (`checkInDate`, `newDate`, `date`) with `DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT)` so nonexistent dates (`2026-02-31`, `2026-02-29`) fail with `400 Bad Request`.
- Disable float-to-integer coercion (`ACCEPT_FLOAT_AS_INT = false`) and validate `nights` as an integer within `1..30`.
- Return every API error as `{ "error": "<descriptive message>" }` using exact HTTP status semantics:
  - `400 Bad Request` — malformed payload/type, blank required field, invalid enum/status, invalid or past date, rescheduling to the same date, invalid `loyaltyCode`, or applying `PAW10` to stays with `< 2` nights.
  - `404 Not Found` — target stay ID does not exist.
  - `409 Conflict` — illegal status transition (`CANCELLED` / `COMPLETED`), kennel capacity full (`>= 4` `BOOKED` stays for the same `kennelType` on target `checkInDate`), reschedule quota exceeded (`>= 2`), or overdue stay (`daysBefore < 0`).
- Execute all state-mutating service operations inside `@Transactional` and acquire `PESSIMISTIC_WRITE` locks where concurrent capacity or status updates can race.

## 5. Verification & Git Discipline
- Only report features as complete after running real checks (Gradle test suite, live API calls backed by MySQL 8, `npm run build` in `frontend/`, and interactive UI verification).
- Every evidence snippet recorded in `submission.md` MUST reflect actual runtime output produced by the submitted codebase.
- Keep Git history clean with 1 untouched baseline commit followed by focused milestone commits, verified via `git status` and `git diff --stat`.
