# WEBDEV2 Week 16 — F4: Tested Feature-Complete Application (Checkpoint)

**Course:** Web Development 2 (`WEBDEV2`)  
**Milestone:** F4 — Tested Feature-Complete Application (Week 16)  
**Student:** Geoff Benedict P. Cariño (`2511028`)  
**Repository & Branch:** [`https://github.com/geoxify/webdev2/tree/week16`](https://github.com/geoxify/webdev2/tree/week16)  
**Shared INFOMAN1 Evidence:** [`https://github.com/geoxify/infoman1/tree/main/week16`](https://github.com/geoxify/infoman1/tree/main/week16)

---

## 1. Feature-Complete Release Candidate Checklist

| Requirement | Status | Evidence |
|---|---|---|
| Cumulative Spring Boot REST API + Vanilla JS portal (`Pet`, `Owner`, `Appointment`, `Veterinarian`, `Report`) | **Complete** | Root app on `week16` branch; `UAT-1`..`UAT-9` ([`test_matrix.md`](./test_matrix.md)) |
| Session auth (`HttpSession`), `BCryptPasswordEncoder(12)`, CSRF rotation, role/ownership enforcement | **Complete** | `Week15SecurityIntegrationTest` + `Week16ApiSecurityTest` |
| Minimum 3 isolated service unit tests | **Complete (6)** | `Week16ServiceUnitTest` ([`maven_test_output.txt`](./evidence/maven_test_output.txt)) |
| Minimum 5 API/security automated tests with real filter chain & CSRF | **Complete (5)** | `Week16ApiSecurityTest` ([`maven_test_output.txt`](./evidence/maven_test_output.txt)) |
| Minimum 2 real MySQL commit & post-write rollback tests across service boundary | **Complete (2)** | `Week16MysqlTransactionBoundaryTest` + `infoman1/week16/verification.sql` |
| Minimum 8 browser acceptance tests (incl. reload persistence, mobile viewport, keyboard nav) | **Complete (9)** | `UAT-1`..`UAT-9` ([`browser_f4_mobile_keyboard.png`](./evidence/browser_f4_mobile_keyboard.png)) |
| Safe configuration example (no committed secrets) & root-cause defect repairs | **Complete** | [`application-local.properties.example`](../../src/main/resources/application-local.properties.example), [`defects.md`](./defects.md) |

---

## 2. Safe Configuration & Setup Commands

1. Provision `vetclinic_db` and restricted MySQL accounts from `infoman1/week13/` and `infoman1/week15/`, and sync `vetclinic_test` via `infoman1/week16/test_schema_sync.sql`.
2. Copy `src/main/resources/application-local.properties.example` to gitignored `src/main/resources/application-local.properties` (or set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `SEED_DEMO_USERS`, `DEMO_*_PASSWORD` environment variables).
3. Run the automated test suite (`vetclinic_test`):
   ```powershell
   .\mvnw.cmd test
   ```
4. Launch the application (`vetclinic_db` via `vetclinic_app@localhost`):
   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

---

## 3. Remaining Limitations & Known Notes

- **Manual Browser UAT vs. Headless JS Test Runner:** Browser UAT (`UAT-1`..`UAT-9`) was executed via live Playwright browser inspection rather than a Node/Playwright test runner inside Maven, because the project uses a zero-Node Vanilla JS frontend.
- **Surefire `ApplicationTests` Exclusion:** `pom.xml` retains `<exclude>**/*ApplicationTests.java</exclude>` from the project template; all 19 test classes (`65` tests) run automatically on `.\mvnw.cmd test`.

---

## 4. Change Log

- **Branched `week16` from `week15`** (prior branches left untouched).
- Added `PutPetRequest.java` and trimmed-length DTO validation across `CreatePetRequest`, `UpdatePetRequest`, `OwnerUpsertRequest`, `PatchOwnerRequest`, and `BookAppointmentRequest`, plus `PetService.requireMinTrimmedLength` and `GlobalExceptionHandler` `chk_`/`uk_` mappings.
- Added `CascadeType.REMOVE` to `Pet.vaccinationRecords` and refactored `ReportService` to use `VeterinarianRepository.findVeterinarianWorkload()` SQL aggregation.
- Added `application-local.properties.example`, disabled dev user seeding in `src/test/resources/application.properties`, and fixed `app.js`/`index.html`/`styles.css` (stale edit button label, cancel detail refresh, duplicate `/api/owners` fetch, `tablist`/`tab` keyboard navigation, mobile viewport wrapping).
- Added `Week16ServiceUnitTest` (6), `Week16ApiSecurityTest` (5), `Week16MysqlTransactionBoundaryTest` (2), and Week 16 documentation/evidence under `docs/week16/`.
