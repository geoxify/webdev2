# Combined Week 18 Final Examination Walkthrough & Recording Script

**Applies To:**
- **WEBDEV2:** [`https://github.com/geoxify/webdev2/tree/finals`](https://github.com/geoxify/webdev2/tree/finals)
- **INFOMAN1:** [`https://github.com/geoxify/infoman1/tree/main/week18`](https://github.com/geoxify/infoman1/tree/main/week18)
- **Target Duration:** ~11–13 minutes (clear pace, readable zoom, zero rushed jumps)
- **Upload Setting:** YouTube **Unlisted** (verify in an Incognito/signed-out window before submitting)

---

## Pre-Recording Safety & Setup Checklist

1. **Zero Secrets on Screen:** Never open `application-local.properties`, `.env`, or type raw passwords in terminal arguments (`mysql -p` prompts securely; store demo test passwords in PowerShell variables *before* starting recording, e.g., `$mgrPass`, `$rdrPass`, `$ownPass`, `$appPass`, `$repPass`).
2. **Services Running:**
   - MySQL `26.7.0` running on `localhost:3306` with `vetclinic_db`, `vetclinic_test`, `vetclinic_priv_test`, and `vetclinic_restore_check` ready.
   - Packaged JAR running on port `8080` (`java -jar target\webdev2-0.0.1-SNAPSHOT.jar --spring.profiles.active=release`) pointing to `vetclinic_db` as `'vetclinic_app'@'localhost'`.
3. **Windows Ready:**
   - **Window 1:** VS Code / IDE open to `webdev2` (`finals`) & `infoman1/week18/`.
   - **Window 2:** Browser open to `http://localhost:8080/` (signed out, zoomed to 110%).
   - **Window 3:** PowerShell terminal (large font 16pt+) for MySQL & API `Invoke-WebRequest` / `curl` checks.

---

## Chapter 1 `[00:00 – 01:30]` — Identity, Release Topology & Clean Setup
**Covers:** *INFOMAN1 Step 1 · WEBDEV2 Step 1*

- **On Screen:** Show `git branch` (`finals` in `webdev2`), `infoman1/week18/release/` file list, `application-release.properties`, and hit `http://localhost:8080/api/health` in browser/terminal.
- **Narration Points:**
  - "Hi, I'm Geoff Benedict Cariño (`2511028`), presenting my combined **WEBDEV2** (`finals` branch) and **INFOMAN1** (`week18/`) Final Examination for the **Paws & Care Veterinary Clinic Management System**."
  - "This is an individual submission. Our system solves veterinary patient, owner, appointment, vaccination, and workload tracking across a 3-tier topology: Vanilla HTML/CSS/JS served same-origin by Spring Boot `4.1.2`, connecting via JPA (`ddl-auto=none`) as `'vetclinic_app'@'localhost'` to MySQL `26.7.0`."
  - "In `infoman1/week18/release/`, DDL and seed order are deterministic: `schema.sql` → `auth_schema.sql` → `seed.sql` → `views.sql` → sanitized `access_control.sql`. `GET /api/health` returns `200 OK {"status":"UP","database":"UP"}` without leaking URLs or passwords."

---

## Chapter 2 `[01:30 – 03:00]` — Relational Design, ERD & Normalization (INFOMAN1)
**Covers:** *INFOMAN1 Step 2*

- **On Screen:** Open `infoman1/week18/lecture.md` (Mermaid ERD) and `infoman1/week18/release/schema.sql`.
- **Narration Points:**
  - "We have 5 core domain tables (`owner`, `veterinarian`, `pet`, `appointment`, `vaccination_record`) plus `clinic_user` (`auth_schema.sql`): `owner` 1:N `pet` (nullable `owner_id`), `pet` 1:N `vaccination_record`, and `appointment` resolving the M:N relationship between `pet` and `veterinarian`."
  - "Functional dependencies & 3NF: `owner.id -> first_name, last_name, phone_number`; `pet.id -> microchip_number, name, species, breed, age, owner_id` (plus candidate key `microchip_number`); `appointment` has composite candidate key `(pet_id, veterinarian_id, appointment_date)` (`uk_pet_vet_datetime`)."
  - "This prevents update anomalies (updating Carlos Mendoza's phone updates 1 row, not every pet/appointment), insert anomalies (adding a vet before booking), and delete anomalies."
  - "Delete policies in `schema.sql`: `fk_pet_owner` and `fk_appointment_pet` use `ON DELETE RESTRICT` so owners with pets and pets with medical appointments cannot be deleted accidentally, while `fk_vaccination_pet` uses `ON DELETE CASCADE` for unbooked pets."

---

## Chapter 3 `[03:00 – 04:30]` — Full-Stack Architecture & Code Trace (WEBDEV2)
**Covers:** *WEBDEV2 Step 2*

- **On Screen:** Briefly trace `config.js` → `app.js` (`apiPost`/`loadPets`) → `PetController.java` → `CreatePetRequest.java` → `PetService.java` → `PetRepository.java` → `GlobalExceptionHandler.java`.
- **Narration Points:**
  - "Every browser call resolves via `config.js` (`API_BASE = ""` same-origin) with `credentials: "same-origin"` and `X-CSRF-TOKEN`."
  - "`PetController` accepts/returns strict DTO records (`CreatePetRequest`, `PutPetRequest`, `PetDTO`), never raw `@Entity` classes, and uses semantic HTTP codes (`201`, `200`, `204`, `400`, `404`, `409`)."
  - "`PetService` holds `@Transactional` boundaries, validates sort fields/page caps (`MAX_PAGE_SIZE=100`), normalizes inputs, and maps to DTOs before leaving the persistence context. `GlobalExceptionHandler` converts validation and integrity failures into structured `ErrorResponse` JSON."

---

## Chapter 4 `[04:30 – 06:30]` — Authenticated Browser CRUD, Persistence & Delete Policy
**Covers:** *INFOMAN1 Step 3 · WEBDEV2 Step 3*

- **On Screen:** Browser at `http://localhost:8080/`, then MySQL terminal.
- **Demo Actions:**
  1. **Sign In:** Log in as `clinic_manager`. Show header badge (`ROLE_MANAGER`) and loaded Pets table (`Bantay`, `Luna`, etc.).
  2. **Filter, Sort, Paginate & Empty State:** Filter by `Dog`, then custom query `Dragon` (show empty-state message), then Reset.
  3. **Create Pet (`POST 201`):** Create `MochiDemo`, microchip `MC-W18-DEMO-01`, species `Cat`, breed `Calico`, age `2`, owner `Carlos Mendoza`.
  4. **Update Pet (`PUT 200` + `PATCH 200`):** Click `Edit` on `MochiDemo`, change name to `MochiDemo Updated` & age `3` (`Save Changes (PUT)`). Click `View`, use Quick `Patch Age` → `4`.
  5. **Owners CRUD (`POST` + `PUT` + `DELETE`):** Switch to `Owners Directory`, create temporary owner `Demo TempOwner` (`09170001818`), edit phone, then delete cleanly (`204`).
  6. **Reload & MySQL Persistence Proof:** Reload page (`F5`), confirm `MochiDemo Updated` (`age=4`) persists; run in MySQL:
     ```sql
     SELECT id, microchip_number, name, age, owner_id FROM vetclinic_db.pet WHERE microchip_number = 'MC-W18-DEMO-01';
     ```
  7. **Negative Validation & Delete Policy:**
     - Try creating a duplicate microchip `MC-W18-DEMO-01` → show `409` error banner; try whitespace-short `"  A  "` → show `400` field error.
     - Try deleting `Carlos Mendoza` (owns pets) → blocked `409` (`ON DELETE RESTRICT`).
     - Create `TempDemo` (`MC-W18-TEMP-01`, no appointments), delete it → `204 No Content` succeeds cleanly!

---

## Chapter 5 `[06:30 – 08:30]` — Security, Roles, CSRF & MySQL Least Privilege
**Covers:** *WEBDEV2 Step 4 · INFOMAN1 Step 6*

- **On Screen:** PowerShell terminal (API checks) + Browser + MySQL terminal.
- **Demo Actions — Application Security (WEBDEV2):**
  1. **Anonymous `401`:**
     ```powershell
     curl.exe -i http://localhost:8080/api/pets
     ```
     Show `HTTP/1.1 401` JSON `ErrorResponse`.
  2. **Sign In as `clinic_reader` (`ROLE_READER`) in Browser:** Show mutation forms/buttons hidden, `Clinic Reports` visible. Also prove backend enforcement via PowerShell/curl session with valid CSRF token (`POST /api/pets` → `403 Forbidden`).
  3. **Sign In as `owner_carlos` (`ROLE_OWNER`) in Browser:** Show scoped pets (only Carlos's pets), `Clinic Reports` tab hidden, and direct `GET /api/reports/workload` → `403 Forbidden`.
  4. **Missing CSRF Test (`403`):** Send `POST /api/pets` with authenticated manager session cookie **without** `X-CSRF-TOKEN` → `403` (`"Invalid or missing CSRF token"`), then include `X-CSRF-TOKEN` to prove valid token succeeds.
  5. **Logout & Post-Logout Denial:** Click `Sign Out` in browser and verify `GET /api/auth/me` with old cookie returns `401`.
- **Demo Actions — MySQL Least Privilege (INFOMAN1):**
  1. Show `SHOW GRANTS FOR 'vetclinic_app'@'localhost';` and `SHOW GRANTS FOR 'vetclinic_report'@'localhost';`.
  2. Connect as `vetclinic_app` to disposable `vetclinic_priv_test` and run:
     ```sql
     CREATE TABLE vetclinic_priv_test.demo_ddl_probe (id INT PRIMARY KEY);
     -- Observe: ERROR 1142 (42000): CREATE command denied to user 'vetclinic_app'@'localhost'
     ```
  3. Connect as `vetclinic_report`:
     - `SELECT * FROM vetclinic_db.v_veterinarian_workload;` → **succeeds**.
     - `SELECT * FROM vetclinic_db.owner;` and `UPDATE vetclinic_db.v_appointment_schedule SET status='CANCELLED' WHERE appointment_id=1;` → **denied `ERROR 1142`**.
     - Show `REVOKE` & restore behavior (`infoman1/week15/evidence/report_revoke_restore.txt` or live admin toggle).

---

## Chapter 6 `[08:30 – 10:45]` — Joined SQL View, Atomic Workflow & Savepoints
**Covers:** *INFOMAN1 Steps 4–5 · WEBDEV2 Step 5*

- **On Screen:** `infoman1/week18/release/views.sql`, Browser (`Appointments & Workflows` + `Clinic Reports`), `AppointmentService.java`, and MySQL (`transactions_and_savepoint.sql`).
- **Demo Actions:**
  1. **Joined View (`v_veterinarian_workload`):** Show `views.sql` (`LEFT JOIN appointment`, `COUNT(a.id)` vs `COUNT(*)`, `SUM(CASE WHEN a.status <> 'CANCELLED' ...)`). Query in MySQL and compare with `Clinic Reports` tab (`Dr. Roberto Cruz` = `₱950.00`).
  2. **Atomic Success & Post-Write Rollback (Browser + MySQL):**
     - Log in as `clinic_manager`. Book urgent appointment for `MochiDemo Updated` with `Dr. Roberto Cruz` (`+₱250.00` surcharge → `₱750.00`, `SCHEDULED`).
     - Complete visit with `FVRCP Demo` (`2026-12-30`) → `200 OK`, `COMPLETED`, `₱1100.00` (`750 + 350`), and vaccination appears on Pet Detail. Also show `Clinic Reports` updated live!
     - Book a second appointment for `MochiDemo Updated` (`₱750.00`) and attempt to complete it with the **exact same** `FVRCP Demo` + `2026-12-30` → `409 Conflict` (`uk_pet_vaccine_date`).
     - Prove rollback: appointment stays `SCHEDULED` at `₱750.00` in both UI and MySQL (`SELECT id, status, consultation_fee FROM vetclinic_db.appointment ...`).
     - Show `AppointmentService.completeVisitWithVaccination` (`@Transactional`, `findByIdForUpdate` `SELECT ... FOR UPDATE`, conditional `markCompletedWithSurcharge`, `saveAndFlush`).
  3. **SQL Savepoint Proof (`infoman1/week18/release/transactions_and_savepoint.sql`):**
     - Run against `vetclinic_test` (`mysql --force -u vetclinic_app -p < infoman1/week18/release/transactions_and_savepoint.sql`) and walk through Scenario 2 (`ERROR 1062` full `ROLLBACK`) vs Scenario 3 (`SAVEPOINT after_appointment_update` → `ROLLBACK TO SAVEPOINT` keeps Mutation 1 open in tx → final `ROLLBACK` undoes everything).

---

## Chapter 7 `[10:45 – 12:30]` — Verification, Defect Diagnosis, Backup/Restore & Defense
**Covers:** *INFOMAN1 Steps 7–8 · WEBDEV2 Steps 6–7*

- **On Screen:** Test output (`docs/week18/evidence/maven_verify_output.txt` or live `.\mvnw.cmd test`), `infoman1/week16/defects.md`, `vetclinic_restore_check` MySQL verification, and `docs/week18/lecture.md`.
- **Narration Points:**
  - **Tests:** Summarize `68/68` passing tests (`Week16ServiceUnitTest`, `Week16ApiSecurityTest`, `Week16MysqlTransactionBoundaryTest` without `@Transactional` using `PROPAGATION_REQUIRES_NEW`, `Week17ReleaseVerificationTest`) + SQL verification matrix.
  - **Defect Diagnoses:** Explain `DEF-1` (whitespace `"  A  "` bypassing `@Size(min=3)` and hitting `chk_pet_microchip` `409` → fixed with `PutPetRequest` and trimmed `@Pattern`), `DEF-3` (stale `"Save Changes (PUT)"` label in `app.js`), and Week 17 JAR bundling `application-local.properties` + `DEFINER='root'@'localhost'` dump restore fix.
  - **Backup & Restore Verification:** Show `vetclinic_restore_check` row counts (`owner`, `veterinarian`, `pet`, `appointment`, `vaccination_record`, `clinic_user`), `v_veterinarian_workload` results, `vetclinic_app` `ERROR 1142` DDL denial on restored DB, and packaged JAR startup on `vetclinic_restore_check` (`SERVER_PORT=8081`).
  - **Technical Defense & Limitations:** State individual ownership, tradeoffs (same-origin static serving vs separate SPA, real MySQL vs H2-only), and honest limitations (local packaged rehearsal vs cloud HTTPS proxy, simulated clinic billing, admin-only user provisioning).
