# WEBDEV2 Week 14 — F2: Full Browser CRUD and Business Workflow (Checkpoint)

**Course:** Web Development 2 (`WEBDEV2`)  
**Milestone:** F2 — Full Browser CRUD and Business Workflow (Week 14)  
**Student:** Geoff Benedict P. Cariño (`2511028`)  
**Repository & Branch:** [`https://github.com/geoxify/webdev2/tree/week14`](https://github.com/geoxify/webdev2/tree/week14)  
**Shared INFOMAN1 Folder:** [`https://github.com/geoxify/infoman1/tree/main/week14`](https://github.com/geoxify/infoman1/tree/main/week14)

---

## 1. Setup & Run Commands

1. **Ensure MySQL `vetclinic_db` is initialized** from [`infoman1/week13`](https://github.com/geoxify/infoman1/tree/main/week13) (`schema.sql`, `seed.sql`, `views.sql`).
2. **Run the automated Maven test suite** (executes against `vetclinic_test` via `src/test/resources/application.properties`):
   ```powershell
   ./mvnw.cmd test
   ```
   **Observed result:** `Tests run: 51, Failures: 0, Errors: 0, Skipped: 0`.
3. **Start the Spring Boot + Vanilla JS application:**
   ```powershell
   ./mvnw.cmd spring-boot:run
   ```
   Open `http://localhost:8080/` in a browser.

---

## 2. Executed Test Cases (10+ End-to-End CRUD, Error & Atomic Workflow Cases)

| Case | Resource / Workflow | Operation & Input | Expected Result | Actual HTTP / UI / MySQL Outcome | Evidence |
|---|---|---|---|---|---|
| **CASE-1** | **Owner** (Invalid Input) | `POST /api/owners` with `firstName=""`, `phoneNumber="123"` | `400 Bad Request` with field errors; inputs stay editable | **HTTP `400`** (`errors[]` for `firstName` & `phoneNumber`); UI rendered field errors and preserved inputs | [`api_and_mysql_verification.txt`](./evidence/api_and_mysql_verification.txt) |
| **CASE-2** | **Owner** (Create + Reload) | `POST /api/owners` (`Lucia Reyes`, `09175550199`) | `201 Created` + `Location`; persisted in MySQL `owner` | **HTTP `201`** (`Location: /api/owners/6`); MySQL `SELECT` confirmed row; appeared in Pet form's Owner `<select>` | [`api_and_mysql_verification.txt`](./evidence/api_and_mysql_verification.txt) |
| **CASE-3** | **Owner** (`PUT` & `PATCH`) | `PUT` full replace + `PATCH` phone only (`09175550333`) | `200 OK`; partial patch leaves names intact | **HTTP `200`** on both; verified in Owners table, Owner Detail, and browser reload | [`api_and_mysql_verification.txt`](./evidence/api_and_mysql_verification.txt) |
| **CASE-4** | **Pet** (Create + Duplicate `409`) | `POST /api/pets` (`MC-W14-LIVE-01`, `Chibi`, `ownerId`) then duplicate microchip | `201 Created` then `409 Conflict`; persists on reload | **HTTP `201`** (`Pet #8`) then **HTTP `409`** (`already exists`); browser confirmed reload persistence | [`api_and_mysql_verification.txt`](./evidence/api_and_mysql_verification.txt) |
| **CASE-5** | **Pet** (`PUT` & `PATCH`) | `PUT /api/pets/{id}` full replace + `PATCH` `{ age: 3 }` | `200 OK`; `PATCH` modifies only `age` | **HTTP `200`** on both; verified via UI Edit form (`PUT`) and Quick Update Age (`PATCH`) | [`api_and_mysql_verification.txt`](./evidence/api_and_mysql_verification.txt) |
| **CASE-6** | **Owner Delete Conflict** | `DELETE /api/owners/{id}` while owner has pet (`Carlos Mendoza` / `Lucia`) | `409 Conflict` (`ON DELETE RESTRICT` policy); owner stays | **HTTP `409`** (`still have registered pets`); UI modal + banner blocked delete safely | [`api_and_mysql_verification.txt`](./evidence/api_and_mysql_verification.txt) |
| **CASE-7** | **Book Appointment & Pet Delete Conflict** | `POST /api/appointments/book` (`urgent=true`) then `DELETE /api/pets/{id}` | `201 Created` (server fee `750.00`), then `409 Conflict` on pet delete | **HTTP `201`** (`status=SCHEDULED`, `consultationFee=750.00`), then **HTTP `409`** (`appointment history`) | [`api_and_mysql_verification.txt`](./evidence/api_and_mysql_verification.txt) |
| **CASE-8A** | **Atomic Workflow (Success)** | `POST /api/appointments/{id}/complete-visit` (`FVRCP Live`, `2026-12-23`) | `200 OK`; `appointment` `COMPLETED` (+350.00) & `vaccination_record` inserted | **HTTP `200`** (`1100.00`); MySQL confirmed both `appointment` (`COMPLETED`) and `vaccination_record` row committed | [`browser_f2_verified.png`](./evidence/browser_f2_verified.png) |
| **CASE-8B** | **Atomic Workflow (Post-Write Rollback)** | `POST /api/appointments/{id}/complete-visit` with duplicate `(pet_id, vaccine_name, date)` | `409 Conflict`; Write 1 (`UPDATE appointment`) rolled back | **HTTP `409`** (`Transaction rolled back`); MySQL confirmed `appointment` stayed `SCHEDULED` at `650.00` & `vax_count` stayed `1` | [`api_and_mysql_verification.txt`](./evidence/api_and_mysql_verification.txt) |
| **CASE-9** | **Cancel (`PATCH`), Delete (`204`), Missing (`404`)** | `PATCH /api/appointments/{id}/cancel`, `GET /api/owners/999999`, `DELETE` unreferenced pet/owner | `200` cancel, `404` missing, `204` delete (no JSON parse error) | **HTTP `200`**, **HTTP `404`**, **HTTP `204`**; subsequent `GET` returned `404` | [`api_and_mysql_verification.txt`](./evidence/api_and_mysql_verification.txt) |
| **CASE-10** | **Network Failure & Recovery** | Stop backend on `:8080`, click **Refresh** & submit Pet form (`MC-NET-TEST`, `Bolt`, `Dog`) | Recoverable error banner; button re-enabled; typed inputs preserved | UI showed `Unable to reach API at http://localhost:8080...`; button re-enabled; all 3 inputs remained intact | [`network_failure_recovery.png`](./evidence/network_failure_recovery.png) |

---

## 3. Requirement → Feature/File → Test/Evidence Matrix

| Requirement | Implementation Files | Automated & Live Evidence |
|---|---|---|
| Two-resource full CRUD (`Pet` & `Owner`) | `PetController.java`, `PetService.java`, `OwnerController.java`, `OwnerService.java`, `index.html`, `app.js` | `PetRestApiMilestone3Test`, `Week14CrudAndTransactionTest#testOwnerCrudAndConflictPolicy`, `api_and_mysql_verification.txt` |
| Relationship selection & form state | `index.html` (`#pet-owner-input`, `#appt-pet-input`, `#appt-vet-input`, `#visit-appt-input`), `app.js` | Verified in browser (`browser_f2_verified.png`): dynamic owner refresh after Owner create/delete |
| Request helper (`204`, errors, pagination, network recovery) | `app.js` (`request()`, `loadPets()`, `showConfirmDialog()`), `GlobalExceptionHandler.java` | `network_failure_recovery.png`, browser verification across `400`/`404`/`409`/`204` |
| Atomic multi-record workflow & post-write rollback | `AppointmentController.java`, `AppointmentService.java`, `AppointmentRepository.java` | `Week14CrudAndTransactionTest#testAtomicCompleteVisitSuccessAndPostWriteRollback`, `api_and_mysql_verification.txt`, `infoman1/week14/transactions.sql` |
| Updated API contract & collection | `API.md`, `api_tests.json` | Endpoints #1–#19 documented and Postman collection expanded to 22 requests |

---

## 4. Known Defects & Scope Notes

- **Authentication & role authorization deferred to Week 15 (F3):** All CRUD and workflow endpoints remain open for local F2 development; login, password hashing, CSRF/session handling, and role checks will be added in Week 15.
- **No `DELETE` endpoint for historical appointments:** Appointments transition through `SCHEDULED → COMPLETED` or `SCHEDULED → CANCELLED` (`PATCH /api/appointments/{id}/cancel`) to preserve clinic billing and medical audit trails rather than hard-deleting visit records.

---

## 5. Change Log

- **Branched `week14` from `week13`.**
- Added `ResourceConflictException` and updated `GlobalExceptionHandler` with `409 Conflict` mappings for `ResourceConflictException` and `DataIntegrityViolationException`.
- Added full `POST`/`PUT`/`PATCH`/`DELETE` CRUD to `OwnerController` and `OwnerService` (`OwnerUpsertRequest`, `PatchOwnerRequest`) with `409` delete protection when pets exist.
- Added `409` appointment-history delete protection in `PetService.deleteById()`.
- Added `BookAppointmentRequest`, `CompleteVisitRequest`, and transactional workflows (`bookAppointment`, `completeVisitWithVaccination`, `cancelAppointment`) in `AppointmentService` and `AppointmentController` using pessimistic locking (`SELECT ... FOR UPDATE`) and conditional updates.
- Upgraded vanilla JS frontend (`index.html`, `styles.css`, `app.js`) with stateful Create/Edit forms, dynamic relationship selectors, field-level validation feedback, accessible `<dialog>` confirmations, quick `PATCH` age action, unified `request()` helper (`204` & error handling), and atomic appointment workflows.
- Added `Week14CrudAndTransactionTest` (**51/51** tests passing), updated `API.md`/`api_tests.json`/`answers.md`, and captured MySQL + browser evidence.
