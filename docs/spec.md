# PawCare Clinic — Functional Specification, API Contract & Edge Cases

## 1. System Context & Seed Data
- **Application:** Internal pet boarding management system (`pawcare-clinic`) for PawCare Veterinary & Boarding Center.
- **Tech Stack:** Java 17, Spring Boot 3.3.5 (Gradle 8.x), MySQL 8 (`pawcare_db`, backend port `8080`), React 18 + Vite 5 (frontend port `5173`).
- **Reference Date:** `TODAY = 2026-12-20` (configured via `PAWCARE_TODAY`).
- **Initial Seed Dataset (`database/init.sql` — 9 stays preserved intact):**
  - `#1` Milo — `SMALL`, `2026-12-25`, 2 nights, `400,000 VND`, `BOOKED`
  - `#2` Bong — `SMALL`, `2026-12-22`, 3 nights, `600,000 VND`, `BOOKED`
  - `#3` Lucky — `LARGE`, `2026-12-20`, 2 nights, `500,000 VND`, `BOOKED`
  - `#4` Kiki — `SMALL`, `2026-12-28`, 1 night, `200,000 VND`, `CANCELLED`
  - `#5` Max — `LARGE`, `2026-12-15`, 2 nights, `500,000 VND`, `COMPLETED`
  - `#6–#9` Su, Bi, Na, Xoai — `SMALL`, `2026-12-26`, 1 night, `200,000 VND`, `BOOKED` (`SMALL` capacity full `4/4`)

---

## 2. Database Schema Extension (`pawcare_db`)

### 2.1. Table `stays`
Retains all 8 baseline columns and 9 seed rows, adding backward-compatible columns (safe with both updated `init.sql` and baseline `init.sql` + Hibernate `ddl-auto=update`):
- `reschedule_count INT NOT NULL DEFAULT 0`
- `total_fee INT NOT NULL DEFAULT 0`
- `loyalty_code VARCHAR(32) NULL`
- `discount INT NOT NULL DEFAULT 0`
- `final_amount INT NULL` — backfilled to `total_price + total_fee - discount` for `COMPLETED` rows (with defensive `COALESCE` handling in queries and DTOs)

### 2.2. Table `reschedule_logs`
Stores persistent audit history for every successful reschedule:
- `id BIGINT AUTO_INCREMENT PRIMARY KEY`
- `stay_id BIGINT NOT NULL` (`FOREIGN KEY (stay_id) REFERENCES stays(id) ON DELETE CASCADE`)
- `old_date DATE NOT NULL`
- `new_date DATE NOT NULL`
- `days_before INT NOT NULL`
- `fee INT NOT NULL`
- `rescheduled_at DATE NOT NULL` (records system `TODAY`)

---

## 3. Business Rules & REST API Contract
All error responses follow `{ "error": "<clear message>" }`.

### Problem 1 — Core Stay Management
1. **`GET /api/stays?petName=&status=`** (`200` / `400`)
   - Always sorted by `id ASC`.
   - `petName`: trimmed, case-insensitive substring match (`" milo "` matches `"Milo"`); blank values are ignored.
   - `status`: optional; blank ignored; must be `BOOKED`, `CANCELLED`, or `COMPLETED`, otherwise `400`.
2. **`POST /api/stays`** (`201` / `400` / `409`)
   - Payload: `{ petName, ownerName, kennelType, checkInDate, nights }`.
   - Validation (`400`): non-blank `petName` and `ownerName` (`<= 100` chars), `kennelType` in `{SMALL, LARGE}`, strict `YYYY-MM-DD` `checkInDate >= TODAY`, integer `nights` in `[1, 30]` (decimals rejected).
   - Capacity check (`409`): at most **4** `BOOKED` stays per `(checkInDate, kennelType)`, tracked independently for `SMALL` and `LARGE`.
   - Pricing: `SMALL = 200,000 VND/night`, `LARGE = 250,000 VND/night`; `totalPrice = rate * nights`; initial status `BOOKED`.
3. **`POST /api/stays/{id}/cancel`** (`200` / `404` / `409`)
   - `404` if stay does not exist; `409` if `status != BOOKED`.
   - Soft-cancel only: preserves the database record and updates `status = CANCELLED`.

