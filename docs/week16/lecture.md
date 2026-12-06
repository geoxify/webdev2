# WEBDEV2 Week 16 — F4: Tested Feature-Complete Application (Lecture)

**Course:** Web Development 2 (`WEBDEV2`)  
**Milestone:** F4 — Tested Feature-Complete Application (Week 16)  
**Student:** Geoff Benedict P. Cariño (`2511028`)  
**Repository & Branch:** [`https://github.com/geoxify/webdev2/tree/week16`](https://github.com/geoxify/webdev2/tree/week16)  
**Shared INFOMAN1 Folder:** [`infoman1/week16/`](https://github.com/geoxify/infoman1/tree/main/week16)

---

## 1. Test Strategy, Layer Choices & Limitations

Each layer of our test pyramid answers a distinct engineering question and has concrete blind spots that lower or higher layers must cover:

| Layer | Test Suite (`src/test/java/...`) | What It Proves | Key Limitation |
|---|---|---|---|
| **Isolated Service Unit Tests** | `Week16ServiceUnitTest` (6 Mockito tests) | Business rules in `AppointmentService`, `PetService`, and `ReportService` (duplicate-slot guard, daily vet capacity `<= 5`, server fee + urgent surcharge calculation, microchip uniqueness check, appointment-history delete block) run fast in milliseconds with zero DB/Spring boot overhead. | Mocked repositories **cannot** prove SQL syntax, JPA mappings, MySQL `CHECK`/`UNIQUE`/`FK` constraints, or real database transaction rollback. |
| **Controller / API + Security Filter-Chain Tests** | `Week16ApiSecurityTest` (5 MockMvc + `springSecurity()` tests), `Week15SecurityIntegrationTest` | Full Spring Security filter chain (`RestAuthenticationEntryPoint` `401`, `HttpSessionCsrfTokenRepository` CSRF checks, `@PreAuthorize` role/ownership boundaries `403`, Bean Validation `@Valid` `400` field errors, `404`/`409` JSON mapping). | MockMvc runs inside a mock servlet dispatcher without a real browser DOM, JS event handlers, cookies across reloads, or viewport layout. |
| **Real MySQL Transaction Boundary Tests** | `Week16MysqlTransactionBoundaryTest` (2 tests), `Week14CrudAndTransactionTest` | Commits and post-write rollbacks across `AppointmentService.completeVisitWithVaccination` against real `MySQL 26.7.0` InnoDB (`vetclinic_test`) with real `uk_pet_vaccine_date` and `CHECK` constraints. | Requires a live local `vetclinic_test` MySQL instance; slower than pure Mockito tests. |
| **Live Browser UAT** | Playwright Browser UAT (`UAT-1`..`UAT-9` against `http://localhost:8080` → `vetclinic_db`) | End-to-end Vanilla JS workflows (`app.js`, `index.html`, `styles.css`), session reload persistence, confirmation modals, empty/error banners, `375px` mobile layout, and keyboard tab navigation. | Slower and stateful; complements rather than replaces deterministic JUnit regression tests. |

**Why not H2-only?** H2's in-memory SQL dialect differs from MySQL 26.7 InnoDB locking (`SELECT ... FOR UPDATE`), `CHECK (CHAR_LENGTH(TRIM(...)))`, and `ERROR 1062` / `1452` / `3819` behavior. Using `vetclinic_test` in MySQL proves real constraint and rollback behavior while keeping `vetclinic_db` untouched.

---

## 2. Transaction & Security Test Validity

### 2.1 Avoiding the `@Transactional` Test False-Positive Trap
If a JUnit test method is annotated with `@Transactional`, Spring's test runner starts an **outer** transaction before the test begins and rolls it back after the test ends:
1. When the test calls `appointmentService.completeVisitWithVaccination(...)`, Spring's default `PROPAGATION_REQUIRED` joins the existing test transaction instead of opening/committing/rolling back the service's own production transaction boundary.
2. Assertions reading via the same Hibernate `EntityManager` can read dirty first-level cache state or fail to detect missing `@Transactional` / swallowed exceptions on the service method.

**How `Week16MysqlTransactionBoundaryTest` avoids this false positive:**
- Neither the test class nor its `@Test` methods carry `@Transactional`.
- Invoking `appointmentService.completeVisitWithVaccination(...)` crosses the real Spring AOP `@Transactional` proxy boundary: `MYSQL-TX-1` must genuinely `COMMIT` to MySQL, and `MYSQL-TX-2` must genuinely `ROLLBACK` after `Write 1` (`markCompletedWithSurcharge`) succeeds and `Write 2` hits `uk_pet_vaccine_date`.
- Post-conditions are asserted using `JdbcTemplate` inside an independent `TransactionTemplate` configured with `TransactionDefinition.PROPAGATION_REQUIRES_NEW` (`readOnly = true`), guaranteeing a fresh MySQL read outside Hibernate's L1 cache.

### 2.2 Validating Security Filters & CSRF Context Honestly
In `Week16ApiSecurityTest` and `Week15SecurityIntegrationTest`, `MockMvc` is configured with `.apply(springSecurity())`. Negative role tests (`insufficientRoleWithValidCsrfReturns403`) first perform `GET /api/auth/csrf`, authenticate via `POST /api/auth/login`, fetch the rotated CSRF token, and attach **both** the authenticated `MockHttpSession` and a **valid `X-CSRF-TOKEN` header** before asserting `403 Forbidden`. This ensures a `403` proves actual `ROLE_READER`/`ROLE_OWNER` authorization enforcement rather than an accidental CSRF filter rejection.

---

## 3. Root-Cause Diagnosis Summary

1. **API DTO vs. MySQL `CHECK` Validation Gap (`DEF-1`):**
   - *Reproduction:* `POST /api/pets` with `"microchipNumber": "  A  "` passed `@NotBlank` + `@Size(min=3)` (`5` chars untrimmed), got trimmed to `"A"` in `PetService`, and hit MySQL `chk_pet_microchip` (`ERROR 3819` → `409 Conflict`). Also `PUT /api/pets/{id}` shared the nullable `UpdatePetRequest` with `PATCH`, returning `400` without `fieldErrors` when `species` was omitted.
   - *Fix:* Added dedicated `PutPetRequest` for `PUT /api/pets/{id}`, enforced trimmed-length `@Pattern` constraints across request DTOs (`CreatePetRequest`, `PutPetRequest`, `UpdatePetRequest`, `OwnerUpsertRequest`, `PatchOwnerRequest`, `BookAppointmentRequest`) + `PetService.requireMinTrimmedLength`, and added explicit `chk_` handling in `GlobalExceptionHandler`.
2. **UI State Bug Caught During Browser UAT (`DEF-3`):**
   - *Reproduction:* During `UAT-6`, after saving a `PUT /api/pets/{id}` edit, `resetPetFormToCreateMode(false)` reset the heading to `"Create Mode (POST)"`, but `handlePetFormSubmit`'s `finally` block ran `submitBtn.textContent = originalLabel` (`"Save Changes (PUT)"`) because `isEdit` remained `true`.
   - *Fix:* Simplified `app.js` line 428 to `submitBtn.textContent = state.editingPetId != null ? "Save Changes (PUT)" : "Register Pet"`, and added `loadPetDetail(updated.petId)` refresh inside `handleCancelAppointment`.

---

## 4. Configuration Isolation & Safe Logging Decisions

- **Environment Separation:**
  - `src/main/resources/application.properties` targets `vetclinic_db` as `'vetclinic_app'@'localhost'` with placeholder defaults (`${DB_PASSWORD:your_mysql_password}`), `spring.jpa.hibernate.ddl-auto=none`, and `app.seed.users.enabled=${SEED_DEMO_USERS:false}`.
  - [`src/main/resources/application-local.properties.example`](../../src/main/resources/application-local.properties.example) documents all local override variables without committing real credentials.
  - `src/test/resources/application.properties` isolates automated tests to `vetclinic_test` (`TEST_DB_URL`) and forces `app.seed.users.enabled=false` so local dev seeding never mutates test runs.
- **Safe Error Payloads & Logging:**
  - `GlobalExceptionHandler` logs unhandled exceptions server-side (`log.error("Unhandled exception in REST API", ex)`) while returning only generic JSON messages (`"An unexpected internal server error occurred."`) to HTTP clients — never stack traces, SQL strings, file paths, passwords, or session tokens.
  - `ClinicUser.toString()` omits `passwordHash`, `ClinicUserSeeder` logs only usernames and roles (never raw passwords), and `AuthController` exposes only `{ id, username, displayName, role, ownerId }`.
