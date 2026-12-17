# PawCare Clinic — Functional Specification, API Contract & Edge Cases

## 1. System Overview
- **Domain:** Internal pet boarding management (`pawcare-clinic`) for PawCare Veterinary & Boarding Center.
- **Stack:** Java 17, Spring Boot 3.3.5 (Gradle 8.x), MySQL 8 (`pawcare_db`, port `8080`), React 18 + Vite 5 (port `5173`).
- **System Date:** `TODAY = 2026-12-20` (via `PAWCARE_TODAY`).
- **Seed Data (`database/init.sql` — 9 stays preserved):**
  - `#1` Milo (`SMALL`, `2026-12-25`, 2 nights, `400000`, `BOOKED`)
  - `#2` Bong (`SMALL`, `2026-12-22`, 3 nights, `600000`, `BOOKED`)
  - `#3` Lucky (`LARGE`, `2026-12-20`, 2 nights, `500000`, `BOOKED`)
  - `#4` Kiki (`SMALL`, `2026-12-28`, 1 night, `200000`, `CANCELLED`)
  - `#5` Max (`LARGE`, `2026-12-15`, 2 nights, `500000`, `COMPLETED`)
  - `#6–#9` Su, Bi, Na, Xoai (`SMALL`, `2026-12-26`, 1 night, `200000`, `BOOKED` — 4/4 SMALL capacity)

---

## 2. Database Schema Extension (`pawcare_db`)
### Table `stays`
Preserves all 8 original columns and 9 seed rows; extends with defaults compatible with both updated `init.sql` and original `init.sql` + Hibernate `ddl-auto=update`:
- `reschedule_count INT NOT NULL DEFAULT 0`
- `total_fee INT NOT NULL DEFAULT 0`
- `loyalty_code VARCHAR(32) NULL`
- `discount INT NOT NULL DEFAULT 0`
- `final_amount INT NULL` (backfilled to `total_price + total_fee - discount` for `COMPLETED` rows; defensive `COALESCE` applied in Backend queries and DTO mapping)

### Table `reschedule_logs`
- `id BIGINT AUTO_INCREMENT PRIMARY KEY`
- `stay_id BIGINT NOT NULL` (`FOREIGN KEY (stay_id) REFERENCES stays(id) ON DELETE CASCADE`)
- `old_date DATE NOT NULL`
- `new_date DATE NOT NULL`
- `days_before INT NOT NULL`
- `fee INT NOT NULL`
- `rescheduled_at DATE NOT NULL` (stores system `TODAY`)

---

## 3. Business Rules & API Contract
All error responses return `{ "error": "..." }`.

### Problem 1 — Core Stay Management
1. **`GET /api/stays?petName=&status=`** (`200` / `400`)
   - Sorted by `id ASC`.
   - `petName`: trimmed, case-insensitive substring match (`" milo "` matches `"Milo"`); blank ignored.
   - `status`: optional; blank ignored; must be `BOOKED`, `CANCELLED`, or `COMPLETED`, else `400`.
2. **`POST /api/stays`** (`201` / `400` / `409`)
   - Request: `{ petName, ownerName, kennelType, checkInDate, nights }`.
   - Validation (`400`): `petName`/`ownerName` non-blank (<= 100 chars), `kennelType` in `{SMALL, LARGE}`, `checkInDate` strict `YYYY-MM-DD` and `>= TODAY`, `nights` integer in `[1, 30]`.
   - Capacity (`409`): max **4** `BOOKED` stays per `(checkInDate, kennelType)` (`SMALL` and `LARGE` counted independently).
   - Pricing: `SMALL = 200,000 VND/night`, `LARGE = 250,000 VND/night`; `totalPrice = pricePerNight * nights`; initial `status = BOOKED`.
3. **`POST /api/stays/{id}/cancel`** (`200` / `404` / `409`)
   - `404` if ID not found; `409` if `status != BOOKED`.
   - Soft-cancel: keep row in MySQL, set `status = CANCELLED`.

### Problem 2 — Reschedule with Tiered Fee & Persistent History
4. **`POST /api/stays/{id}/reschedule`** (`200` / `400` / `404` / `409`)
   - Request: `{ "newDate": "YYYY-MM-DD" }`.
   - Validation order:
     1. `newDate` strict `YYYY-MM-DD` and `>= TODAY` → else `400`.
     2. Stay exists → else `404`.
     3. `status == BOOKED` → else `409`.
     4. `daysBefore = ChronoUnit.DAYS.between(TODAY, stay.checkInDate)`: if `< 0` → `409`.
     5. `rescheduleCount < 2` → else `409` (3rd reschedule rejected).
     6. `!newDate.equals(stay.checkInDate)` → else `400`.
     7. Capacity on `(newDate, stay.kennelType, BOOKED) < 4` → else `409`.
   - Fee calculation (on `totalPrice`, rounded integer):
     - `daysBefore >= 3`: `0` (0%)
     - `daysBefore` in `{1, 2}`: `Math.round(totalPrice * 0.15)` (15%)
     - `daysBefore == 0`: `Math.round(totalPrice * 0.30)` (30%)
   - Persists updated `checkInDate`, `rescheduleCount + 1`, `totalFee + fee`, inserts row in `reschedule_logs`, returns `{ stay, fee, history }`.
