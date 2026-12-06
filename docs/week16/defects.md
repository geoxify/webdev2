# WEBDEV2 Week 16 — F4: Diagnosed Defects & Root-Cause Repairs

**Branch:** `week16`  
**Shared MySQL Defect Log:** [`infoman1/week16/defects.md`](https://github.com/geoxify/infoman1/tree/main/week16/defects.md)

---

## DEF-1: Whitespace-Padded Input Validation Bypass & Incomplete `PUT /api/pets/{id}` Validation

- **Reproduction:**
  1. `POST /api/pets` with `"microchipNumber": "  A  "` passed `@NotBlank` + `@Size(min=3)`, got trimmed to `"A"` by `PetService`, and triggered MySQL `chk_pet_microchip` (`409 Conflict` on `vetclinic_db`, or silent save on unsynced `vetclinic_test`).
  2. `PUT /api/pets/{id}` missing `species` passed Bean Validation because it shared `UpdatePetRequest` with `PATCH`, returning `400` without `fieldErrors`.
- **Root Cause:** Untrimmed `@Size(min=3)` / `\s` phone regexes in DTOs, shared `UpdatePetRequest` for `PUT` and `PATCH`, and missing `chk_` handler in `GlobalExceptionHandler`.
- **Changed Files:** `PutPetRequest.java` (new), `CreatePetRequest.java`, `UpdatePetRequest.java`, `OwnerUpsertRequest.java`, `PatchOwnerRequest.java`, `BookAppointmentRequest.java`, `PetController.java`, `PetService.java`, `GlobalExceptionHandler.java`.
- **Retest:** `Week16ApiSecurityTest.validationRejectsWhitespacePaddedMicrochipAndIncompletePut` (`400` with structured `errors[*].field`), plus all 65 Maven tests passing.

---

## DEF-2: Pet Vaccination Cascade Delete Parity & Test Config Isolation

- **Reproduction:** Deleting a pet with `VaccinationRecord` rows (and zero appointments) succeeded on `vetclinic_db` via `ON DELETE CASCADE`, but failed on `vetclinic_test` because Hibernate-created FK `FKq6eysqrbvg8ob1ead0fu83orl` lacked `ON DELETE CASCADE` and `Pet.vaccinationRecords` omitted `CascadeType.REMOVE`. Additionally, `src/test/resources/application.properties` inherited `app.seed.users.enabled=true` from `application-local.properties`.
- **Root Cause:** Missing `CascadeType.REMOVE` on `Pet.vaccinationRecords`, missing `CHECK`/view sync on `vetclinic_test`, and missing explicit `app.seed.users.enabled=false` in test properties.
- **Changed Files:** `Pet.java`, `src/test/resources/application.properties`, and [`infoman1/week16/test_schema_sync.sql`](https://github.com/geoxify/infoman1/tree/main/week16/test_schema_sync.sql).
- **Retest:** `Week16ApiSecurityTest.authorizedManagerCrudAndCascadeDeleteSucceeds` (`204 No Content`) and full `.\mvnw.cmd test` (`65/65`).

---

## DEF-3: Stale Pet Form Submit Button After `PUT` Edit & Cancel Detail Refresh (`app.js`)

- **Reproduction:** Observed during live browser UAT (`UAT-6`): after saving a `PUT /api/pets/{id}` edit, the form header reverted to `"Create Mode (POST)"` while the submit button stayed `"Save Changes (PUT)"`. Also cancelling an appointment did not refresh an open Pet Detail panel, and login triggered duplicate `GET /api/owners` requests.
- **Root Cause:** `handlePetFormSubmit`'s `finally` block checked `if (state.editingPetId == null && !isEdit) ... else { submitBtn.textContent = originalLabel; }`, restoring `"Save Changes (PUT)"` after `resetPetFormToCreateMode` cleared `state.editingPetId`; `handleCancelAppointment` omitted `loadPetDetail(updated.petId)`.
- **Changed Files:** `src/main/resources/static/app.js`, `src/main/resources/static/index.html`, `src/main/resources/static/styles.css`.
- **Retest:** Re-verified `.\mvnw.cmd test` (`65/65` green) after final `app.js` fix and confirmed `UAT-1`..`UAT-9` in live browser.
