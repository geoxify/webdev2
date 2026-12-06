# WEBDEV2 Week 16 — F4: Feature-Complete Test Matrix

**Branch:** `week16`  
**Automated Maven Suite:** `./mvnw.cmd test` (`65` tests total, `0` failures, `0` errors, `0` skipped)  
**Shared MySQL Evidence:** [`infoman1/week16/test_matrix.md`](https://github.com/geoxify/infoman1/tree/main/week16/test_matrix.md)

---

## 1. Automated Service Unit Tests (`Week16ServiceUnitTest` — 6 Cases, Mockito)

| ID | Requirement / Business Rule | Test Method (`Week16ServiceUnitTest`) | Expected & Actual Outcome | Evidence |
|---|---|---|---|---|
| **SVC-1** | Prevent double-booking a vet at an exact `SCHEDULED` timestamp | `rejectsDuplicateAppointmentSlotForSameVet` | Throws `ResourceConflictException`; `saveAndFlush` never invoked (**PASS**) | [`maven_test_output.txt`](./evidence/maven_test_output.txt) |
| **SVC-2** | Enforce daily vet capacity limit (`MAX_DAILY_SCHEDULED_PER_VET = 5`) | `rejectsBookingWhenVetDailyCapacityReached` | Throws `ResourceConflictException`; `saveAndFlush` never invoked (**PASS**) | [`maven_test_output.txt`](./evidence/maven_test_output.txt) |
| **SVC-3** | Server-computed specialization fee + urgent surcharge (`700 + 250 = 950`) | `computesServerConsultationFeeWithUrgentSurcharge` | Returns `AppointmentDTO` with `SCHEDULED`, trimmed reason, `950.00` (**PASS**) | [`maven_test_output.txt`](./evidence/maven_test_output.txt) |
| **SVC-4** | Reject duplicate microchip case-insensitively after trimming | `rejectsDuplicateMicrochipOnPetCreate` | Throws `DuplicateMicrochipException`; `petRepository.save` never invoked (**PASS**) | [`maven_test_output.txt`](./evidence/maven_test_output.txt) |
| **SVC-5** | Protect pets with appointment history from deletion | `rejectsDeletePetWhenAppointmentHistoryExists` | Throws `ResourceConflictException`; `petRepository.delete` never invoked (**PASS**) | [`maven_test_output.txt`](./evidence/maven_test_output.txt) |
| **SVC-6** | Delegate workload report to single SQL aggregate projection | `delegatesWorkloadReportToAggregateQuery` | Calls `findVeterinarianWorkload()` once and returns expected DTO list (**PASS**) | [`maven_test_output.txt`](./evidence/maven_test_output.txt) |

---

## 2. Automated API & Security Filter-Chain Tests (`Week16ApiSecurityTest` — 5 Cases)

| ID | Requirement | Test Method (`Week16ApiSecurityTest`) | Security & CSRF Context | Expected & Actual Outcome | Evidence |
|---|---|---|---|---|---|
| **API-SEC-1** | Anonymous denial on protected API & report routes | `anonymousRequestReturns401Json` | No session / no auth | `GET /api/pets` & `GET /api/reports/workload` → `401` `application/json` (**PASS**) | [`maven_test_output.txt`](./evidence/maven_test_output.txt) |
| **API-SEC-2** | Insufficient-role denial (`ROLE_READER` write, `ROLE_OWNER` report) | `insufficientRoleWithValidCsrfReturns403` | Authenticated session + valid `X-CSRF-TOKEN` | `403 Forbidden`; `petRepository.count()` unchanged (**PASS**) | [`maven_test_output.txt`](./evidence/maven_test_output.txt) |
| **API-SEC-3** | Authorized `ROLE_MANAGER` CRUD + cascade delete with vaccinations | `authorizedManagerCrudAndCascadeDeleteSucceeds` | `ROLE_MANAGER` session + valid `X-CSRF-TOKEN` | `POST` `201` → attach vaccine → `PUT` `200` → `DELETE` `204` (**PASS**) | [`maven_test_output.txt`](./evidence/maven_test_output.txt) |
| **API-SEC-4** | DTO validation (`"  A  "` whitespace microchip & incomplete `PUT`) | `validationRejectsWhitespacePaddedMicrochipAndIncompletePut` | `ROLE_MANAGER` session + valid `X-CSRF-TOKEN` | Both return `400` with `errors[*].field` (`microchipNumber`, `species`) (**PASS**) | [`maven_test_output.txt`](./evidence/maven_test_output.txt) |
| **API-SEC-5** | Missing ID (`404`) & duplicate/FK conflict (`409`) handling | `missingAndConflictingResourcesReturn404And409` | `ROLE_MANAGER` session + valid `X-CSRF-TOKEN` | `GET /api/pets/999999` → `404`; duplicate microchip → `409`; delete owner w/ pet → `409` (**PASS**) | [`maven_test_output.txt`](./evidence/maven_test_output.txt) |

*(Plus 9 comprehensive security/ownership scenarios in `Week15SecurityIntegrationTest`.)*

---

## 3. Real MySQL Transaction Boundary Tests (`Week16MysqlTransactionBoundaryTest` — 2 Cases)

| ID | Requirement | Test Method | Verification Method | Expected & Actual Outcome | Evidence |
|---|---|---|---|---|---|
| **MYSQL-TX-1** | Atomic multi-record commit (`appointment` + `vaccination_record`) | `commitsAppointmentUpdateAndVaccinationRecordAtomically` | No `@Transactional` on test; fresh `PROPAGATION_REQUIRES_NEW` `JdbcTemplate` read | `appointment.status='COMPLETED'`, `consultation_fee=850.00`, `vaccination_record` count `1` (**PASS**) | [`maven_test_output.txt`](./evidence/maven_test_output.txt) |
| **MYSQL-TX-2** | Post-write `uk_pet_vaccine_date` failure rolls back Write 1 | `rollsBackAppointmentUpdateAfterPostWriteVaccineConstraintFailure` | Throws `DataIntegrityViolationException`; fresh `PROPAGATION_REQUIRES_NEW` `JdbcTemplate` read | `appointment.status='SCHEDULED'`, `consultation_fee=650.00`, `vaccination_record` count `1` (**PASS**) | [`maven_test_output.txt`](./evidence/maven_test_output.txt) |

---

## 4. Live Browser Acceptance Tests (UAT-1 through UAT-9 on `http://localhost:8080`)

| ID | Workflow Covered | Steps Exercised | Expected & Actual Observed Behavior | Status |
|---|---|---|---|---|
| **UAT-1** | Login gate, invalid login & `ROLE_READER` reports | Opened `/`, submitted wrong password, then logged in as `clinic_reader` and opened `Clinic Reports` | Unauthenticated `401` gate visible; bad login showed `"Invalid username or password."`; `ROLE_READER` hid write forms and displayed 3 vet workload rows (`₱950.00`, `₱2000.00`, `₱700.00`) | **PASS** |
| **UAT-2** | Logout, `ROLE_OWNER` scope & forbidden tab hiding | Signed out, logged in as `owner_carlos`, inspected Pets tab & Reports visibility, signed out | Sign Out returned to Sign In card; `Clinic Reports` tab hidden; Pets table scoped strictly to `Bantay` & `Max` | **PASS** |
| **UAT-3** | Manager login, filter empty state & detail view | Logged in as `clinic_manager`, filtered `"Dragon"`, reset, inspected `Bantay` (#1) | Empty banner `'No pets found for species "Dragon".'`; Detail showed Owner `Carlos Mendoza`, 2 vaccines, 1 appointment | **PASS** |
| **UAT-4** | Invalid form submission | Submitted `"  A  "` microchip with empty Name and Species | Inline field errors + `"Please fix the highlighted fields before submitting."`; pet count stayed `6 total` | **PASS** |
| **UAT-5** | Create + browser reload persistence | Created `MochiUAT` (`MC-W16-UAT-01`), reloaded page (`page.reload()`), checked size `20` | `201` banner `"Registered Pet #11 (MochiUAT) successfully."`; session & `MochiUAT` persisted after reload | **PASS** |
| **UAT-6** | Update (`PUT` Edit + `PATCH` Quick Age) | Edited `MochiUAT` → `MochiUAT Updated` (age `3`), then patched age to `4` | `PUT` `200` + `PATCH` `200` (`Age 4 yr(s)`). *(Caught & fixed stale submit button label bug `DEF-3`)* | **PASS** |
| **UAT-7** | Book, atomic visit commit, rollback error, cancel & report sync | Booked urgent (`₱750.00`) → completed w/ `FVRCP Core` (`₱1100.00`) → booked 2nd & retried duplicate `FVRCP Core` (`409` rollback) → cancelled → checked `Clinic Reports` | Atomic commit `200` (`₱1100.00`), duplicate rollback `409` (`Transaction rolled back.`), `CANCELLED` badge, `Dr. Roberto Cruz` report updated to `₱2050.00` (excluding cancelled) | **PASS** |
| **UAT-8** | Delete policy (`409` protected vs. `204` clean delete) | Confirmed delete on `MochiUAT Updated` (has appointments), then created & deleted `TempDel` (no appointments) | `MochiUAT Updated` blocked (`409`: `existing clinic appointment history`); `TempDel` deleted (`204`: `"Deleted Pet #12 (TempDel)."`) | **PASS** |
| **UAT-9** | Small viewport (`375x812`) & keyboard tab navigation | Resized to `375x812`, focused `#tab-pets`, pressed `ArrowRight` → `#tab-owners`, then `ArrowLeft` | Controls wrapped cleanly with zero clipping (`<= 375px`); `ArrowRight`/`ArrowLeft` switched `aria-selected` & active tab ([`browser_f4_mobile_keyboard.png`](./evidence/browser_f4_mobile_keyboard.png)) | **PASS** |