5. **`GET /api/stays/{id}/reschedule-logs`** (`200` / `404`)
   - Returns persistent reschedule history for the stay (`id ASC`).

### Problem 3 — Complete Stay (`PAW10`) & Daily Capacity/Revenue Report
6. **`POST /api/stays/{id}/complete`** (`200` / `400` / `404` / `409`)
   - Request (optional): `{ "loyaltyCode": "PAW10" }`.
   - `404` if not found; `409` if `status != BOOKED`.
   - Loyalty logic:
     - Null/blank → `discount = 0`, `loyaltyCode = null`.
     - Trimmed value `"PAW10"` and `nights >= 2` → `discount = Math.min(100_000, (int) Math.round(totalPrice * 0.10))`.
     - Any other non-blank code OR `"PAW10"` on `nights < 2` → `400`.
   - `finalAmount = totalPrice + totalFee - discount`; sets `status = COMPLETED`, persists `loyaltyCode`, `discount`, `finalAmount`.
   - Once `COMPLETED`, subsequent cancel/reschedule/complete calls return `409`.
7. **`GET /api/reports/daily?date=YYYY-MM-DD`** (`200` / `400`)
   - Missing or invalid strict `date` → `400`.
   - Returns:
     - `capacity.small`: `{ used, available, total: 4 }` (count of `BOOKED` stays with `checkInDate == date` and `kennelType == SMALL`).
     - `capacity.large`: `{ used, available, total: 4 }` (count of `BOOKED` stays with `checkInDate == date` and `kennelType == LARGE`).
     - Top-level completed stay stats (for `COMPLETED` stays with `checkInDate == date`): `completedCount`, `totalBasePrice`, `totalRescheduleFee`, `totalDiscount`, `totalFinalAmount`.

---

## 4. Edge Case Matrix
| Scenario | Expected Result |
|---|---|
| `GET /api/stays?petName=%20milo%20` | `200`, returns stay #1 (`Milo`) |
| `GET /api/stays?status=INVALID` | `400`, `{ "error": "..." }` |
| `POST /api/stays` with `checkInDate="2026-02-31"` or `"2026-12-19"` | `400` |
| `POST /api/stays` with `nights=0`, `31`, or `2.5` | `400` |
| `POST /api/stays` SMALL on `2026-12-26` (4/4 full) | `409` |
| `POST /api/stays` LARGE on `2026-12-26` (0/4) | `201` |
| `POST /api/stays/4/cancel` (`CANCELLED`) or `/5/cancel` (`COMPLETED`) | `409` |
| Reschedule #1 (`2026-12-25`, 5 days) / #2 (`2026-12-22`, 2 days) / #3 (`2026-12-20`, 0 days) | Fees: `0` (0%) / `90000` (15%) / `150000` (30%) |
| Reschedule 3rd time on same stay | `409` |
| Reschedule SMALL to `2026-12-26` (full) vs LARGE to `2026-12-26` (open) | SMALL → `409`; LARGE → `200` |
| Reschedule to same date, past date, or invalid calendar date | `400` |
| Reschedule stay whose `checkInDate < TODAY` | `409` |
| Complete #2 (`Bong`, 3 nights) with `PAW10` | `discount = 60000`, `finalAmount = totalPrice + totalFee - 60000` |
| Complete high-value stay (`totalPrice >= 1,200,000`) with `PAW10` | `discount` capped at `100000` |
| Complete 1-night stay with `PAW10` or unknown code `"VIP99"` | `400` |
| Reschedule or cancel after `COMPLETED` | `409` |
| `GET /api/reports/daily` missing/invalid `date` | `400` |
| `GET /api/reports/daily?date=2026-12-26` (no completed) | `small.used=4, available=0`, `large.used=0, available=4`, all revenue metrics `0` |
| `GET /api/reports/daily?date=2026-12-15` (seed #5 `Max`) | `completedCount=1`, `totalBasePrice=500000`, `totalFinalAmount=500000` |

---

## 5. Out of Scope (Explicit Non-Goals)
- User authentication/authorization (JWT, OAuth, RBAC).
- Online payment gateways, invoice PDF/Excel export, email/SMS notifications.
- Multi-night overlapping kennel occupancy (capacity is strictly per `check_in_date` as defined by the specification and seed data).
- Adding external CSS/state/migration frameworks (`Tailwind`, `MUI`, `Redux`, `Flyway`).
- Modifying `sample-agent.diff` or reading/committing `.env`.
