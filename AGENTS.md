# PawCare Clinic — Project Conventions & AI Engineering Rules

These rules are concrete, verifiable constraints for all human and AI contributors working on `pawcare-clinic` (Hackathon 01).

## 1. Security & Forbidden Files
- **NEVER** open, read, print, log, or commit `pawcare-clinic/.env` or any real database password.
- **NEVER** modify `sample-agent.diff` (used verbatim as the review artifact for Problem 4).
- **NEVER** commit build or dependency directories (`backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, `frontend/dist/`). Verify with `git status` before every commit.
- All SQL/JPA queries MUST use parameterized bindings (Spring Data derived queries or `@Query` named parameters); string concatenation in SQL is forbidden.

## 2. System Date & Determinism
- Default system date is `TODAY = 2026-12-20`, read strictly from `pawcare.today` (`${PAWCARE_TODAY:2026-12-20}`).
- Never call `LocalDate.now()` directly inside business logic; always read through `SystemDateProvider`.
- Do not alter the default `2026-12-20` in `application.properties` or `database/init.sql`.

## 3. Code & Naming Standards
- All new files, classes, methods, variables, JSON fields, and MySQL columns MUST use clear, descriptive English names.
- Backend package layout under `com.pawcare`:
  - `entity/` — JPA entities (`Stay`, `RescheduleLog`, `KennelType`, `StayStatus`)
  - `repository/` — Spring Data JPA repositories
  - `dto/` — Request/Response DTOs (never expose JPA entities directly from controllers because `spring.jpa.open-in-view=false`)
  - `service/` — Transactional business services (`StayService`, `ReportService`, `SystemDateProvider`)
  - `controller/` — REST controllers (`HealthController`, `StayController`, `ReportController`)
  - `exception/` — `ApiException` and `GlobalExceptionHandler`
  - `util/` — `StrictDateParser`
- Keep `backend/build.gradle` and `frontend/package.json` free of unnecessary third-party dependencies.

## 4. Validation, Error Contract & Transactions
- Every date string (`checkInDate`, `newDate`, `date`) MUST be parsed with `DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT)` so invalid calendar dates like `2026-02-31` or `2026-02-29` return `400`.
- Integer fields (`nights`) MUST reject decimal/non-integer values (`ACCEPT_FLOAT_AS_INT = false`) and enforce `1 <= nights <= 30`.
- Every error response MUST return JSON `{ "error": "<clear message>" }` with exact HTTP status codes:
  - `400 Bad Request`: invalid format, blank required field, invalid enum/status, invalid/past date, duplicate reschedule date, invalid `loyaltyCode`, or `PAW10` used on `< 2` nights.
  - `404 Not Found`: stay ID does not exist.
  - `409 Conflict`: invalid state transition (`CANCELLED`/`COMPLETED`), capacity full (`>= 4` `BOOKED` stays of the same `kennelType` on target `checkInDate`), reschedule limit (`>= 2`), or overdue check-in (`daysBefore < 0`).
- All state-changing service methods MUST run inside `@Transactional` and acquire row locks (`PESSIMISTIC_WRITE`) where appropriate.

## 5. Verification & Git Discipline
- Never claim a feature works without executing real commands (Gradle tests, live API requests against MySQL 8, `npm run build` in `frontend/`, and UI verification).
- Every recorded evidence block in `submission.md` MUST match real runtime output on the submitted code.
- Maintain clean Git history: 1 unmodified baseline commit followed by >= 3 focused milestone commits. Verify `git diff --stat` and `git status` before finishing.
