# WEBDEV2 Week 15 — F3: Authentication and Authorization (Checkpoint)

**Course:** Web Development 2 (`WEBDEV2`)  
**Milestone:** F3 — Authentication and Authorization (Week 15)  
**Student:** Geoff Benedict P. Cariño (`2511028`)  
**Repository & Branch:** [`https://github.com/geoxify/webdev2/tree/week15`](https://github.com/geoxify/webdev2/tree/week15)  
**Shared INFOMAN1 Folder:** [`https://github.com/geoxify/infoman1/tree/main/week15`](https://github.com/geoxify/infoman1/tree/main/week15)

---

## 1. Setup & Secure Local Account Provisioning (No Secrets Committed)

1. **Initialize MySQL schema, views, `clinic_user`, and least-privilege accounts** from [`infoman1/week15`](https://github.com/geoxify/infoman1/tree/main/week15):
   - Execute `infoman1/week13/{schema.sql, seed.sql, views.sql}` and `infoman1/week15/auth_schema.sql` as MySQL administrator (`root`).
   - Substitute placeholders locally in `infoman1/week15/access_control.sql` to provision `'vetclinic_app'@'localhost'` (DML only) and `'vetclinic_report'@'localhost'` (view `SELECT` only).
2. **Configure local credentials outside Git** in `src/main/resources/application-local.properties` (gitignored) or OS environment variables:
   ```properties
   spring.datasource.username=vetclinic_app
   spring.datasource.password=<YOUR_LOCAL_APP_PASSWORD>
   app.seed.users.enabled=true
   app.seed.users.manager-password=<YOUR_LOCAL_MANAGER_PASS>
   app.seed.users.reader-password=<YOUR_LOCAL_READER_PASS>
   app.seed.users.owner-password=<YOUR_LOCAL_OWNER_PASS>
   ```
   On startup, `ClinicUserSeeder` encodes the configured local passwords with `BCryptPasswordEncoder(12)` and inserts `clinic_manager` (`ROLE_MANAGER`), `clinic_reader` (`ROLE_READER`), and `owner_carlos` (`ROLE_OWNER`, `owner_id=1`) if absent.
3. **Run the automated test suite** (executes against isolated `vetclinic_test` database):
   ```powershell
   ./mvnw.cmd test
   ```
4. **Start the application & open the portal:**
   ```powershell
   ./mvnw.cmd spring-boot:run
   # Open http://localhost:8080/
   ```

---

## 2. Requirement → Feature/File → Test/Evidence Matrix

| Requirement | Implementation Files | Test & Evidence |
|---|---|---|
| Spring Security filter chain, BCrypt (`12`), `HttpSession`, JSON `401`/`403` | `SecurityConfig.java`, `RestAuthenticationEntryPoint.java`, `RestAccessDeniedHandler.java`, `GlobalExceptionHandler.java`, `application.properties` | `Week15SecurityIntegrationTest`, [`security_tests.md`](./security_tests.md), [`evidence/security_matrix_live.txt`](./evidence/security_matrix_live.txt) |
| Database-backed accounts (`clinic_user`) & opt-in local BCrypt provisioning | `ClinicUser.java`, `ClinicUserRepository.java`, `ClinicUserPrincipal.java`, `ClinicUserDetailsService.java`, `ClinicUserSeeder.java`, `infoman1/week15/auth_schema.sql` | `$2a$12$` prefix + 60-char hash verified in `vetclinic_db.clinic_user`; `PasswordEncoder` assertions in `Week15SecurityIntegrationTest` |
| Login / logout / current-user / CSRF endpoints | `AuthController.java`, `LoginRequest.java`, `CurrentUserDTO.java`, `CsrfTokenDTO.java` | Verified in `Week15SecurityIntegrationTest`, live PowerShell `Invoke-WebRequest`, and browser sign-in/out |
| Backend role & object-ownership boundaries (`ROLE_MANAGER`, `ROLE_READER`, `ROLE_OWNER`) | `ClinicAccessGuard.java`, `PetController.java`, `PetService.java`, `OwnerController.java`, `OwnerService.java`, `AppointmentController.java`, `AppointmentService.java`, `VeterinarianController.java`, `ReportController.java` | Scenarios `SEC-4`, `SEC-5`, `SEC-6`, `SEC-9` in `Week15SecurityIntegrationTest` & `security_matrix_live.txt` |
| Vanilla JS login/logout, in-memory CSRF lifecycle & role-aware UI | `index.html`, `styles.css`, `app.js` | Verified in headless browser (`ROLE_READER` read-only + reports, Sign Out, `ROLE_MANAGER` CRUD UI in [`browser_f3_manager.png`](./evidence/browser_f3_manager.png)) |

---

## 3. Changed API Contract Summary

- **New Authentication & CSRF Endpoints (`/api/auth`):**
  - `GET /api/auth/csrf` *(public)* → `200 OK` `{ headerName, parameterName, token }`
  - `POST /api/auth/login` *(CSRF-protected, public)* → `200 OK` `CurrentUserDTO` or `401 Unauthorized` `ErrorResponse`
  - `POST /api/auth/logout` *(CSRF-protected)* → `200 OK` invalidating `HttpSession`
  - `GET /api/auth/me` *(authenticated)* → `200 OK` `CurrentUserDTO` or `401 Unauthorized`
- **New Read-Only Report Endpoint (`/api/reports`):**
  - `GET /api/reports/workload` (`ROLE_MANAGER`, `ROLE_READER`) → `200 OK` `List<VeterinarianWorkloadDTO>` (`403` for `ROLE_OWNER`)
- **Existing `/api/pets/**`, `/api/owners/**`, `/api/appointments/**`, `/api/veterinarians`:**
  - Now return `401 Unauthorized` when unauthenticated and `403 Forbidden` when role/ownership/CSRF checks fail (no HTML login redirects).

---

## 4. Known Defects & Cross-Reference

- **INFOMAN1 Cross-Reference:** Database-level privilege separation (`'vetclinic_app'@'localhost'` DML-only vs `'vetclinic_report'@'localhost'` view-only `SELECT` and `REVOKE`/restore proofs) is documented in [`infoman1/week15/checkpoint.md`](https://github.com/geoxify/infoman1/tree/main/week15/checkpoint.md).
- **Bug fixed during browser verification:** `.user-session-bar` (`display: inline-flex`) in `styles.css` initially overrode `.hidden` (`display: none`) on the unauthenticated screen; resolved via `.hidden { display: none !important; }` and clearing header user text on sign-out.

---

## 5. Change Log

- **Branched `week15` from `week14`.**
- Added `spring-boot-starter-security` and `spring-security-test` in `pom.xml`.
- Implemented `ClinicUser` entity/repository, `ClinicUserDetailsService`, `ClinicAccessGuard`, `SecurityConfig`, `AuthController`, `ReportController`/`ReportService`, `ClinicUserSeeder`, and `401`/`403` JSON handling in `GlobalExceptionHandler`.
- Enforced `@PreAuthorize` role + object-ownership rules across `PetController`/`PetService`, `OwnerController`/`OwnerService`, `AppointmentController`/`AppointmentService`, and `VeterinarianController`.
- Upgraded Vanilla JS portal (`index.html`, `styles.css`, `app.js`) with Sign-In gate, Sign Out, in-memory CSRF token rotation, `401` session-expiry recovery, `Clinic Reports` tab, and role-aware controls.
- Added `Week15SecurityIntegrationTest`, updated legacy integration tests with `@WithMockUser` for `ROLE_MANAGER`, and captured live MySQL + API + browser verification evidence.
