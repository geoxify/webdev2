# WEBDEV2 Week 13 — F1: Connect the Vanilla JS Frontend (Lecture)

**Course:** Web Development 2 (WEBDEV2)  
**Milestone:** F1 — Connected Foundation (Week 13)  
**Student:** Geoff Benedict P. Cariño (`2511028`)  
**Repository & Branch:** [`https://github.com/geoxify/webdev2/tree/week13`](https://github.com/geoxify/webdev2/tree/week13)  
**Shared Database Folder:** [`infoman1/week13/`](https://github.com/geoxify/infoman1/tree/main/week13)

---

## 1. Baseline Audit & Architecture Responsibility Split

### 1.1 Honest Week 11 → Week 13 Baseline Audit

| Area | Week 11 Status | Week 13 Repair / Addition |
|---|---|---|
| **Pet REST API (`/api/pets`)** | **Working** (`PetController`, `PetService`, `PetDTO`, `GlobalExceptionHandler`, pagination/sorting/filtering; 46 tests passing). | Preserved 100% of Week 11 endpoints, DTO shapes, and validation behavior. |
| **Related Resource Read APIs** | **Missing** — only `PetController` and `EnrollmentController` existed; no browser-facing endpoints existed for `Owner`, `Veterinarian`, `Appointment`, or `VaccinationRecord`. | Added DTO-backed read endpoints: `OwnerController` (`/api/owners`, `/api/owners/{id}`), `VeterinarianController` (`/api/veterinarians`), `AppointmentController` (`/api/appointments`, `/api/appointments/{id}`, `/api/appointments/pet/{petId}`), and `GET /api/pets/{id}/vaccinations`. |
| **Database Alignment (`vetclinic_db`)** | **Incomplete** — `webdev2_week9` held mixed lab tables (`app_users`, `students`) and 6 pets with `age = NULL`, `owner_id = NULL`, and Hibernate `ddl-auto=update`. | Pointed runtime `application.properties` to dedicated `vetclinic_db` owned by `infoman1/week13/schema.sql`, set `ddl-auto=none`, aligned `Pet`/`Appointment` columns, and gated legacy `UserLifecycleRunner` (`@ConditionalOnProperty`). |
| **Vanilla JS Frontend** | **Missing** — only Thymeleaf templates for the Prelim Task Tracker existed (`TaskController` redirected `/` to `/tasks`). | Built standalone vanilla HTML/CSS/JS frontend in `src/main/resources/static/` (`index.html`, `styles.css`, `app.js`, `config.js`) and removed `@GetMapping("/")` from `TaskController` so `/` serves the Veterinary Clinic portal. |
| **CORS Policy** | **Working for `:3000` only** (`WebConfig.java`). | Externalized `app.cors.allowed-origins` defaulting to `http://localhost:3000,http://localhost:5500` so decoupled static HTTP servers also work safely. |

### 1.2 Architecture & Data-Flow Diagram

```mermaid
flowchart LR
    Browser["Browser (Vanilla HTML/CSS/JS)\nindex.html + config.js + app.js\nOwns DOM rendering, UI states, user events"]
    Controller["Spring Boot @RestController\nPetController, OwnerController,\nAppointmentController, VeterinarianController"]
    Service["@Service (@Transactional readOnly)\nMaps Entities -> DTOs inside boundary\nEnforces business rules & validation"]
    Repo["Spring Data JPA Repositories\nJOIN FETCH / @EntityGraph / Pageable"]
    DB[("MySQL 26.7.0 (vetclinic_db)\nowner, pet, veterinarian,\nappointment, vaccination_record\nOwns persistence & CHECK/FK/UNIQUE rules")]

    Browser -- "HTTP GET/JSON (fetch)\nNo DB credentials" --> Controller
    Controller --> Service
    Service --> Repo
    Repo -- "JDBC (mysql-connector-j)" --> DB
    DB -- "Result rows" --> Repo
    Repo --> Service
    Service -- "PetDTO / Page<PetDTO> / ErrorResponse" --> Controller
    Controller -- "JSON + HTTP status" --> Browser
```

- **Browser (`src/main/resources/static/`):** Owns DOM rendering, pagination/filter state, explicit loading/empty/404/error states, and safe `textContent` updates. Never connects directly to MySQL or holds DB passwords.
- **Spring Boot Backend:** Owns validation, exception translation (`GlobalExceptionHandler` → `ErrorResponse`), transaction boundaries, and Entity-to-DTO mapping.
- **MySQL (`vetclinic_db`):** Owns durable relational storage, `PRIMARY KEY`, `FOREIGN KEY`, `UNIQUE`, `NOT NULL`, and `CHECK` constraints, plus reporting views (`infoman1/week13/views.sql`).

---

## 2. Endpoint Contract Table & DTO Boundaries

### 2.1 REST Endpoint Contracts

| Method & Path | Query / Path Parameters | Success Status & Shape | Error Status & Shape (`ErrorResponse`) |
|---|---|---|---|
| `GET /api/pets` | `page` (0), `size` (20, max 100), `sort` (`id` or `field,dir`), `direction` (`asc`/`desc`), `species` (optional) | `200 OK` — Spring `Page<PetDTO>` with `content: PetDTO[]`, `totalElements`, `totalPages`, `size`, `number`, `first`, `last`, `empty` (empty filter returns `200 OK` with `content: []`) | `400 Bad Request` (`{ status, message, timestamp, errors }`) for invalid sort/direction |
| `GET /api/pets/{id}` | Path: `id` (`long`) | `200 OK` — `PetDTO` (`id`, `microchipNumber`, `name`, `species`, `breed`, `age`, `ownerId`) | `404 Not Found` (`"Pet with ID {id} was not found."`), `400` on non-numeric ID |
| `GET /api/pets/{id}/vaccinations` | Path: `id` (`long`) | `200 OK` — `VaccinationRecordDTO[]` (`id`, `vaccineName`, `vaccinationDate`, `petId`) | `404 Not Found` if pet `id` does not exist |
| `GET /api/pets/species-list` | None | `200 OK` — `String[]` (distinct species) | `500` on unexpected error |
| `GET /api/owners` | None | `200 OK` — `OwnerDTO[]` (`id`, `firstName`, `lastName`, `phoneNumber`, `petCount`) | `500` on unexpected error |
| `GET /api/owners/{id}` | Path: `id` (`long`) | `200 OK` — `OwnerDetailDTO` (`id`, `firstName`, `lastName`, `phoneNumber`, `pets: PetDTO[]`) | `404 Not Found` (`"Owner with ID {id} was not found."`) |
| `GET /api/veterinarians` | None | `200 OK` — `VeterinarianDTO[]` (`id`, `firstName`, `lastName`, `specialization`, `licenseNumber`) | `500` on unexpected error |
| `GET /api/appointments` | None | `200 OK` — `AppointmentDTO[]` (includes `consultationFee`, `petName`, `ownerName`, `veterinarianName`, `specialization`, `status`) | `500` on unexpected error |
| `GET /api/appointments/{id}` | Path: `id` (`long`) | `200 OK` — `AppointmentDTO` | `404 Not Found` (`"Appointment with ID {id} was not found."`) |
| `GET /api/appointments/pet/{petId}` | Path: `petId` (`long`) | `200 OK` — `AppointmentDTO[]` ordered newest first | `404 Not Found` if pet `petId` does not exist |

### 2.2 DTO Boundaries & Lazy Loading Prevention
1. **No JPA `@Entity` in any `@RestController`:** Every endpoint accepts and returns immutable records/DTOs (`PetDTO`, `OwnerDTO`, `OwnerDetailDTO`, `VeterinarianDTO`, `AppointmentDTO`, `VaccinationRecordDTO`, `ErrorResponse`). `PetRestApiMilestone3Test.testDtoLayerAuditNoEntitiesInRestControllers()` scans every `@RestController` bean via reflection to enforce this contract automatically.
2. **Service-layer transaction mapping:** `OwnerRepository.findWithPetsById` and `findAllByOrderByIdAsc` use `@EntityGraph(attributePaths = "pets")`, and `AppointmentRepository.findAllWithDetails` / `findByPetIdWithDetails` use `JOIN FETCH` inside `@Transactional(readOnly = true)` services (`OwnerService`, `AppointmentService`). As a result, Jackson never serializes uninitialized Hibernate lazy proxies or circular bidirectional references (`Owner <-> Pet <-> Appointment`).
3. **Paged vs. Array Interpretation:** `app.js` explicitly reads `pageData.content` for `GET /api/pets` (checking `Array.isArray(rows)`) while reading top-level arrays for `/api/owners`, `/api/veterinarians`, `/api/appointments`, and `/api/pets/{id}/vaccinations`.

---

## 3. Origins, CORS Policy, and Configuration Security

- **What an Origin Is:** An origin is the exact tuple `scheme + host + port`. Even on the same laptop, `http://localhost:5500` (a standalone static server) and `http://localhost:8080` (Spring Boot) are **different origins**, while `http://localhost:8080/index.html` calling `http://localhost:8080/api/pets` is **same-origin**.
- **Scoped CORS Policy (`WebConfig.java`):** `WebConfig` configures `/api/**` to allow only explicit development origins (`${CORS_ALLOWED_ORIGINS:http://localhost:3000,http://localhost:5500}`) with `GET, POST, PUT, PATCH, DELETE, OPTIONS` and `allowCredentials(true)`. As recorded in [`evidence/states_and_cors.txt`](./evidence/states_and_cors.txt), an `OPTIONS` preflight from `http://localhost:5500` returns `200 OK` with `Access-Control-Allow-Origin: http://localhost:5500`, whereas an unapproved origin (`http://evil.example.com`) is rejected with `403 Invalid CORS request`.
- **Why `mode: "no-cors"` Is Wrong:** Setting `fetch(..., { mode: "no-cors" })` suppresses the CORS error by returning an **opaque response** whose status (`0`) and JSON body cannot be read by JavaScript—making it useless for rendering REST API data.
- **CORS Is Not Authentication:** CORS only instructs compliant browsers which cross-origin JS code may read responses; `curl` or server clients ignore CORS completely. Real authentication and role authorization will be enforced on the backend in Week 15 (F3).
- **No Browser Secrets:** `src/main/resources/static/config.js` contains only the public `API_BASE` (`""` when on port `8080`, `"http://localhost:8080"` when served on another local port). MySQL credentials live strictly on the server via environment variables or gitignored `application-local.properties`.

---

## 4. Network Diagnosis & SQL / API / UI Comparison

### 4.1 Real Network / Integration Diagnoses During Week 13
1. **Expected 404 Network Inspection (`GET /api/pets/999999`):** Entering `999999` in the frontend **Inspect Pet by ID** lookup sent `GET http://localhost:8080/api/pets/999999`. The browser Network log recorded HTTP status **`404`**, `Content-Type: application/json`, and body `{"status":404,"message":"Pet with ID 999999 was not found.",...}` from `GlobalExceptionHandler`. `apiGet()` parsed `payload.message` and displayed `Not found (404): Pet with ID 999999 was not found.` cleanly in `#pet-detail-status` without throwing an unhandled console error.
2. **Root Route Conflict Diagnosed:** Initially, `TaskController.java` mapped `@GetMapping("/")` to `redirect:/tasks`, which intercepted `http://localhost:8080/` away from `src/main/resources/static/index.html`. Removing `@GetMapping("/")` from `TaskController` allowed Spring Boot's static resource handler to serve `index.html` on `/` while preserving `/tasks` routes.

### 4.2 Cross-Layer Comparison for Pet `#1` (`Bantay`)

| Layer | Observed Value (`id = 1`) | Reference |
|---|---|---|
| **MySQL (`vetclinic_db`)** | `id=1`, `microchip_number='MC-2026-001'`, `name='Bantay'`, `species='Dog'`, `breed='Aspin'`, `age=4`, `owner_id=1` (`Carlos Mendoza`), 2 vaccines (`Anti-Rabies`, `5-in-1 DHPP`), 1 appointment (`2026-10-15 09:00:00`, `COMPLETED`, `500.00`, `Dr. Roberto Cruz`) | [`evidence/api_and_sql_comparison.txt`](./evidence/api_and_sql_comparison.txt) |
| **Spring Boot REST JSON** | `GET /api/pets/1` → `{"id":1,"microchipNumber":"MC-2026-001","name":"Bantay","species":"Dog","breed":"Aspin","age":4,"ownerId":1}`; `GET /api/owners/1` → `Carlos Mendoza`; `GET /api/pets/1/vaccinations` → 2 items; `GET /api/appointments/pet/1` → 1 item (`consultationFee: 500.00`) | [`evidence/api_and_sql_comparison.txt`](./evidence/api_and_sql_comparison.txt) |
| **Browser Vanilla JS UI** | **Registered Clinic Pets** row `1 | MC-2026-001 | Bantay | Dog | Aspin | 4`; **Pet Detail Record `#1`** displays `Carlos Mendoza · Phone: 09171234567 (Owner #1)`, `5-in-1 DHPP (2026-06-15)`, `Anti-Rabies (2026-05-10)`, and `2026-10-15 09:00 · COMPLETED · Dr. Roberto Cruz — Annual Health Checkup & Deworming (₱500)` | Verified in headless browser session + [`evidence/browser_schedule_verified.png`](./evidence/browser_schedule_verified.png) |
