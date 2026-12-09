# WEBDEV2 Week 18 — Final Release Setup, Build & Deployment Guide

**Release Branch:** [`finals`](https://github.com/geoxify/webdev2/tree/finals)  
**Artifact Built:** `target/webdev2-0.0.1-SNAPSHOT.jar`  
**Matching Database Bundle:** [`infoman1/week18/release/`](https://github.com/geoxify/infoman1/tree/main/week18/release)

---

## 1. Prerequisites & Verified Tool Versions

| Component | Required Minimum | Verified Release Environment |
|---|---|---|
| Java JDK | Java 17+ | Oracle JDK `24.0.2` (compiled with `--release 17`) |
| Build Tool | Maven Wrapper (`./mvnw` / `.\mvnw.cmd`) | Apache Maven `3.10.0` (bundled wrapper) |
| Database | MySQL Server 8.0.16+ (InnoDB, `CHECK` constraints) | MySQL Community Server `26.7.0` (`Win64 on x86_64`) |
| Framework | Spring Boot `4.1.2` / Spring Security 7 / Hibernate `7.4.13.Final` | Unchanged project version family |

---

## 2. Database Installation & Schema Ownership

The Spring Boot runtime uses `spring.jpa.hibernate.ddl-auto=none`, and `application-release.properties` sets `app.seed.pets.enabled=false` so `PetDataSeeder` never runs or logs startup dumps in release mode (`infoman1/week18/release/seed.sql` owns baseline clinic data). **Do not** grant `CREATE`, `ALTER`, or `DROP` to the runtime MySQL account (`'vetclinic_app'@'localhost'`) in the target release database.

Execute the SQL files from [`infoman1/week18/release/`](https://github.com/geoxify/infoman1/tree/main/week18/release) in strict order as your MySQL schema maintainer (`root@localhost` or equivalent):

1. Create an empty database:
   ```sql
   CREATE DATABASE IF NOT EXISTS vetclinic_db
     CHARACTER SET utf8mb4
     COLLATE utf8mb4_0900_ai_ci;
   ```
2. `release/schema.sql` — creates `owner`, `veterinarian`, `pet`, `appointment`, and `vaccination_record` with all `PK`, `UK`, `FK`, and `CHECK` constraints.
3. `release/auth_schema.sql` — migration `001`, creating `clinic_user` (`BCrypt` hash storage, role `CHECK`, optional `owner_id` FK).
4. `release/seed.sql` — inserts fictional clinic baseline records.
5. `release/views.sql` — creates `v_appointment_schedule`, `v_pet_owner_directory`, and `v_veterinarian_workload` (`SQL SECURITY DEFINER`, portable across maintainer identities).
6. `release/access_control.sql` — substitute `<TARGET_DB>`, `<LOCAL_APP_PASSWORD>`, and `<LOCAL_REPORT_PASSWORD>` outside Git, then execute as maintainer to provision `'vetclinic_app'@'localhost'` (DML-only) and `'vetclinic_report'@'localhost'` (`SELECT` on the 3 views only).

---

## 3. Environment Configuration (Zero Secrets Committed)

`pom.xml` excludes `application-local.properties` and `.env*` from the packaged JAR (`maven-jar-plugin`), ensuring developer credentials are never embedded inside `target/webdev2-0.0.1-SNAPSHOT.jar`. Provide configuration via environment variables (see [`.env.example`](../../.env.example)) or an external `application-local.properties` beside the JAR (see [`application-local.properties.example`](../../src/main/resources/application-local.properties.example)).

| Environment Variable | Default / Placeholder | Purpose |
|---|---|---|
| `SERVER_PORT` | `8080` | HTTP listener port |
| `DB_URL` | `jdbc:mysql://localhost:3306/vetclinic_db` | Target MySQL JDBC URL |
| `DB_USERNAME` | `vetclinic_app` | Restricted DML-only MySQL runtime account |
| `DB_PASSWORD` | `your_mysql_password` | Runtime DB password (supply securely at runtime) |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:8080` (`release` profile) | Comma-separated allowed browser origins (never `*` with credentials) |
| `SESSION_COOKIE_SECURE` | `false` (set `true` under HTTPS) | Marks `JSESSIONID` cookie `Secure` |
| `SESSION_COOKIE_SAME_SITE` | `lax` | `SameSite` policy for `JSESSIONID` |
| `FORWARD_HEADERS_STRATEGY` | `none` (set `native` behind trusted TLS proxy) | Controls `X-Forwarded-*` processing |
| `SEED_DEMO_USERS` | `false` | Set `true` only on first startup to hash initial accounts into `clinic_user` |
| `DEMO_MANAGER_PASSWORD` | *(empty)* | Password hashed via `BCryptPasswordEncoder(12)` for `clinic_manager` |
| `DEMO_READER_PASSWORD` | *(empty)* | Password hashed via `BCryptPasswordEncoder(12)` for `clinic_reader` |
| `DEMO_OWNER_PASSWORD` | *(empty)* | Password hashed via `BCryptPasswordEncoder(12)` for `owner_carlos` |

For the automated test suite (`src/test/resources/application.properties`), supply `TEST_DB_URL` (default `jdbc:mysql://localhost:3306/vetclinic_test?createDatabaseIfNotExist=true`), `TEST_DB_USERNAME`, and `TEST_DB_PASSWORD` (or a local gitignored `application-local.properties`). Note that running `.\mvnw.cmd clean verify` uses `spring.jpa.hibernate.ddl-auto=update` against the **disposable `vetclinic_test` database only** — use a separate privileged test-database account or a scoped `vetclinic_test.*`-only grant for `TEST_DB_USERNAME`, and **never** grant `CREATE`/`ALTER`/`DROP` on `vetclinic_db`.

---

## 4. Clean Build, Secure User Provisioning & Startup

### Step A — Clean Build & Verification

```powershell
.\mvnw.cmd clean verify
```
Produces the executable archive `target/webdev2-0.0.1-SNAPSHOT.jar` after running all automated unit, security, and MySQL integration tests.

### Step B — Initial Local Account Provisioning (One-Time on Fresh DB)

On a brand-new database where `clinic_user` is empty, pass temporary passwords via environment variables with `SEED_DEMO_USERS=true` for the first startup, verify login works, then restart with `SEED_DEMO_USERS=false` and clear the password variables. *(If restoring directly from `infoman1/week18/release/backup_sanitized.sql`, run `DELETE FROM clinic_user;` first so `ClinicUserSeeder` inserts real local BCrypt hashes rather than skipping existing `<SANITIZED_BCRYPT_HASH>` rows.)*

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/vetclinic_db"
$env:DB_USERNAME = "vetclinic_app"
$env:DB_PASSWORD = "<LOCAL_VETCLINIC_APP_PASSWORD>"
$env:SEED_DEMO_USERS = "true"
$env:DEMO_MANAGER_PASSWORD = "<LOCAL_MANAGER_PASSWORD>"
$env:DEMO_READER_PASSWORD = "<LOCAL_READER_PASSWORD>"
$env:DEMO_OWNER_PASSWORD = "<LOCAL_OWNER_PASSWORD>"

java -jar target\webdev2-0.0.1-SNAPSHOT.jar --spring.profiles.active=release
```

### Step C — Standard Packaged Release Startup

```powershell
$env:SERVER_PORT = "8080"
$env:DB_URL = "jdbc:mysql://localhost:3306/vetclinic_db"
$env:DB_USERNAME = "vetclinic_app"
$env:DB_PASSWORD = "<LOCAL_VETCLINIC_APP_PASSWORD>"
$env:SEED_DEMO_USERS = "false"

java -jar target\webdev2-0.0.1-SNAPSHOT.jar --spring.profiles.active=release
```

Open `http://localhost:8080/` in a browser. Because `src/main/resources/static/` is served from the same origin as `/api/**`, `config.js` resolves `API_BASE` to `""` automatically across any Spring Boot port (`8080`, `8081`, or `443` behind TLS).

---

## 5. Reverse Proxy & HTTPS Notes

- Keep MySQL (`3306`) bound to `localhost` / private subnet only; never expose MySQL to public clients.
- When deploying behind a trusted HTTPS reverse proxy (Nginx/Caddy):
  1. Terminate TLS at the proxy and strip untrusted client `X-Forwarded-*` headers before forwarding.
  2. Set `FORWARD_HEADERS_STRATEGY=native`, `SESSION_COOKIE_SECURE=true`, and `CORS_ALLOWED_ORIGINS=https://your-clinic-domain.example`.
  3. Do not set `FORWARD_HEADERS_STRATEGY=native` when the Spring Boot port is exposed directly without a trusted proxy.

---

## 6. Verification & Troubleshooting

- **Liveness / DB Readiness Probe:** `GET http://localhost:8080/api/health` returns `200 OK` `{"status":"UP","database":"UP"}` without exposing secrets. Remember that `/api/health` proves DB reachability only — always verify authenticated login, CRUD, report, and atomic workflow behavior after deployment.
- **Common Issues:**
  - `Access denied for user 'vetclinic_app'@'localhost'`: Confirm `DB_PASSWORD` (and `TEST_DB_PASSWORD` during `mvnw clean verify`) matches the password provisioned via `access_control.sql`.
  - `401` on every call after login in cross-origin setup: Ensure `CORS_ALLOWED_ORIGINS` matches the exact browser origin and `SESSION_COOKIE_SECURE=false` for local plain-HTTP testing.
  - `Table 'vetclinic_db.clinic_user' doesn't exist`: Execute `release/auth_schema.sql` before launching.
