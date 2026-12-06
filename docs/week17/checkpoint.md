# WEBDEV2 Week 17 — F5: Deployment, Documentation & Release (Checkpoint)

**Course:** Web Development 2 (`WEBDEV2`)  
**Milestone:** F5 — Deployment, Documentation and Release (Week 17)  
**Student:** Geoff Benedict P. Cariño (`2511028`)  
**Submitted Branch:** [`https://github.com/geoxify/webdev2/tree/week17`](https://github.com/geoxify/webdev2/tree/week17)  
**Matching INFOMAN1 Release Folder:** [`https://github.com/geoxify/infoman1/tree/main/week17`](https://github.com/geoxify/infoman1/tree/main/week17)  
**Cross-Referenced Restore Report:** [`infoman1/week17/restore_report.md`](https://github.com/geoxify/infoman1/blob/main/week17/restore_report.md)

---

## 1. Release Notes & Verified Environment

- **Build & Artifact:** `.\mvnw.cmd clean verify` → `target/webdev2-0.0.1-SNAPSHOT.jar` (`68/68` JUnit tests passing, `0` skipped, `application-local.properties` excluded from JAR).
- **Versions:** Java `24.0.2` (target `17`), Apache Maven `3.10.0`, Spring Boot `4.1.2`, Spring Security `7`, Hibernate `7.4.13.Final`, MySQL Community Server `26.7.0`.
- **Schema Revision:** `infoman1/week17/release/` (`schema.sql` + `auth_schema.sql` migration `001` + `seed.sql` + `views.sql` + `access_control.sql`).
- **Deployment / Rehearsal Location:** Local packaged JAR rehearsal (`--spring.profiles.active=release`) run from clean working directories with env-var config on `http://localhost:8080/` (`vetclinic_db`) and `http://localhost:8081/` (`vetclinic_restore_check`). *Hosting Blocker Note:* Remote public hosting was not provisioned (no institutional host provided; handbook rules prohibit purchasing hosting for assessment), so full release behavior was verified via clean packaged JAR execution and live browser UAT.

### Changes Since Week 16 (`week16` → `week17`)
1. Added `HealthController` (`GET /api/health`) and permitted it in `SecurityConfig.java` (`200 UP` / `503 DEGRADED`, zero secret exposure).
2. Updated `config.js` for port-agnostic same-origin resolution (`""` on any Spring Boot/proxy HTTP/HTTPS port) and `index.html` header (`F5 Reproducible Release`).
3. Configured `maven-jar-plugin` in `pom.xml` to exclude `application-local.properties` and `.env*` from the packaged JAR; added `application-release.properties`, `.env.example`, and `FORWARD_HEADERS_STRATEGY` / `SESSION_COOKIE_SAME_SITE` properties.
4. Added `Week17ReleaseVerificationTest` (3 release readiness tests), updated `API.md` & `api_tests.json`, and authored `docs/week17/` (`setup.md`, `user_guide.md`, `uat.md`, `lecture.md`, `checkpoint.md`, `evidence/`).

---

## 2. Known Limitations

- **External Hosting:** Rehearsed locally as an executable JAR (`8080` & `8081`); public HTTPS deployment requires placing a TLS reverse proxy in front of Tomcat and setting `SESSION_COOKIE_SECURE=true` and `FORWARD_HEADERS_STRATEGY=native`.
- **Simulated Payments & Admin-Only User Provisioning:** Consultation fees are clinic fee records in MySQL (no external payment gateway); user accounts are provisioned locally rather than via public self-registration.

---

## 3. Draft Week 18 Final Recording Outline

| Chapter | Target Time | Topics & Exact Test Data |
|---|---|---|
| **1. Architecture & Clean Setup** | 0:00–1:30 | `week17`/`finals` repo structure, `infoman1/week17/release/` execution order, `application-release.properties`, `GET /api/health` |
| **2. Database Schema, Views & Least Privilege** | 1:30–3:30 | 5 domain tables + `clinic_user`, `CHECK`/`FK`/`UK` constraints, `vetclinic_app` DML-only (`ERROR 1142` DDL denial), `vetclinic_report` view-only access |
| **3. Security & Role Boundaries** | 3:30–5:00 | Sign In gate (`401` anonymous), `clinic_reader` (read-only + `Clinic Reports`), `owner_carlos` (owner-scoped pets, `403` reports), `clinic_manager` |
| **4. Browser CRUD & Delete Policy** | 5:00–6:30 | Create `MochiDemo` (`MC-W18-DEMO-01`), edit (`PUT`), quick `PATCH` age, `409` delete protection vs `204` clean delete on `TempDemo` |
| **5. Atomic 2-Table Workflow & Reports** | 6:30–8:00 | Book urgent visit (`₱750`), trigger duplicate-vaccine `409` rollback, complete valid visit (`₱1100`), verify `Clinic Reports` (`v_veterinarian_workload`) |
| **6. Backup, Restore & Restart Persistence** | 8:00–9:30 | Show `vetclinic_restore_check` verification, packaged JAR `--spring.profiles.active=release` on restored DB, and restart persistence |
