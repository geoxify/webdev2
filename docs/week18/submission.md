# WEBDEV2 Week 18 — Final Examination Submission (`submission.md`)

**Course:** Web Development 2 (`WEBDEV2`)  
**Assessment:** Week 18 Final Examination — Full-Stack Release and Walkthrough  
**Student:** Geoff Benedict P. Cariño (`2511028`) — Individual Submission  
**WEBDEV2 Repository:** [`https://github.com/geoxify/webdev2`](https://github.com/geoxify/webdev2)  
**Final Branch (`finals`):** [`https://github.com/geoxify/webdev2/tree/finals`](https://github.com/geoxify/webdev2/tree/finals)  
**Application Root Path:** `/` (Spring Boot + Maven wrapper + `src/main/resources/static/` Vanilla JS portal)  
**Linked INFOMAN1 Final Folder:** [`https://github.com/geoxify/infoman1/tree/main/week18`](https://github.com/geoxify/infoman1/tree/main/week18)

---

## 1. Unlisted YouTube Walkthrough & Combined Timestamp Index

- **Unlisted YouTube Video URL:** [https://youtu.be/ZN1kw8q1MbE](https://youtu.be/ZN1kw8q1MbE)  
- **Recording Scope:** Combined narrated screen walkthrough covering both **WEBDEV2 (`finals`)** and **INFOMAN1 (`week18/`)**, with signed-out/incognito playback verified before submission.

| Chapter | Target Timestamp | Course Focus | Demonstrated Content & Evidence |
|---|---|---|---|
| **1. Identity, Topology & Clean Setup** | `00:00 – 01:30` | WEBDEV2 + INFOMAN1 | Problem scope, solo authorship, `webdev2` `finals` branch + `infoman1/week18/release/` order, `application-release.properties`, `GET /api/health` |
| **2. Relational Design, ERD & Normalization** | `01:30 – 03:00` | INFOMAN1 | 5 domain tables + `clinic_user`, PK/FK cardinalities, functional dependency (`owner.id -> ...`, `(pet_id, veterinarian_id, appointment_date)`), 3NF anomaly prevention, `ON DELETE RESTRICT` vs `CASCADE` |
| **3. Full-Stack Architecture & Code Trace** | `03:00 – 04:30` | WEBDEV2 | Trace request across `app.js` (`config.js`) → `PetController` / DTOs → `PetService` (`@Transactional`) → `PetRepository` / MySQL → `GlobalExceptionHandler` (`ErrorResponse`) |
| **4. Authenticated Browser CRUD & Delete Policy** | `04:30 – 06:30` | WEBDEV2 + INFOMAN1 | Sign in (`clinic_manager`), Pets filter/sort/pagination, Create `MochiDemo` (`MC-W18-DEMO-01`), Edit (`PUT`), Quick `PATCH` age, Owners CRUD, reload + MySQL persistence proof, `409` delete protection vs `204` clean delete on `TempDemo` |
| **5. Security, Roles, CSRF & MySQL Least Privilege** | `06:30 – 08:30` | WEBDEV2 + INFOMAN1 | `401` anonymous API check, missing-CSRF `403` vs valid-CSRF check, `clinic_reader` (`403` write + `Clinic Reports`), `owner_carlos` (scoped pets + `403` reports), `logout` invalidation; `vetclinic_app` (`ERROR 1142` DDL denial on `vetclinic_priv_test`) & `vetclinic_report` (`SELECT` view-only, denied base-table read/update, `REVOKE`/restore) |
| **6. Joined SQL View & Atomic Workflow / Savepoints** | `08:30 – 10:45` | INFOMAN1 + WEBDEV2 | `v_veterinarian_workload` definition + live base-table update reflection + `Clinic Reports` match; Book urgent visit (`+₱250`), force duplicate-vaccine `409` post-write rollback (`SCHEDULED` unchanged), complete valid visit (`COMPLETED` `+₱350`), concurrency locking (`FOR UPDATE`), and `transactions_and_savepoint.sql` (`SAVEPOINT` partial vs full `ROLLBACK`) |
| **7. Tests, Defect Diagnosis, Backup/Restore & Defense** | `10:45 – 12:30` | WEBDEV2 + INFOMAN1 | `.\mvnw.cmd clean verify` test results (`68` tests), `DEF-1`/`DEF-3`/Week 17 JAR diagnosis, `vetclinic_restore_check` row counts & packaged JAR startup on restored DB, individual technical defense & known limitations |

---

## 2. Deliverables Index (`finals` Branch)

| Deliverable | File Path |
|---|---|
| Setup & Deployment Guide | [`docs/week18/setup.md`](./setup.md) |
| User & Role Guide | [`docs/week18/user_guide.md`](./user_guide.md) |
| REST API Reference & Collection | [`API.md`](../../API.md) \| [`api_tests.json`](../../api_tests.json) |
| Final Lecture Technical Defense | [`docs/week18/lecture.md`](./lecture.md) |
| Final Test Report & Evidence | [`docs/week18/test_report.md`](./test_report.md) \| [`docs/week18/evidence/`](./evidence/) |
| Release-Readiness Audit (Ongoing Assessment 6) | [`docs/week18/readiness.md`](./readiness.md) |
| Combined Walkthrough Script | [`docs/week18/walkthrough_script.md`](./walkthrough_script.md) |
| Sanitized Config Examples (No Secrets) | [`.env.example`](../../.env.example) \| [`application-release.properties`](../../src/main/resources/application-release.properties) \| [`application-local.properties.example`](../../src/main/resources/application-local.properties.example) |

---

## 3. Contributor Declaration & Known Limitations

- **Contributors:** Geoff Benedict P. Cariño (`2511028`, `geoxify`) — solo developer; 100% of schema, backend, frontend, test, and documentation work authored individually.
- **Known Limitations:**
  - **Local Packaged Release Rehearsal:** Verified via clean packaged JAR execution (`--spring.profiles.active=release`) on local ports `8080` and `8081` rather than a paid public cloud host; external TLS deployment requires a reverse proxy setting `SESSION_COOKIE_SECURE=true` and `FORWARD_HEADERS_STRATEGY=native`.
  - **Simulated Clinic Billing & Admin-Provisioned Accounts:** Consultation fees are clinic billing records in MySQL (no external payment gateway); accounts in `clinic_user` are provisioned locally by an administrator rather than public self-registration.
