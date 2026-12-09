# WEBDEV2 Week 18 — Final Technical Defense (`lecture.md`)

**Course:** Web Development 2 (`WEBDEV2`)  
**Assessment:** Week 18 Final Examination — Full-Stack Release and Walkthrough  
**Student:** Geoff Benedict P. Cariño (`2511028`)  
**Repository & Final Branch:** [`https://github.com/geoxify/webdev2/tree/finals`](https://github.com/geoxify/webdev2/tree/finals)  
**Shared INFOMAN1 Final Folder:** [`https://github.com/geoxify/infoman1/tree/main/week18`](https://github.com/geoxify/infoman1/tree/main/week18)  
**Walkthrough Timestamp Reference:** See [`submission.md`](./submission.md) & [`walkthrough_script.md`](./walkthrough_script.md)

---

## 1. Full-Stack Architecture & Contract Defense

### 1.1 End-to-End Request Trace (Vanilla JS → Spring Boot → MySQL → Browser)
Tracing `GET /api/pets?page=0&size=5&sort=id,asc` and `POST /api/pets` through the `finals` codebase:

1. **Browser (`src/main/resources/static/config.js` & `app.js`):**
   - `config.js` resolves `API_BASE` to `""` on any same-origin Spring Boot HTTP/HTTPS port (falling back to `"http://localhost:8080"` only for standalone static dev ports `3000`, `5500`, `5173`).
   - `app.js` invokes `fetch(...)` with `credentials: "same-origin"` (sending the `HttpOnly` `JSESSIONID` cookie) and attaches `X-CSRF-TOKEN` from `state.csrf` (in memory only) on all mutating calls (`POST`/`PUT`/`PATCH`/`DELETE`).
   - All DOM output uses `document.createElement` and `.textContent` — never `innerHTML` on user-supplied values.
2. **Security Filter Chain (`SecurityConfig.java`):**
   - Validates `JSESSIONID` via `HttpSessionSecurityContextRepository`, enforces CSRF via `HttpSessionCsrfTokenRepository`, checks route role rules, and maps unauthenticated or unauthorized requests to JSON via `RestAuthenticationEntryPoint` (`401`) and `RestAccessDeniedHandler` (`403`).
3. **REST Controller & DTO Boundary (`PetController.java`, `CreatePetRequest.java`, `PutPetRequest.java`, `UpdatePetRequest.java`, `PetDTO.java`):**
   - Controllers never accept or return JPA `@Entity` objects (`Pet`, `Owner`, `ClinicUser`). Incoming JSON binds to validated DTO classes (`CreatePetRequest`, `PutPetRequest`, `UpdatePetRequest`, `OwnerUpsertRequest`, `PatchOwnerRequest`) and immutable Java `record` DTOs (`BookAppointmentRequest`, `CompleteVisitRequest`, `LoginRequest`), returning response DTOs (`PetDTO`, `OwnerDTO`, `OwnerDetailDTO`, `AppointmentDTO`, `CurrentUserDTO`, `VeterinarianWorkloadDTO`) rather than entities. Validation uses Jakarta Bean Validation (`@NotBlank`, `@Pattern` on trimmed lengths, `@Min(0)`).
   - `PetController` returns semantic HTTP statuses: `200 OK`, `201 Created` (with `Location` header), `204 No Content`, `400 Bad Request`, `401 Unauthorized`, `403 Forbidden`, `404 Not Found`, and `409 Conflict`.
4. **Service Layer (`PetService.java`):**
   - Holds `@Transactional` boundaries (`@Transactional(readOnly = true)` at class level, `@Transactional` on mutations), normalizes/trims strings, validates sort fields against `ALLOWED_SORT_FIELDS` and caps `MAX_PAGE_SIZE = 100`, enforces business invariants (case-insensitive microchip uniqueness, `deleteById` appointment-history check), and maps entities to `PetDTO` inside the active transaction so lazy JPA associations never leak into serialization.
5. **Repository / JPA / HikariCP (`PetRepository.java`, `application.properties`):**
   - Spring Data JPA executes bound-parameter prepared statements over HikariCP as `'vetclinic_app'@'localhost'` (`spring.jpa.hibernate.ddl-auto=none` — schema DDL belongs exclusively to `infoman1/week18/release/`; `none` rather than `validate` is used because the cumulative repository still retains earlier Week 7–9 lab `@Entity` classes used by the regression suite on disposable `vetclinic_test`).
6. **Centralized Error Handling (`GlobalExceptionHandler.java` → `ErrorResponse.java`):**
   - `@RestControllerAdvice` maps `MethodArgumentNotValidException` → `400` with `{ field, message }` items in `errors`, `AuthorizationDeniedException` → `403`, `ResourceNotFoundException` / `PetNotFoundException` → `404`, `DuplicateMicrochipException` / `ResourceConflictException` / `DataIntegrityViolationException` → `409`, and unexpected exceptions → generic `500` JSON without leaking SQL, stack traces, or credentials.

---

## 2. Authentication, Authorization & Security Reasoning

### 2.1 Database Identity vs. Application Users
- **Database Runtime Account (`'vetclinic_app'@'localhost'`):** Provisioned with DML-only grants (`SELECT, INSERT, UPDATE, DELETE`) on `vetclinic_db.*` and zero DDL (`CREATE`, `ALTER`, `DROP`, `GRANT`). Never exposed to browser JS.
- **Read-Only Reporting Account (`'vetclinic_report'@'localhost'`):** Holds `SELECT` solely on the three SQL views (`v_appointment_schedule`, `v_pet_owner_directory`, `v_veterinarian_workload`), protecting `clinic_user.password_hash` and base tables.
- **Application End Users (`vetclinic_db.clinic_user`):** Differentiated in Spring Security into `ROLE_MANAGER`, `ROLE_READER`, and `ROLE_OWNER` (linked via `owner_id`).

### 2.2 Session, Password Hashing, CSRF & CORS
- **Passwords:** Hashed with `BCryptPasswordEncoder(12)` (`$2a$12$...`), never logged (`ClinicUser.toString()` omits `passwordHash`), and never returned in `CurrentUserDTO`.
- **Sessions:** Server-side `HttpSession` (`http-only=true`, `same-site=lax`, `secure=${SESSION_COOKIE_SECURE:false}` for local HTTP and `true` behind HTTPS) with `request.changeSessionId()` called explicitly in `AuthController.login()` alongside `SecurityConfig`'s `sessionFixation().changeSessionId()`, and full server-session invalidation via `SecurityContextLogoutHandler` on `POST /api/auth/logout`.
- **CSRF vs. CORS:**
  - `WebConfig.java` configures explicit allowed origins (`CORS_ALLOWED_ORIGINS`, never `*` with `allowCredentials(true)`). CORS governs browser cross-origin response reading and is **not** authentication.
  - `SecurityConfig.java` enforces `HttpSessionCsrfTokenRepository` (`X-CSRF-TOKEN` header) with `CsrfTokenRequestAttributeHandler`. Login rotates the session and `app.js` immediately fetches the new CSRF token (`GET /api/auth/csrf`) into memory (`state.csrf`).
- **Backend-Enforced Roles & Ownership (`ClinicAccessGuard.java`):**
  - `app.js` hides mutation controls for `ROLE_READER` and `ROLE_OWNER` solely for UX. Every route and method enforces `@PreAuthorize` + `SecurityFilterChain`: `ROLE_READER` gets `403` on any mutation; `ROLE_OWNER` is scoped by `authenticatedOwnerId` (`403` when reading/patching another owner's pet or reassigning `ownerId`, and `403` on `/api/reports/**`).

---

## 3. Business Rules & Transaction Explanation

### 3.1 Multi-Record Atomic Workflow (`AppointmentService.completeVisitWithVaccination`)
- **Business Invariant:** An appointment may transition from `SCHEDULED` to `COMPLETED` with the server-computed `+₱350.00` vaccination surcharge (`VACCINE_ADMIN_SURCHARGE`) **if and only if** a matching `VaccinationRecord` is inserted for that pet in the same transaction.
- **Server-Owned Pricing & Guards:** Both `bookAppointment` and `completeVisitWithVaccination` ignore client-supplied prices or statuses. `bookAppointment` locks the `Veterinarian` row via `veterinarianRepository.findByIdForUpdate` (`PESSIMISTIC_WRITE`), checks exact-slot collision and `MAX_DAILY_SCHEDULED_PER_VET = 5`, and computes base fee (`₱500`–`₱700`) + optional urgent surcharge (`+₱250.00`).
- **Transaction Boundary & Rollback:** `completeVisitWithVaccination` runs inside `@Transactional` (called through Spring's AOP proxy from `AppointmentController`):
  1. Acquires `SELECT ... FOR UPDATE` on `appointment` (`findByIdForUpdate`) and verifies `status == "SCHEDULED"`.
  2. **Write 1:** Conditional update `markCompletedWithSurcharge` (`UPDATE appointment SET status = 'COMPLETED', consultation_fee = consultation_fee + :surcharge WHERE id = :id AND status = 'SCHEDULED'`), asserting `changedRows == 1`.
  3. **Write 2:** `vaccinationRecordRepository.saveAndFlush(record)`.
  - If Write 2 fails after Write 1 already ran (e.g., duplicate `(pet_id, vaccine_name, vaccination_date)` violating `uk_pet_vaccine_date`), `DataIntegrityViolationException` propagates uncaught out of the `@Transactional` proxy and MySQL rolls back Write 1 completely (`appointment` remains `SCHEDULED` at its original fee).
- **Concurrency Control:** Pessimistic locking (`FOR UPDATE`) plus the conditional `WHERE status = 'SCHEDULED'` guard prevents two concurrent managers from double-completing and double-charging the same appointment or exceeding daily veterinarian capacity.

---

## 4. Testing, Debugging & Release Rationale

### 4.1 4-Layer Test Strategy & Limitations
1. **Service Unit Tests (`Week16ServiceUnitTest`, Mockito):** Verify slot collision, daily capacity, server fee calculation, duplicate microchip guard, delete protection, and workload delegation in milliseconds without DB overhead. *Limitation:* Mocked repositories cannot prove SQL syntax, MySQL constraints, or real rollback.
2. **Controller / API + Security Filter-Chain Tests (`Week16ApiSecurityTest`, `Week15SecurityIntegrationTest`, `Week17ReleaseVerificationTest`):** Exercise `MockMvc` with `springSecurity()`, validating `401` anonymous denial, `403` role/ownership checks *with* valid `X-CSRF-TOKEN`, `400` DTO field errors, `404`/`409` JSON mapping, and `/api/health`. *Limitation:* Mock servlet dispatcher does not test browser DOM events or viewport layout.
3. **Real MySQL Transaction Boundary Tests (`Week16MysqlTransactionBoundaryTest`, `Week14CrudAndTransactionTest`):** Run **without** `@Transactional` on the test class/methods so `AppointmentService` crosses the real Spring AOP boundary against MySQL (`vetclinic_test`), and verify post-commit/post-rollback rows using `JdbcTemplate` inside `TransactionTemplate(PROPAGATION_REQUIRES_NEW)` to avoid the `@Transactional`-test false-positive trap and Hibernate L1 cache illusions.
4. **Live Browser & Packaged JAR UAT:** Verify end-to-end Vanilla JS workflows, session persistence across reload/restart, confirmation modals, `375px` responsive layout, and keyboard tab navigation.

### 4.2 Concrete Root-Cause Defect Diagnoses
1. **Whitespace-Padded DTO Bypass & Shared `PUT`/`PATCH` DTO (`DEF-1`):** `POST /api/pets` with `"  A  "` passed `@Size(min=3)` (`5` chars untrimmed), got trimmed to `"A"` by `PetService`, and hit MySQL `chk_pet_microchip` (`409`) instead of `400`; `PUT /api/pets/{id}` shared nullable `UpdatePetRequest`. Fixed via dedicated `PutPetRequest`, trimmed-length `@Pattern` constraints, `PetService.requireMinTrimmedLength`, and explicit `chk_` mapping in `GlobalExceptionHandler`.
2. **Stale Submit Button Label & Cancel Detail Sync (`DEF-3`):** In `app.js`, `handlePetFormSubmit`'s `finally` block restored `originalLabel` (`"Save Changes (PUT)"`) after `resetPetFormToCreateMode(false)` already cleared `state.editingPetId`, and `handleCancelAppointment` omitted `loadPetDetail(updated.petId)`. Fixed directly in `app.js`.
3. **Packaged JAR Secret Leakage & Port-Specific `config.js` (Week 17 Rehearsal):** `target/classes` previously bundled gitignored `application-local.properties` into the executable JAR (overriding external `DB_URL` targets and leaking local settings), while `config.js` hardcoded port `8080`. Fixed by excluding `application-local.properties` and `.env*` in `pom.xml` (`maven-jar-plugin`) and updating `config.js` to resolve `API_BASE = ""` on any Spring Boot HTTP/HTTPS origin.

---

## 5. Individual Contribution, Tradeoffs & Known Limitations

- **Individual Contribution:** Solo full-stack author (Geoff Benedict P. Cariño) responsible for the relational schema, SQL views, privilege model, Spring Boot controllers/DTOs/services/repositories, Spring Security + CSRF configuration, Vanilla JS UI, JUnit/MySQL test suites, packaged JAR release setup, and walkthrough documentation.
- **Architecture & Deployment Tradeoffs:**
  - Serving `src/main/resources/static/` from Spring Boot eliminates cross-origin `SameSite=Lax` cookie friction and simplifies CSRF token bootstrapping, at the cost of coupling static deployment to the Spring Boot JAR rather than a separate CDN.
  - Using real MySQL (`vetclinic_test`) instead of H2-only tests makes the test suite depend on a running local MySQL instance, but catches real InnoDB `FOR UPDATE`, `CHECK`, `UNIQUE`, and `FK` behavior that H2 masks.
- **Known Limitations:**
  - Public cloud hosting was not provisioned (rehearsed via clean local packaged JAR execution with `--spring.profiles.active=release` on ports `8080` and `8081`); production TLS deployment requires placing a reverse proxy in front of Tomcat with `SESSION_COOKIE_SECURE=true` and `FORWARD_HEADERS_STRATEGY=native`.
  - Consultation fees are clinic billing records stored in MySQL (`DECIMAL(10,2)`) without an external payment gateway.
  - Clinic user accounts are provisioned locally by an administrator (`ClinicUserSeeder` opt-in or SQL insert) rather than self-service registration.
