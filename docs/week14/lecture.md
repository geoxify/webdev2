# WEBDEV2 Week 14 — F2: Full Browser CRUD and Business Workflow (Lecture)

**Course:** Web Development 2 (`WEBDEV2`)  
**Milestone:** F2 — Complete Data Workflow (Week 14)  
**Student:** Geoff Benedict P. Cariño (`2511028`)  
**Repository & Branch:** [`https://github.com/geoxify/webdev2/tree/week14`](https://github.com/geoxify/webdev2/tree/week14)  
**Shared INFOMAN1 Folder:** [`infoman1/week14/`](https://github.com/geoxify/infoman1/tree/main/week14)

---

## 1. Form, Request Helper & HTTP/DTO Data Flow

### 1.1 Stateful Form Lifecycle (`src/main/resources/static/app.js`)
Both principal resources (**Pets** and **Owners**) use stateful HTML forms (`#pet-crud-form` and `#owner-crud-form`) backed by explicit `<label for="...">` elements, semantic input types (`text`, `number`, `tel`, `datetime-local`, `date`, `<select>`), and live API-populated relationship selectors:
- **Relationship Selection Without Hard-Coded FKs:** `#pet-owner-input` is populated by `loadOwnerSelectorOptions()` via `GET /api/owners` (and refreshed automatically whenever an owner is created, updated, or deleted). Each `<option>` stores the numeric `owner.id` in `.value` separately from the human-readable label (`#id · First Last (Phone)`). Similarly, `#appt-pet-input`, `#appt-vet-input`, and `#visit-appt-input` read live records from `/api/pets`, `/api/veterinarians`, and `/api/appointments`.
- **Create vs. Edit Mode:** Clicking **Edit** on a row invokes `startEditPet(id)` / `startEditOwner(id)` to fetch the authoritative record from the API, populate every form input, set `state.editingPetId` / `state.editingOwnerId`, switch the mode pill (`Edit Mode (PUT /api/.../{id})`), and reveal a `type="button"` **Cancel Edit** button. Clicking **Cancel Edit** or **Clear** calls `resetPetFormToCreateMode()` / `resetOwnerFormToCreateMode()`, resetting inputs without issuing any HTTP write.
- **Duplicate Submit Prevention & Recovery:** Every `submit` handler calls `e.preventDefault()`, checks a per-form `state.inFlight` guard, disables the submit button while pending, and restores button state inside `finally`. Failed inputs are **never cleared** on `400`, `409`, or network errors so the user can correct and resubmit immediately. All API-derived messages are rendered strictly via `.textContent` (never `.innerHTML`).

### 1.2 Unified `request(path, options)` Helper
`app.js` replaces read-only `apiGet()` with a unified `request(path, options = {})` helper:
1. Checks `response.status === 204` **before** parsing the body (`body = null`), avoiding the classic `SyntaxError` caused by calling `response.json()` on `DELETE` `204 No Content`.
2. Checks `content-type` (`application/json` vs. text), rejecting raw HTML error pages (`!body.trim().startsWith("<")`) so server HTML never leaks into the UI.
3. On `!response.ok`, preserves `err.status`, `err.details`, and `err.fieldErrors` (`ErrorResponse.errors[]`) so `applyFieldErrors()` maps server validation failures directly onto matching `<span class="field-error">` elements.
4. Catches `fetch()` network rejections (`TypeError`) and surfaces a recoverable message (`Unable to reach API at ... Check that the Spring Boot server is running and retry.`).

### 1.3 `PUT` vs. `PATCH` Semantics & DTO Contracts
Our backend enforces distinct semantics and DTO boundaries rather than treating `PUT` and `PATCH` as interchangeable:
- **Pets (`/api/pets/{id}`):**
  - `PUT /api/pets/{id}` (`PetController.updatePet` → `PetService.update`) expects the **complete updatable representation** (`microchipNumber`, `name`, `species`, `breed`, `age`, `ownerId`). Omitting optional fields (`breed`, `age`, `ownerId`) resets them to `null` (verified in `PetRestApiMilestone3Test` and used by the full Edit Pet form).
  - `PATCH /api/pets/{id}` (`PetController.patchPet` → `PetService.patch`) updates **only non-null fields**, leaving omitted attributes untouched. The UI exposes this explicitly in the **Quick Update Age (PATCH)** mini-form (`{ age }` only) inside Pet Detail.
- **Owners (`/api/owners/{id}`):**
  - `POST` and `PUT` accept `OwnerUpsertRequest` (`@NotBlank` on `firstName`, `lastName`, and `phoneNumber`).
  - `PATCH` accepts `PatchOwnerRequest` (all fields optional; non-null fields validated with `@Pattern(regexp = ".*\\S.*")` and `@Size`), updating only supplied attributes.

---

## 2. Three-Layer Validation Responsibilities

| Layer | Responsibility | Concrete Implementation in This Project |
|---|---|---|
| **Browser (Client JS & HTML)** | Immediate usability feedback, type hints, and avoiding pointless round-trips | `handlePetFormSubmit`, `handleOwnerFormSubmit`, `handleBookAppointmentSubmit`, `handleCompleteVisitSubmit` check required fields, microchip length (`3–50`), non-negative integer `age`, and phone length (`7–20`) before `fetch()`. |
| **Spring Boot Server (Authoritative API)** | Security/integrity boundary that cannot be bypassed by `curl` or modified DOM | Bean Validation (`@Valid`, `@NotBlank`, `@Size`, `@Min`, `@Pattern`) + `PetService` / `OwnerService` / `AppointmentService` uniqueness, FK existence, and business state guards (`GlobalExceptionHandler` → `400`, `404`, `409`). |
| **MySQL 26.7.0 (`vetclinic_db` InnoDB)** | Final persistence guardrail across all clients and concurrent sessions | `PRIMARY KEY`, `NOT NULL`, `UNIQUE` (`uk_pet_microchip`, `uk_pet_vet_datetime`, `uk_pet_vaccine_date`), `FOREIGN KEY` (`ON DELETE RESTRICT` / `CASCADE`), and `CHECK` constraints (`chk_pet_age`, `chk_owner_phone`, `chk_appointment_status`, `chk_appointment_fee`). |

---

## 3. Integrity, Deletion Policy, Server Authority & Atomic Transactions

### 3.1 Deliberate Deletion Policy (`409 Conflict` over Blind Cascade)
- **Deleting an Owner (`DELETE /api/owners/{id}`):** `OwnerService.deleteById()` locates the owner by PK (`404` if missing) and checks `petRepository.existsByOwnerId(id)`. If pets exist, it throws `ResourceConflictException` (`409 Conflict`), matching `fk_pet_owner ON DELETE RESTRICT`. Clinic staff must reassign or delete pets intentionally rather than orphaning or wiping patient records.
- **Deleting a Pet (`DELETE /api/pets/{id}`):** `PetService.deleteById()` locates the pet (`404` if missing) and checks `appointmentRepository.existsByPetId(id)`. Pets with medical/billing appointment history are rejected with **`409 Conflict`** rather than silently destroying clinic audit trails; pets without appointments delete cleanly (`204 No Content`, cascading `vaccination_record` rows per `fk_vaccination_pet ON DELETE CASCADE`).
- **UI Pagination Safety on Delete:** `loadPets()` detects when deleting the last record on `state.page > 0` leaves `rows.length === 0` while `totalElements > 0`, stepping `state.page` back to `totalPages - 1` so the user never lands on a broken blank page.

### 3.2 Server-Owned Totals & Atomic Transaction Boundary
- **Server-Calculated Fees & Status:** `BookAppointmentRequest` accepts only `{ petId, veterinarianId, appointmentDate, reasonForVisit, urgent }`—never `consultationFee` or `status`. `AppointmentService.bookAppointment()` locks the `Veterinarian` (`SELECT ... FOR UPDATE`), enforces max `5` scheduled appointments per vet per day and no exact-slot collision, computes base fee (`500.00`–`700.00`) plus `+250.00` urgent surcharge on the server, and sets `status = "SCHEDULED"`.
- **Single-Endpoint Atomic 2-Table Workflow (`POST /api/appointments/{id}/complete-visit`):**
  The browser issues **one** HTTP `POST` request (`{ vaccineName, vaccinationDate }`), never two separate writes. Inside `@Transactional` `AppointmentService.completeVisitWithVaccination()`:
  1. Acquires a pessimistic InnoDB row lock via `appointmentRepository.findByIdForUpdate(appointmentId)`.
  2. Verifies `status == "SCHEDULED"` (`409` otherwise).
  3. **Write 1 (Conditional Update):** Executes `appointmentRepository.markCompletedWithSurcharge(id, 350.00)` (`UPDATE appointment SET status = 'COMPLETED', consultation_fee = consultation_fee + 350.00 WHERE id = :id AND status = 'SCHEDULED'`) and asserts `changedRows == 1`.
  4. **Write 2 (Child Insert):** Persists `VaccinationRecord` via `vaccinationRecordRepository.saveAndFlush(record)`.
  5. **Post-Write Rollback:** If Write 2 violates `uk_pet_vaccine_date` (`DataIntegrityViolationException`), the runtime exception exits `@Transactional`, rolling back Write 1 so `appointment` remains `SCHEDULED` at its original fee, and `GlobalExceptionHandler` translates the constraint error into a clean `409 Conflict` JSON response without stack traces.

---

## 4. Test Interpretation & Diagnosed Integration Issues

1. **Positive & Negative Verification:**
   - Automated JUnit (`./mvnw.cmd test`: **51/51 passing**) and live HTTP + MySQL runs (`evidence/api_and_mysql_verification.txt`) verified full CRUD (`201`, `200`, `204`), field-level validation (`400`), missing IDs (`404`), referential delete blocks (`409`), atomic commit (`appointment` `COMPLETED` + `vaccination_record` inserted), and post-write rollback (Write 1 reverted to `SCHEDULED` & `650.00` when Write 2 hit `uk_pet_vaccine_date`).
   - Browser verification (`evidence/browser_f2_verified.png`, `evidence/network_failure_recovery.png`) confirmed zero console errors, persistent reload across MySQL, recoverable network failure banners with preserved inputs, and live atomic commit/rollback UI states.
2. **Repaired Integration Issue — Unhandled FK/Unique Violations Returning `500`:**
   - **Symptom:** Prior to Week 14 hardening, deleting a referenced `Pet` (`fk_appointment_pet ON DELETE RESTRICT`) or triggering a unique constraint violation in MySQL raised `DataIntegrityViolationException`, which fell through to `GlobalExceptionHandler.handleGenericException` and returned **`500 Internal Server Error`**.
   - **Root Cause:** No explicit pre-delete reference check existed in `PetService.deleteById()`, and `GlobalExceptionHandler` lacked handlers for `ResourceConflictException` and `DataIntegrityViolationException`.
   - **Fix:** Added `appointmentRepository.existsByPetId(id)` and `petRepository.existsByOwnerId(id)` guards throwing `ResourceConflictException`, plus a sanitized `DataIntegrityViolationException` handler in `GlobalExceptionHandler` that maps `uk_pet_vaccine_date`, `uk_pet_vet_datetime`, `uk_pet_microchip`, and FK conflicts to clean `409 Conflict` `ErrorResponse` payloads.
