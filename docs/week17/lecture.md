# WEBDEV2 Week 17 — F5: Deployment Topology, Configuration & Release Reasoning (`lecture.md`)

## 1. Deployment Topology & Origin/TLS/Session Choices

The Week 17 release packages the Spring Boot API (`webdev2-0.0.1-SNAPSHOT.jar`) and the vanilla HTML/CSS/JavaScript frontend (`src/main/resources/static/`) into a single same-origin HTTP service:

```text
Browser Client (http://localhost:8080 or https://<clinic-host>)
   │  GET /index.html, /styles.css, /app.js, /config.js (same origin)
   │  API calls via relative "" base (JSESSIONID HttpOnly + X-CSRF-TOKEN)
   ▼
Spring Boot Embedded Tomcat (port ${SERVER_PORT:8080})
   │  --spring.profiles.active=release
   │  HikariCP pool -> 'vetclinic_app'@'localhost' (DML-only)
   ▼
MySQL 26.7.0 (127.0.0.1:3306 / private subnet — never publicly exposed)
```

- **Why Same-Origin Serving Fits Session + CSRF Auth:** Serving the vanilla static assets directly from Spring Boot eliminates cross-origin third-party cookie rejections (`SameSite=Lax`), avoids maintaining a broad CORS policy in production, and prevents the frontend's API base from breaking across ports (`config.js` resolves `API_BASE` to `""` on any HTTP/HTTPS Spring Boot port, falling back to `http://localhost:8080` only on standalone dev ports `3000`/`5500`/`5173`).
- **HTTPS, Cookies & Forwarded Headers:** In plain-HTTP local verification, `SESSION_COOKIE_SECURE=false` allows `JSESSIONID` transmission while keeping `HttpOnly=true` and `SameSite=Lax`. In public TLS deployment behind a reverse proxy, the maintainer sets `SESSION_COOKIE_SECURE=true`, `CORS_ALLOWED_ORIGINS=https://<exact-origin>`, and `FORWARD_HEADERS_STRATEGY=native` *only* when the proxy strips untrusted client `X-Forwarded-*` headers (`FORWARD_HEADERS_STRATEGY=none` by default prevents spoofing).

---

## 2. Configuration & Database Release Strategy

- **Secret Separation & Packaging Hygiene:** `pom.xml` configures `maven-jar-plugin` to exclude `application-local.properties` and `.env*` from `target/webdev2-0.0.1-SNAPSHOT.jar`. Runtime credentials and URLs enter strictly through environment variables (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`) or an external `./config/application-local.properties` beside the JAR.
- **Schema Ownership & Least Privilege:** `application-release.properties` enforces `spring.jpa.hibernate.ddl-auto=none`, `spring.jpa.show-sql=false`, and `SEED_DEMO_USERS=false`. Schema DDL, `CHECK` constraints, `clinic_user`, and SQL views belong exclusively to [`infoman1/week17/release/`](https://github.com/geoxify/infoman1/tree/main/week17/release), installed by the maintainer prior to startup; `vetclinic_app@localhost` receives only `SELECT, INSERT, UPDATE, DELETE`.
- **Health Probe vs. Functional Proof:** `GET /api/health` (`HealthController`) executes `SELECT 1` and returns only `{"status":"UP","database":"UP"}` (or `503` `DEGRADED`) with zero JDBC URLs or credentials. It serves solely as a startup/readiness check — real release confidence still requires authenticated CRUD, report, and transaction UAT.

---

## 3. UAT & Rehearsal Finding Analysis

During Week 17's clean-package rehearsal, inspecting `target/classes` revealed two deployment bugs that would have broken external or restore-target runs:
1. **Local Secrets & Config Override in Packaged JAR:** Because `src/main/resources/application-local.properties` was gitignored but not excluded from Maven packaging, `target/webdev2-0.0.1-SNAPSHOT.jar` embedded `application-local.properties` inside `BOOT-INF/classes/`. Running the JAR against a different database (`vetclinic_restore_check`) via `DB_URL` or shipping the JAR to another machine would either leak local passwords or override profile defaults (`app.seed.users.enabled=true`). Excluding `application-local.properties` in `pom.xml` resolved this cleanly.
2. **Hardcoded Port `8080` in `config.js`:** `config.js` previously checked `window.location.port === "8080"`, causing a packaged JAR started on `SERVER_PORT=8081` (or behind port `443`) to send API requests to `http://localhost:8080`. Updating `config.js` to treat all HTTP/HTTPS origins except explicit static dev ports (`3000`, `5500`, `5173`) as same-origin fixed multi-port and reverse-proxy portability.

---

## 4. Recovery & Hosting Limitations

- **Local Packaged Rehearsal Scope:** Institutional/network constraints and the handbook rule against purchasing hosting mean deployment was rehearsed via a clean local packaged JAR (`--spring.profiles.active=release`) from a separate empty working directory against both `vetclinic_db` (`8080`) and restored `vetclinic_restore_check` (`8081`), rather than a paid cloud host.
- **Recovery Strategy:** Database recovery relies on the verified backup/restore procedure in [`infoman1/week17/restore_report.md`](https://github.com/geoxify/infoman1/blob/main/week17/restore_report.md), noting that single-DB dumps do not restore MySQL user grants (which must be re-applied from `access_control.sql`).
