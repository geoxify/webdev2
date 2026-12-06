# WEBDEV2 Week 13 — F1: Connect the Vanilla JS Frontend (Checkpoint)

**Course:** Web Development 2 (WEBDEV2)  
**Milestone:** F1 — Connected Foundation (Week 13)  
**Student:** Geoff Benedict P. Cariño (`2511028`)  
**Repository & Branch:** [`https://github.com/geoxify/webdev2/tree/week13`](https://github.com/geoxify/webdev2/tree/week13)  
**Shared INFOMAN1 Weekly Folder:** [`https://github.com/geoxify/infoman1/tree/main/week13`](https://github.com/geoxify/infoman1/tree/main/week13)

---

## 1. Environment Versions

| Component | Version |
|---|---|
| **JDK Runtime / Compiler Target** | Java `24.0.2` runtime / Maven target `17` |
| **Spring Boot** | `4.1.2` |
| **Hibernate ORM** | `7.4.13.Final` |
| **MySQL Server** | `26.7.0` (MySQL Community Server - GPL) |
| **Frontend Stack** | Vanilla HTML5 + CSS3 + ES2022 JavaScript (no framework) |

---

## 2. Requirements & Feature-to-Test Map

| Req ID | Requirement | Implementation Files | Automated / Live Test & Evidence |
|---|---|---|---|
| **REQ-1** | Paginated, sorted, species-filtered pet list with loading & empty states | `PetController.java`, `PetService.java`, `src/main/resources/static/app.js`, `index.html` | `Lab11Milestone3Test`, `Week13FrontendApiIntegrationTest#testEmptySpeciesFilterReturnsSuccessfulEmptyPage`, [`evidence/api_and_sql_comparison.txt`](./evidence/api_and_sql_comparison.txt) |
| **REQ-2** | Pet detail inspection with linked owner, vaccinations, appointments & 404 handling | `PetController.java`, `OwnerController.java`, `AppointmentController.java`, `app.js` | `Week13FrontendApiIntegrationTest#testRelatedResourceReadEndpointsAnd404s`, [`evidence/states_and_cors.txt`](./evidence/states_and_cors.txt) |
| **REQ-3** | Owners directory listing & owner-to-pets detail view | `OwnerController.java`, `OwnerService.java`, `OwnerRepository.java`, `app.js` | `Week13FrontendApiIntegrationTest`, verified in browser **Owners Directory** tab |
| **REQ-4** | Clinic appointments schedule & veterinarians directory | `AppointmentController.java`, `VeterinarianController.java`, `AppointmentService.java`, `VeterinarianService.java` | `Week13FrontendApiIntegrationTest`, [`evidence/browser_schedule_verified.png`](./evidence/browser_schedule_verified.png) |
| **REQ-5** | DTO boundary & CORS origin policy without wildcard/secrets | `WebConfig.java`, `config.js`, `PetRestApiMilestone3Test#testDtoLayerAuditNoEntitiesInRestControllers` | `Week13FrontendApiIntegrationTest#testCorsAllowsStaticDevServerOrigin`, [`evidence/states_and_cors.txt`](./evidence/states_and_cors.txt) |
| **REQ-6** | Shared MySQL schema (`vetclinic_db`) alignment with INFOMAN1 | `application.properties`, `Pet.java`, `Appointment.java`, `infoman1/week13/schema.sql`, `seed.sql`, `views.sql` | `Task5CapstoneModelTest`, `PetCrudIntegrationTest`, [`evidence/api_and_sql_comparison.txt`](./evidence/api_and_sql_comparison.txt) |

---

## 3. Setup & Run Commands

1. **Initialize shared MySQL database** (from `infoman1/week13/`):
   ```powershell
   cmd /c 'mysql -u root -p < ..\infoman1\week13\schema.sql'
   cmd /c 'mysql -u root -p < ..\infoman1\week13\seed.sql'
   cmd /c 'mysql -u root -p < ..\infoman1\week13\views.sql'
   ```
2. **Configure local MySQL credentials** (never commit `application-local.properties`):
   Create `src/main/resources/application-local.properties` or set `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` environment variables.
3. **Run the automated test suite** (uses isolated `vetclinic_test` database):
   ```powershell
   ./mvnw.cmd test
   ```
   Observed result: **49 tests run, 0 failures, 0 errors, 0 skipped**.
4. **Start the Spring Boot + Vanilla JS application**:
   ```powershell
   ./mvnw.cmd spring-boot:run
   ```
   Open `http://localhost:8080/` in a browser (same-origin HTTP).  
   *(Optional cross-origin test: serve `src/main/resources/static/` on `http://localhost:5500`, e.g. `python -m http.server 5500`, which calls `http://localhost:8080/api/...` using the configured CORS policy.)*

---

## 4. Evidence Paths

- [`docs/week13/lecture.md`](./lecture.md) — Architecture, contracts, CORS, DTO boundary, and diagnosis
- [`docs/week13/evidence/api_and_sql_comparison.txt`](./evidence/api_and_sql_comparison.txt) — Live JSON responses vs. direct MySQL `vetclinic_db` queries
- [`docs/week13/evidence/states_and_cors.txt`](./evidence/states_and_cors.txt) — Empty species filter (`200 OK` empty page), `404 Not Found` JSON, and CORS preflight `200`/`403` evidence
- [`docs/week13/evidence/browser_schedule_verified.png`](./evidence/browser_schedule_verified.png) — Verified live browser screenshot of the Vanilla JS portal

---

## 5. Known Defects & Planned Next Milestones

- **Browser Create/Update/Delete forms not yet wired (F2 / Week 14):** F1 implements the read interface (`GET` list, filter, sort, pagination, and detail lookup). Full browser CRUD forms and atomic multi-record appointment workflow land in Week 14.
- **No user authentication yet (F3 / Week 15):** All `/api/**` read endpoints are currently open for local F1 development; login, password hashing, and role authorization will be added in Week 15.

---

## 6. Change Log

- **Branch `week13` created from `week11`.**
- Aligned `application.properties` (`ddl-auto=none`, `vetclinic_db` default, placeholder credentials) and added isolated `src/test/resources/application.properties` (`vetclinic_test`).
- Aligned `Pet.java` column lengths/nullability and added `Appointment.consultationFee` (`DECIMAL(10,2)`).
- Added DTO-backed read endpoints (`OwnerController`, `VeterinarianController`, `AppointmentController`, `GET /api/pets/{id}/vaccinations`).
- Added configurable CORS origins (`app.cors.allowed-origins`) in `WebConfig.java`.
- Built standalone Vanilla HTML/CSS/JS frontend (`src/main/resources/static/index.html`, `styles.css`, `app.js`, `config.js`) and freed `/` from `TaskController`.
- Added `Week13FrontendApiIntegrationTest` (49/49 Maven tests passing) and captured live browser + SQL verification evidence.
