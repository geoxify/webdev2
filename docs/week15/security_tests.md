# WEBDEV2 Week 15 — Security & Authorization Test Matrix

**Branch:** `week15`  
**Automated Test Suite:** `Week15SecurityIntegrationTest` + full Maven suite (`./mvnw.cmd test`)  
**Live Server & MySQL Database:** `http://localhost:8080` → `vetclinic_db` (via restricted `'vetclinic_app'@'localhost'`)  
**Evidence Logs & Screenshot:**
- [`evidence/security_matrix_live.txt`](./evidence/security_matrix_live.txt)
- [`evidence/browser_f3_manager.png`](./evidence/browser_f3_manager.png)

> **Redaction Note:** No real passwords, session cookies (`JSESSIONID`), full CSRF tokens, or complete BCrypt strings appear in committed evidence or documentation.

---

## Executed Security Test Cases (All 8 Required Scenarios + Ownership Isolation)

| Case | Scenario | Identity / Role | CSRF & Session Context | Request | Expected Status | Actual HTTP, UI & MySQL Outcome |
|---|---|---|---|---|---|---|
| **SEC-1** | Anonymous protected read denied | Anonymous (unauthenticated) | No session cookie | `GET /api/pets` & `GET /api/auth/me` | `401 Unauthorized` (JSON, no HTML redirect) | **HTTP `401`** `application/json` (`"Authentication required. Please sign in to continue."`); browser shows **Clinic Portal Sign In** card |
| **SEC-2** | Valid login succeeds | `clinic_reader` (`ROLE_READER`) & `clinic_manager` (`ROLE_MANAGER`) | Fresh session + valid `X-CSRF-TOKEN` from `GET /api/auth/csrf` | `POST /api/auth/login` with valid local password | `200 OK` (no `passwordHash`) | **HTTP `200`** returning `{ id, username, displayName, role, ownerId }`; BCrypt prefix `$2a$12$` (len `60`) verified in `clinic_user` |
| **SEC-3** | Invalid password denied | `clinic_manager` (wrong password) | Fresh session + valid `X-CSRF-TOKEN` | `POST /api/auth/login` (`"WrongPassword!99"`) | `401 Unauthorized` | **HTTP `401`** (`"Invalid username or password."`); no authenticated session established |
| **SEC-4** | Permitted role reads | `clinic_reader` (`ROLE_READER`) | Authenticated `JSESSIONID` | `GET /api/pets?page=0&size=5` & `GET /api/reports/workload` | `200 OK` | **HTTP `200`** on both; browser displayed 5 pets and 3 veterinarian workload rows with write forms hidden |
| **SEC-5** | Read-only role cannot mutate | `clinic_reader` (`ROLE_READER`) | Authenticated `JSESSIONID` + **valid** `X-CSRF-TOKEN` | `POST /api/pets` (`MC-RDR-DENY`) & `DELETE /api/pets/{id}` | `403 Forbidden`; DB unchanged | **HTTP `403`** (`"Access denied: your account does not have permission..."`); MySQL `SELECT COUNT(*) FROM pet` stayed `6` before & after |
| **SEC-6** | Authorized manager can mutate | `clinic_manager` (`ROLE_MANAGER`) | Authenticated `JSESSIONID` + **valid** `X-CSRF-TOKEN` | `POST /api/pets` (`MC-F3-LIVE-01`), `PATCH /api/pets/{id}`, `DELETE /api/pets/{id}` | `201 Created`, `200 OK`, `204 No Content` | **HTTP `201`** (Pet `#10` verified in MySQL `pet`), **HTTP `200`** (`age: 3`), **HTTP `204`** delete; browser verified `ROLE_MANAGER` controls |
| **SEC-7** | Missing/invalid CSRF mutation denied | `clinic_manager` (`ROLE_MANAGER`) | Authenticated `JSESSIONID`, **missing** or **forged** `X-CSRF-TOKEN` | `POST /api/pets` (`MC-NOCSRF-1`) without `X-CSRF-TOKEN` | `403 Forbidden`; DB unchanged | **HTTP `403`** (`"Invalid or missing CSRF token. Refresh your session security token and retry."`); MySQL `pet` count stayed `6` |
| **SEC-8** | Logout makes protected requests fail again | `clinic_manager` → invalidated | Authenticated `JSESSIONID` + valid `X-CSRF-TOKEN` | `POST /api/auth/logout`, then `GET /api/pets` reusing same session | `200 OK` logout, then `401 Unauthorized` | **HTTP `200`** (`"Signed out successfully."`), then **HTTP `401`** on `GET /api/pets`; browser returned cleanly to Sign-In card |
| **SEC-9** | Object ownership & JSON tampering denial | `owner_carlos` (`ROLE_OWNER`, `ownerId=1`) | Authenticated `JSESSIONID` + valid `X-CSRF-TOKEN` | `GET /api/owners/1` (own), `GET /api/owners/2` (other), `PATCH /api/pets/1` with `{"ownerId": 2}` | `200` own, `403` other & forged `ownerId` | **HTTP `200`** on own owner `#1`; **HTTP `403`** on owner `#2`, pet `#2`, `/api/reports/workload`, and forged `ownerId=2` (DB `owner_id` stayed `1`) |
