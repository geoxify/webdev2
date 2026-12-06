# WEBDEV2 Week 17 — F5: Release User Acceptance Testing (`uat.md`)

**Release Branch:** `week17`  
**Packaged Artifact Tested:** `target/webdev2-0.0.1-SNAPSHOT.jar` (`--spring.profiles.active=release`, run from clean directory without `application-local.properties`)  
**Tester & Date:** Geoff Benedict P. Cariño (`2511028`) · `2026-12-06`  
**Evidence Files:** [`evidence/maven_verify_output.txt`](./evidence/maven_verify_output.txt), [`evidence/release_jar_uat.txt`](./evidence/release_jar_uat.txt), [`evidence/browser_f5_signout.png`](./evidence/browser_f5_signout.png)  
**Cross-Referenced DB Restore Report:** [`infoman1/week17/restore_report.md`](https://github.com/geoxify/infoman1/blob/main/week17/restore_report.md)

---

## 1. Executed Release UAT Scenarios (6 Required Scenarios)

| ID | Release Scenario | Steps Exercised Against Packaged JAR (`http://localhost:8080/`) | Actual Observed Outcome | Status |
|---|---|---|---|---|
| **UAT-REL-1** | **Anonymous protection & login** | Verified `GET /api/health` (`UP`), confirmed anonymous `GET /api/pets/13` returns `401`, opened `/` showing Sign In card (`F5 Reproducible Release`, `Same-Origin`), submitted `clinic_manager` with bad password `WrongPassword123`, then signed in validly | Anonymous API returned `401`; wrong password displayed `"Invalid username or password."`; valid login rotated session + CSRF and loaded workspace | **PASS** |
| **UAT-REL-2** | **Authorized CRUD & delete policy** | Signed in as `clinic_manager`, created Pet `#13` (`MC-W17-REL-01`, `MochiRel`, `Cat`, `Scottish Fold`, age `2`, Owner `#1`), edited (`PUT`) to `MochiRel Updated` (`age=3`), tested delete on `#13` (has appointments) vs new `TempDelRel` (`#14`, 0 appointments) | `POST` `201`, `PUT` `200` (button label reset to `Register Pet`), `DELETE /api/pets/13` blocked (`409 Conflict`), `DELETE /api/pets/14` succeeded (`204 No Content`) | **PASS** |
| **UAT-REL-3** | **Read-only denial** | Signed in as `clinic_reader` (`ROLE_READER`) in live browser and via API with valid `X-CSRF-TOKEN` | Write forms (`Register New Pet`) hidden in UI; `POST /api/pets` with valid CSRF rejected with `403 Forbidden` | **PASS** |
| **UAT-REL-4** | **Report, filter & pagination** | Filtered `Dragon` (empty state) -> reset -> switched page size to `20`, opened `Clinic Reports` as `clinic_reader` and after manager visits (`clinic_manager`) | Empty query displayed `"No pets found for species \"Dragon\"."`; `Clinic Reports` matched `v_veterinarian_workload` (`₱950.00` -> `₱2800.00` for Dr. Roberto Cruz) | **PASS** |
| **UAT-REL-5** | **Atomic transaction & failed rollback** | Booked urgent `#14` (`₱750.00`), completed with `FVRCP Booster` (`2026-12-30`), booked urgent `#15` (`₱750.00`), retried duplicate `FVRCP Booster` (`2026-12-30`); also verified on `vetclinic_restore_check` (`http://localhost:8081`) | `#14` committed atomically (`COMPLETED`, `₱1100.00`); `#15` returned `409` (`"Transaction rolled back."`) and stayed `SCHEDULED` (`₱750.00`) | **PASS** |
| **UAT-REL-6** | **Logout & packaged JAR restart persistence** | Clicked `Sign Out` (`POST /api/auth/logout`), verified post-logout `GET /api/auth/me` returned `401`, stopped JVM (`PID 23568`), restarted packaged JAR (`PID 18232`), signed back in and queried `#13`, `#14`, `#15`, and vaccinations | Sign Out returned to Sign In screen ([`browser_f5_signout.png`](./evidence/browser_f5_signout.png)); after full JVM restart, `MochiRel Updated`, Appointments `#14`/`#15`, and `FVRCP Booster` remained persisted in MySQL | **PASS** |

---

## 2. Automated Build & Test Gate (`./mvnw.cmd clean verify`)

- **Command:** `.\mvnw.cmd clean verify`
- **Result:** `BUILD SUCCESS` — **68 tests executed, 0 failures, 0 errors, 0 skipped** (including `Week17ReleaseVerificationTest` covering `/api/health`, port-agnostic `config.js`, and anonymous `/api/pets` protection), plus `target/webdev2-0.0.1-SNAPSHOT.jar` packaged without `application-local.properties`.
- **Baseline Cleanup:** After `UAT-REL-6`, synthetic rows `#13`, `#14`, `#15` were removed from `vetclinic_db` via DML `DELETE`, restoring the clean 6-pet, 6-appointment, 6-vaccination baseline.