### Problem 2 — Tiered Reschedule & Persistent History
4. **`POST /api/stays/{id}/reschedule`** (`200` / `400` / `404` / `409`)
   - Payload: `{ "newDate": "YYYY-MM-DD" }`.
   - Validation pipeline:
     1. Strict `YYYY-MM-DD` `newDate >= TODAY` → else `400`.
     2. Stay exists → else `404`.
     3. `status == BOOKED` → else `409`.
     4. `daysBefore = ChronoUnit.DAYS.between(TODAY, stay.checkInDate)` must be `>= 0` → else `409`.
     5. `rescheduleCount < 2` → else `409` (blocks 3rd reschedule).
     6. `!newDate.equals(stay.checkInDate)` → else `400`.
     7. `BOOKED` count on `(newDate, stay.kennelType) < 4` → else `409`.
   - Fee tiers (applied to `totalPrice`, rounded integer):
     - `daysBefore >= 3`: `0` (0%)
     - `daysBefore` in `{1, 2}`: `Math.round(totalPrice * 0.15)` (15%)
     - `daysBefore == 0`: `Math.round(totalPrice * 0.30)` (30%)
   - Updates `checkInDate`, increments `rescheduleCount`, accumulates `totalFee`, inserts a `reschedule_logs` record, and returns `{ stay, fee, history }`.
5. **`GET /api/stays/{id}/reschedule-logs`** (`200` / `404`)
   - Returns persistent reschedule log entries for the given stay ordered by `id ASC`.

### Problem 3 — Stay Completion (`PAW10`) & Daily Report
6. **`POST /api/stays/{id}/complete`** (`200` / `400` / `404` / `409`)
   - Optional payload: `{ "loyaltyCode": "PAW10" }`.
   - `404` if stay not found; `409` if `status != BOOKED`.
   - Loyalty rules:
     - Null or blank → `loyaltyCode = null`, `discount = 0`.
     - Trimmed `"PAW10"` with `nights >= 2` → `discount = Math.min(100_000, (int) Math.round(totalPrice * 0.10))`.
     - Unknown code or `"PAW10"` on `< 2` nights → `400`.
   - Computes `finalAmount = totalPrice + totalFee - discount`, sets `status = COMPLETED`, persists all settlement fields, and locks the stay from future cancel/reschedule/complete calls (`409`).
7. **`GET /api/reports/daily?date=YYYY-MM-DD`** (`200` / `400`)
   - Missing or invalid strict calendar `date` → `400`.
   - Output structure:
     - `capacity.small` & `capacity.large`: `{ used, available, total: 4 }` calculated from `BOOKED` stays matching `checkInDate == date`.
     - Revenue summary for `COMPLETED` stays matching `checkInDate == date`: `completedCount`, `totalBasePrice`, `totalRescheduleFee`, `totalDiscount`, `totalFinalAmount`.

---

## 4. Edge-Case Verification Matrix

| Case | Expected HTTP & Behavior |
|---|---|
| `GET /api/stays?petName=%20milo%20` | `200`, returns stay `#1` (`Milo`) |
| `GET /api/stays?status=INVALID` | `400`, `{ "error": "..." }` |
| `POST /api/stays` with `checkInDate="2026-02-31"` or `"2026-12-19"` | `400` |
| `POST /api/stays` with `nights=0`, `31`, or `2.5` | `400` |
| `POST /api/stays` `SMALL` on `2026-12-26` (4/4 full) | `409` |
| `POST /api/stays` `LARGE` on `2026-12-26` (0/4 used) | `201` |
| `POST /api/stays/4/cancel` (`CANCELLED`) or `/5/cancel` (`COMPLETED`) | `409` |
| Reschedule `#1` (`5d`), `#2` (`2d`), `#3` (`0d`) | Fees `0` (0%), `90,000` (15%), `150,000` (30%) |
| 3rd reschedule on the same stay | `409` |
| Reschedule `SMALL` vs `LARGE` onto `2026-12-26` | `SMALL` → `409`; `LARGE` → `200` |
| Reschedule to identical date, past date, or invalid calendar date | `400` |
| Reschedule stay with `checkInDate < TODAY` | `409` |
| Complete `#2` (`Bong`, 3 nights) with `PAW10` | `discount = 60,000`, `finalAmount = totalPrice + totalFee - 60,000` |
| Complete high-value stay (`totalPrice >= 1,200,000`) with `PAW10` | `discount` capped at `100,000` |
| Complete 1-night stay with `PAW10` or invalid code `"VIP99"` | `400` |
| Cancel or reschedule after `COMPLETED` | `409` |
| `GET /api/reports/daily` with missing or invalid `date` | `400` |
| `GET /api/reports/daily?date=2026-12-26` (no completed stays) | `small: 4/4`, `large: 0/4`, all revenue fields `0` |
| `GET /api/reports/daily?date=2026-12-15` (seed `#5 Max`) | `completedCount = 1`, `totalBasePrice = 500,000`, `totalFinalAmount = 500,000` |

---

## 5. Out of Scope (Non-Goals)
- Authentication and role-based access control (JWT, OAuth2, RBAC).
- External payment integrations, PDF/Excel invoice generation, or email/SMS alerts.
- Multi-night overlapping occupancy tracking (capacity is strictly evaluated per `check_in_date` per spec).
- Introducing extra UI/state/migration libraries (`Tailwind`, `MUI`, `Redux`, `Flyway`).
- Editing `sample-agent.diff` or reading/committing `.env`.
