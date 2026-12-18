# Project Conventions — HomeNest Booking (`homenest-booking`)

This file defines mandatory, verifiable engineering rules for AI coding agents working on this repository.

## 1. Architecture & Runtime
- **Backend**: Java 17 (Gradle toolchain), Spring Boot 3.3.5, Spring Data JPA, MySQL 8, port `8080`.
  - Run command (inside `homenest-booking/backend/`): `.\gradlew.bat bootRun` (Windows) or `./gradlew bootRun` (macOS/Linux).
  - Build/test command: `.\gradlew.bat test` and `.\gradlew.bat compileJava`.
- **Frontend**: React 18 + Vite 5, port `5173` (proxies `/api` to `http://localhost:8080`).
  - Dev command (inside `homenest-booking/frontend/`): `npm run dev`.
  - Production build verification: `npm run build` (must succeed with zero errors).
- **Database**: MySQL 8 database `homenest_db`, credentials loaded from `homenest-booking/.env` (never hardcode credentials or commit `.env`).

## 2. Strict Scope & Protected Files
- **NEVER edit** `sample-agent.diff`.
- **NEVER edit** `homenest-booking/database/init.sql` (grading runs a separate `init.sql` with different rooms, guests, dates, and prices).
- **NEVER edit** `HOMENEST_TODAY=2026-12-18` in `.env` or `.env.example`.
- **NEVER hardcode** room IDs, booking IDs, dates, room counts, or monetary amounts in application code; always compute dynamically from database state and `getToday()`.
- **NEVER commit** `.env`, `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, or `frontend/dist/`.

## 3. Naming & Code Structure
- Use meaningful **English** names for all new files, Java classes, methods, variables, API endpoints, JSON keys, SQL tables, and SQL columns.
- Follow existing Spring Boot layering under `com.homenest`:
  - `controller/`: HTTP routing, request/response mapping only (no business logic).
  - `service/`: Business rules, validation, calculations, and `@Transactional` boundaries.
  - `repository/`: Spring Data JPA interfaces.
  - `model/`: JPA entities and enums.
  - `dto/`: Request and response DTOs.
  - `exception/`: `ApiException` + `GlobalExceptionHandler`.
- Keep all Frontend API calls centralized in `homenest-booking/frontend/src/api/bookingsApi.js`.

## 4. API, Error Handling & Persistence Rules
- Every API error MUST return JSON `{ "error": "<clear message>" }` using `ApiException`:
  - `400 Bad Request`: invalid format, invalid calendar date, invalid numeric parameter, missing required field, or invalid input date (`newCheckInDate < TODAY` or `== current checkInDate`).
  - `404 Not Found`: booking ID or room ID does not exist.
  - `409 Conflict`: invalid booking status transition, expired check-in/check-out window, exceeding max change limit, room overlap conflict, or same-tier room change rule violation.
- **Database schema evolution**: New tables (such as `date_change_histories`) MUST be declared as JPA `@Entity` classes so `spring.jpa.hibernate.ddl-auto=update` creates them automatically after any `init.sql` reset.
- **Transactions**: Any operation that mutates multiple tables (e.g., updating `bookings` and inserting into `date_change_histories`) MUST be annotated with `@Transactional`.
- **Money & Rounding**: All monetary values and percentages are integers (`int` in VND / `%`). Use `BigDecimal` with `RoundingMode.HALF_UP` for percentage calculations so `0.5` rounds up deterministically without floating-point drift.
- **Date Math**:
  - Stay nights = `ChronoUnit.DAYS.between(checkInDate, checkOutDate)` (nights from `checkInDate` inclusive to `checkOutDate` exclusive).
  - Notice days = `ChronoUnit.DAYS.between(today, checkInDate)` (positive when `checkInDate` is in the future; `0` when `checkInDate == today`).
  - Room overlap = `checkInA.isBefore(checkOutB) && checkInB.isBefore(checkOutA)` evaluated ONLY against active bookings (`BOOKED`, `CHECKED_IN`), never `CANCELLED` or `CHECKED_OUT`.

## 5. Verification Checklist Before Every Commit
1. Do not break existing endpoints (`GET /api/rooms`, `GET /api/bookings`, `POST /api/bookings`, `GET /api/health`).
2. Run automated backend tests (`.\gradlew.bat test`) and verify passing.
3. Run live HTTP tests against MySQL (`init.sql` loaded) covering both success and error cases (`400`, `404`, `409`).
4. Run `npm run build` in `homenest-booking/frontend/` and verify zero build errors.
5. Inspect `git status` and `git diff --stat` to confirm clean scope and no secrets/build artifacts staged.
