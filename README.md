# Paws & Care Veterinary Clinic Management System — WEBDEV2 Final Examination Release

**Course:** Web Development 2 (`WEBDEV2`) & Information Management 1 (`INFOMAN1`)  
**Student:** Geoff Benedict P. Cariño (`2511028`)  
**Repository:** `https://github.com/geoxify/webdev2`  
**Final Branch:** [`finals`](https://github.com/geoxify/webdev2/tree/finals)  
**Shared INFOMAN1 Release Folder:** [`infoman1/week18/`](https://github.com/geoxify/infoman1/tree/main/week18)

---

## 1. Overview & Architecture

**Paws & Care Clinic Directory** is a full-stack Veterinary Clinic Management System built with:
- **Frontend:** Vanilla HTML5, CSS3, and ES6+ JavaScript (`src/main/resources/static/index.html`, `styles.css`, `app.js`, `config.js`) served same-origin by Spring Boot.
- **Backend API & Security:** Java 17 (compiled on JDK 24.0.2), Spring Boot `4.1.2`, Spring Web MVC, Spring Security `7` (server-side `HttpSession`, `BCryptPasswordEncoder(12)`, `HttpSessionCsrfTokenRepository` via `X-CSRF-TOKEN`, `@PreAuthorize` + `ClinicAccessGuard` ownership checks), Jakarta Bean Validation, and `GlobalExceptionHandler` structured JSON errors.
- **Persistence:** Spring Data JPA / Hibernate (`spring.jpa.hibernate.ddl-auto=none`) connected to **MySQL Community Server `26.7.0`** (`vetclinic_db`) via a restricted DML-only runtime account (`'vetclinic_app'@'localhost'`).

### Core Features
1. **Two-Resource Persisted CRUD + Relationship Selection:** Full CRUD for **Pets** (`/api/pets`) and **Owners** (`/api/owners`) with pagination, sorting, species filtering, and owner-pet relationship assignment.
2. **Atomic Multi-Record Business Workflow:** `POST /api/appointments/{id}/complete-visit` atomically transitions a `SCHEDULED` appointment to `COMPLETED` (adding server-computed `+₱350.00` vaccination surcharge) and inserts a `VaccinationRecord` inside one `@Transactional` boundary protected by `SELECT ... FOR UPDATE`, rolling back cleanly on post-write constraint failure (`409 Conflict`).
3. **Appointment Booking & Capacity Rules:** `POST /api/appointments/book` locks the `Veterinarian` row, prevents exact-slot double-booking, enforces `MAX_DAILY_SCHEDULED_PER_VET = 5`, and computes base specialization fees + urgent triage surcharge on the server.
4. **Live Joined Workload Report:** `GET /api/reports/workload` (aligned with MySQL view `v_veterinarian_workload`) displays per-veterinarian appointment counts and billed revenue excluding `CANCELLED` visits.
5. **Role- & Ownership-Enforced Security:** `ROLE_MANAGER`, `ROLE_READER` (read-only + reports), and `ROLE_OWNER` (owner-scoped reads and own-record `PATCH`), enforced on backend endpoints and tested with positive/negative security & CSRF checks.

---

## 2. Final Examination Deliverables (`docs/week18/`)

- **Submission & Video Timestamp Index:** [`docs/week18/submission.md`](docs/week18/submission.md)
- **Final Lecture Technical Defense:** [`docs/week18/lecture.md`](docs/week18/lecture.md)
- **Setup, Configuration & Deployment Guide:** [`docs/week18/setup.md`](docs/week18/setup.md)
- **End-User & Role Guide:** [`docs/week18/user_guide.md`](docs/week18/user_guide.md)
- **Final Test Report & Evidence:** [`docs/week18/test_report.md`](docs/week18/test_report.md) | [`docs/week18/evidence/`](docs/week18/evidence/)
- **Release-Readiness Audit (Ongoing Assessment 6):** [`docs/week18/readiness.md`](docs/week18/readiness.md)
- **Combined Walkthrough Script:** [`docs/week18/walkthrough_script.md`](docs/week18/walkthrough_script.md)
- **REST API Reference & Postman Collection:** [`API.md`](API.md) | [`api_tests.json`](api_tests.json)
- **Safe Config Examples (No Secrets):** [`.env.example`](.env.example) | [`src/main/resources/application-release.properties`](src/main/resources/application-release.properties) | [`src/main/resources/application-local.properties.example`](src/main/resources/application-local.properties.example)

---

## 3. Quick Start (Clean Release)

1. Install the MySQL schema, seed, views, and least-privilege accounts using [`infoman1/week18/release/README_EXECUTION_ORDER.md`](https://github.com/geoxify/infoman1/blob/main/week18/release/README_EXECUTION_ORDER.md).
2. Build and verify the packaged JAR:
   ```powershell
   .\mvnw.cmd clean verify
   ```
3. Run with `--spring.profiles.active=release` and environment variables (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, etc. — see [`docs/week18/setup.md`](docs/week18/setup.md)), then open `http://localhost:8080/`.
