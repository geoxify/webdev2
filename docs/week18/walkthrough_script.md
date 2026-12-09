# Combined Week 18 Final Examination Walkthrough & Natural Teleprompter Script

**Repositories Covered:**
- **WEBDEV2 (`finals`):** `https://github.com/geoxify/webdev2/tree/finals`
- **INFOMAN1 (`week18/`):** `https://github.com/geoxify/infoman1/tree/main/week18`
- **Target Duration:** ~11–13 minutes (natural pace, clear screen zoom, zero rushed jumps)
- **YouTube Visibility:** **Unlisted** (test playback in an Incognito/signed-out window before submitting)

---

## Pre-Recording Setup (Do This BEFORE Hitting Record)

> **Privacy Rule:** Never open `.env.local`, `application-local.properties`, or type passwords in visible terminal commands while recording.

1. **Terminal 1 (Running App — minimize or keep in background after showing startup):**
   ```powershell
   Get-Content webdev2\.env.local | ForEach-Object { if ($_ -match '^([^=]+)=(.*)$') { Set-Item "Env:$($matches[1])" $matches[2] } }
   $env:SEED_DEMO_USERS = "false"
   java -jar webdev2\target\webdev2-0.0.1-SNAPSHOT.jar --spring.profiles.active=release
   ```
2. **Terminal 2 (Demo PowerShell Window — 16pt+ font, pre-load test variables *before* recording):**
   - Load `.env.local` silently into variables (`$appPass`, `$repPass`, `$mgrPass`, `$rdrPass`, `$ownPass`) and clear the screen (`cls`) before recording!
   ```powershell
   $envMap = @{}
   Get-Content webdev2\.env.local | ForEach-Object { if ($_ -match '^([^=]+)=(.*)$') { $envMap[$matches[1]] = $matches[2] } }
   $appPass = $envMap['DB_PASSWORD']
   $repPass = $envMap['REPORT_DB_PASSWORD']
   $mgrPass = $envMap['DEMO_MANAGER_PASSWORD']
   $rdrPass = $envMap['DEMO_READER_PASSWORD']
   $ownPass = $envMap['DEMO_OWNER_PASSWORD']
   cls
   ```
   *(That way, when you run `mysql` or `Invoke-RestMethod` during the video, you never expose any password on screen!)*
3. **Browser Window:** Open `http://localhost:8080/` (signed out, zoom `110%`).
4. **VS Code / Editor:** Have these files open in tabs in order so switching is instant:
   - `infoman1/week18/release/schema.sql`
   - `infoman1/week18/release/views.sql`
   - `infoman1/week18/release/transactions_and_savepoint.sql`
   - `webdev2/src/main/resources/static/config.js` & `app.js`
   - `webdev2/src/main/java/com/example/webdev2/controller/PetController.java`
   - `webdev2/src/main/java/com/example/webdev2/service/PetService.java`
   - `webdev2/src/main/java/com/example/webdev2/service/AppointmentService.java`
   - `webdev2/src/main/java/com/example/webdev2/security/SecurityConfig.java`

---

## Chapter 1 `[00:00 – 01:30]` — Identity, Release Topology & Clean Setup
**Covers:** *INFOMAN1 Step 1 · WEBDEV2 Step 1*

### Actions on Screen
1. Show Terminal 2: `git -C webdev2 branch` (showing `* finals`) and `Get-ChildItem infoman1\week18\release | Select Name`.
2. Show `webdev2/src/main/resources/application-release.properties` briefly.
3. Run health check:
   ```powershell
   Invoke-RestMethod http://localhost:8080/api/health
   ```

### What to Say (Natural Narration)
> "Hi, I'm Geoff Benedict Cariño, student `2511028`, and this is my combined **WEBDEV2** and **INFOMAN1** Final Examination walkthrough for the **Paws & Care Veterinary Clinic Management System**. This is an individual submission—I built the database schema, backend API, security layer, vanilla JavaScript frontend, and test suites myself.
>
> Here in the `webdev2` repo, I froze `week17` and created the `finals` branch directly from it. For the database side, everything lives in `infoman1/week18/release/`—designed to install cleanly onto an empty MySQL 26.7.0 database in strict parent-to-child order: `schema.sql`, then `auth_schema.sql`, `seed.sql`, `views.sql`, and our sanitized `access_control.sql` template.
>
> Looking at the deployment topology: the vanilla HTML/CSS/JS frontend is served same-origin directly from the packaged Spring Boot JAR running with `--spring.profiles.active=release`. Notice `application-release.properties` sets `spring.jpa.hibernate.ddl-auto=none`—because Hibernate never touches DDL here; `infoman1` owns the schema. And `GET /api/health` returns `status: UP` and `database: UP` without exposing JDBC URLs or credentials."

---

## Chapter 2 `[01:30 – 03:00]` — Relational Design, ERD & Normalization (INFOMAN1)
**Covers:** *INFOMAN1 Step 2*

### Actions on Screen
1. Show the Mermaid ERD in `infoman1/week18/lecture.md`, then scroll through `infoman1/week18/release/schema.sql`.
2. Optionally run in MySQL (Terminal 2):
   ```powershell
   $env:MYSQL_PWD = $appPass; mysql -t -u vetclinic_app -e "SHOW TABLES FROM vetclinic_db;"; Remove-Item Env:MYSQL_PWD
   ```

### What to Say (Natural Narration)
> "Let's look at the relational design in `schema.sql`. We have 5 core domain tables—`owner`, `veterinarian`, `pet`, `appointment`, and `vaccination_record`—plus `clinic_user` from `auth_schema.sql` for application login.
>
> On cardinalities: one `owner` can register many `pet` rows, and `owner_id` is nullable so stray or clinic-held pets aren't blocked. One `pet` receives many `vaccination_record` rows, and `appointment` resolves the many-to-many relationship between `pet` and `veterinarian`—a pet can have multiple visits across different vets, and each vet handles many appointments.
>
> Why is this 3NF and not a single flat table? Look at `owner.id -> first_name, last_name, phone_number` and `pet.id -> microchip_number, name, species, breed, age, owner_id`. In our seed data, Carlos Mendoza owns both Bantay and Max. Instead of repeating Carlos's phone number on every pet or appointment row, `pet` stores only the foreign key `owner_id`. If Carlos changes his phone number, I update one row in `owner`—no update anomaly. Similarly, I can register a new vet before they have any appointments—no insert anomaly. And `appointment` carries the composite candidate key `(pet_id, veterinarian_id, appointment_date)` via `uk_pet_vet_datetime` so the same pet isn't double-booked with the same vet at the exact same timestamp.
>
> For deletion policies: `fk_pet_owner`, `fk_appointment_pet`, and `fk_appointment_veterinarian` all use `ON DELETE RESTRICT` so nobody can accidentally wipe out an owner who still has pets or erase medical/billing history by deleting a pet with appointments. Meanwhile, `fk_vaccination_pet` uses `ON DELETE CASCADE`—so if a pet has *zero* appointments, deleting that pet cleans up its vaccine rows cleanly."

---

## Chapter 3 `[03:00 – 04:30]` — Full-Stack Architecture & Code Trace (WEBDEV2)
**Covers:** *WEBDEV2 Step 2*

### Actions on Screen
Click quickly through: `config.js` → `app.js` (point to `apiFetch` / `loadPets`) → `PetController.java` → `CreatePetRequest.java` / `PutPetRequest.java` → `PetService.java` → `GlobalExceptionHandler.java`.

### What to Say (Natural Narration)
> "Now let's trace a request end-to-end across our Spring Boot and vanilla JS stack.
>
> In the browser, `config.js` resolves `API_BASE` to an empty string `""` on any port served by Spring Boot—which I fixed in Week 17 after discovering hardcoded port `8080` broke our `8081` restore test. Then `app.js` calls `fetch` with `credentials: "same-origin"` so the `HttpOnly` `JSESSIONID` cookie goes along automatically, and attaches `X-CSRF-TOKEN` from in-memory `state.csrf` on every mutation—never `localStorage`.
>
> On the server, requests hit `PetController`. Notice `PetController` never binds or returns raw JPA `@Entity` classes—it accepts validated DTOs like `CreatePetRequest`, `PutPetRequest`, and `UpdatePetRequest` and returns `PetDTO`. That prevents over-posting and prevents lazy-loading serialization leaks.
>
> Inside `PetService`, the class defaults to `@Transactional(readOnly = true)` while mutations use `@Transactional`. `PetService` validates sort fields against an allowlist, caps page size at `100`, trims inputs, checks case-insensitive microchip uniqueness, and maps entities to DTOs *before* leaving the transaction. Finally, any validation failure, missing ID, or constraint conflict flows into `GlobalExceptionHandler`, which returns our consistent `ErrorResponse` JSON (`status`, `message`, `timestamp`, and field `errors`) with semantic codes `400`, `404`, and `409`."

---

## Chapter 4 `[04:30 – 06:30]` — Running Application CRUD, Validation & Delete Policy
**Covers:** *INFOMAN1 Step 3 · WEBDEV2 Step 3*

### Actions on Screen (Browser at `http://localhost:8080/` + MySQL)
1. **Sign In:** Log in as `clinic_manager` (using your local provisioned password). Show header role pill `ROLE_MANAGER` and seeded pets.
2. **Filter, Sort & Empty State:** Select `Dog` → Apply; type `Dragon` in Custom Species Query → Apply (show clean empty-state banner); click Reset.
3. **Create Pet (`POST 201`):** Fill Register New Pet:
   - Microchip: `MC-W18-DEMO-01`, Name: `MochiDemo`, Species: `Cat`, Breed: `Calico`, Age: `2`, Owner: `Carlos Mendoza`. Submit.
4. **Update Pet (`PUT 200` + `PATCH 200`):**
   - Click **Edit** on `MochiDemo` → change Name to `MochiDemo Updated`, Age to `3` → click **Save Changes (PUT)**. Point out the button resets cleanly back to `Register Pet` (fixing our Week 16 `DEF-3` bug).
   - Click **Inspect** on `MochiDemo Updated` → Quick Patch Age to `4` → **Patch Age**.
5. **Owners Directory CRUD (`POST` + `PUT` + `DELETE`):**
   - Switch to **Owners Directory**. Create `Demo TempOwner` (`09170001818`). Edit phone to `09170001819`. Delete `Demo TempOwner` cleanly (`204`).
   - Try deleting `Carlos Mendoza` (who owns pets) → show `409 Conflict` error banner (`fk_pet_owner ON DELETE RESTRICT`).
6. **Reload & MySQL Persistence Proof:**
   - Refresh browser (`F5`) → confirm session and `MochiDemo Updated` (`age=4`) persist!
   - Switch to Terminal 2 and inspect MySQL directly:
     ```powershell
     $env:MYSQL_PWD = $appPass; mysql -t -u vetclinic_app -e "SELECT id, microchip_number, name, species, age, owner_id FROM vetclinic_db.pet WHERE microchip_number = 'MC-W18-DEMO-01';"; Remove-Item Env:MYSQL_PWD
     ```
7. **Invalid/Duplicate Rejection + Clean Delete (`204`):**
   - Try creating duplicate microchip `MC-W18-DEMO-01` → `409 Conflict`.
   - Try creating whitespace-short microchip `"  A  "` → `400 Bad Request` (`microchipNumber` field error).
   - Create `TempDemo` (`MC-W18-TEMP-01`, Dog, age `1`, no owner/appointments) and click **Delete** → confirm → `204 No Content` succeeds!

### What to Say (Natural Narration)
> "Let's see the running application. I'll sign in as `clinic_manager`. First, notice filtering and pagination: filtering by `Dog` narrows the list, and searching `'Dragon'` shows a clean non-error empty state rather than crashing.
>
> Now I'll create our first principal resource—a Pet named `MochiDemo` with microchip `MC-W18-DEMO-01`, linked to owner `Carlos Mendoza`. That triggers `POST /api/pets` returning `201 Created`. Next I'll click `Edit` to test `PUT`, rename it to `MochiDemo Updated`, age `3`, and save. Notice the submit button cleanly resets back to `Register Pet`—that's `DEF-3` which I caught and fixed during Week 16 UAT. I'll also open `View` and use the quick `PATCH` endpoint to update age to `4`.
>
> Switching to our second principal resource—**Owners Directory**—I'll create `Demo TempOwner`, edit the phone number (`PUT`), and delete that unreferenced owner cleanly (`204`). When I try deleting `Carlos Mendoza`, who owns Bantay, Max, and MochiDemo, MySQL's `ON DELETE RESTRICT` policy blocks it and `GlobalExceptionHandler` returns `409 Conflict` in the UI.
>
> Let's reload the browser—the `HttpSession` keeps me signed in and `MochiDemo Updated` (`age = 4`) is still there. Querying MySQL `vetclinic_db.pet` directly proves it's genuinely persisted on disk, not mocked in JS.
>
> Finally, let's test negative input: submitting duplicate microchip `MC-W18-DEMO-01` returns `409`, and submitting whitespace-padded `'  A  '` returns a `400` field error instead of leaking down to MySQL `chk_pet_microchip`. And creating `TempDemo` with zero appointments lets `DELETE /api/pets/{id}` return `204 No Content`."

---

## Chapter 5 `[06:30 – 08:30]` — Security, Roles, CSRF & MySQL Least Privilege
**Covers:** *WEBDEV2 Step 4 · INFOMAN1 Step 6*

### Actions on Screen (Browser + Terminal 2)
1. **Anonymous `401` check (Terminal 2):**
   ```powershell
   try { Invoke-WebRequest http://localhost:8080/api/pets } catch { $_.Exception.Response.StatusCode.value__; $r = New-Object IO.StreamReader($_.Exception.Response.GetResponseStream()); $r.ReadToEnd() }
   ```
2. **Browser `clinic_reader` (`ROLE_READER`) + API `403`:**
   - Sign Out → Sign In as `clinic_reader` (using your local provisioned password). Show forms hidden and `Clinic Reports` visible.
3. **Browser `owner_carlos` (`ROLE_OWNER`) + API `403`:**
   - Sign Out → Sign In as `owner_carlos` (using your local provisioned password). Show only Carlos's pets (`Bantay`, `Max`, `MochiDemo Updated`), `Clinic Reports` tab hidden.
4. **Direct API Security + Missing CSRF Check + Logout Invalidation (Terminal 2):**
   ```powershell
   # 1) Missing CSRF token check as clinic_manager -> 403
   $c1 = Invoke-RestMethod http://localhost:8080/api/auth/csrf -SessionVariable sMgr
   $null = Invoke-RestMethod http://localhost:8080/api/auth/login -Method Post -ContentType 'application/json' -Headers @{$c1.headerName=$c1.token} -Body (@{username='clinic_manager';password=$mgrPass}|ConvertTo-Json) -WebSession $sMgr
   try { Invoke-RestMethod http://localhost:8080/api/pets -Method Post -ContentType 'application/json' -Body '{"microchipNumber":"MC-NOCSRF","name":"X","species":"Cat"}' -WebSession $sMgr } catch { "NO_CSRF_STATUS=" + $_.Exception.Response.StatusCode.value__ }

   # 2) Valid CSRF token as clinic_reader -> 403 Role Denied (not CSRF failure!)
   $c2 = Invoke-RestMethod http://localhost:8080/api/auth/csrf -SessionVariable sRdr
   $null = Invoke-RestMethod http://localhost:8080/api/auth/login -Method Post -ContentType 'application/json' -Headers @{$c2.headerName=$c2.token} -Body (@{username='clinic_reader';password=$rdrPass}|ConvertTo-Json) -WebSession $sRdr
   $c2After = Invoke-RestMethod http://localhost:8080/api/auth/csrf -WebSession $sRdr
   try { Invoke-RestMethod http://localhost:8080/api/pets -Method Post -ContentType 'application/json' -Headers @{$c2After.headerName=$c2After.token} -Body '{"microchipNumber":"MC-READER","name":"X","species":"Cat"}' -WebSession $sRdr } catch { "READER_POST_STATUS=" + $_.Exception.Response.StatusCode.value__ }

   # 3) Logout invalidation -> 401 afterward
   $c1After = Invoke-RestMethod http://localhost:8080/api/auth/csrf -WebSession $sMgr
   $null = Invoke-RestMethod http://localhost:8080/api/auth/logout -Method Post -Headers @{$c1After.headerName=$c1After.token} -WebSession $sMgr
   try { Invoke-RestMethod http://localhost:8080/api/auth/me -WebSession $sMgr } catch { "POST_LOGOUT_ME_STATUS=" + $_.Exception.Response.StatusCode.value__ }
   ```
5. **MySQL Least Privilege (`vetclinic_app` & `vetclinic_report`) in Terminal 2:**
   ```powershell
   $env:MYSQL_PWD = $appPass
   mysql -t -u vetclinic_app -e "SELECT CURRENT_USER(); CREATE TABLE vetclinic_priv_test.demo_probe (id INT PRIMARY KEY);"
   $env:MYSQL_PWD = $repPass
   mysql -t -u vetclinic_report -e "SELECT CURRENT_USER(); SELECT * FROM vetclinic_db.v_veterinarian_workload; SELECT * FROM vetclinic_db.owner; UPDATE vetclinic_db.v_appointment_schedule SET status='CANCELLED' WHERE appointment_id=1;"
   Remove-Item Env:MYSQL_PWD
   ```
   *(Also briefly open `infoman1/week18/evidence/access_control_verification.txt` lines 59–80 to point out the verified `REVOKE SELECT` → `ERROR 1142` → restore cycle!)*

### What to Say (Natural Narration)
> "Now let's test security across both the application and database layers—and notice I'm using direct API calls too, because hiding buttons in JavaScript is never real security.
>
> First, hitting `GET /api/pets` anonymously returns `401 Unauthorized` JSON—never an HTML redirect. Logging in as `clinic_reader` hides write forms in the UI, and logging in as `owner_carlos` scopes pets strictly to Carlos's `owner_id` and hides `Clinic Reports`.
>
> In PowerShell, if I authenticate as `clinic_manager` and send `POST /api/pets` **without** `X-CSRF-TOKEN`, Spring Security's CSRF filter blocks it with `403`. Conversely, if I log in as `clinic_reader`, fetch the rotated post-login CSRF token, and attach a *valid* `X-CSRF-TOKEN`, `POST /api/pets` still returns `403`—proving role authorization is enforced on the server, not bypassed by a valid CSRF token. After `POST /api/auth/logout`, calling `/api/auth/me` with that old session returns `401` because `SecurityContextLogoutHandler` invalidated the `HttpSession`.
>
> Now compare that with **MySQL least privilege**. When I connect as `vetclinic_app@localhost`, normal DML works, yet running `CREATE TABLE` on `vetclinic_priv_test` immediately fails with `ERROR 1142: CREATE command denied`. Meanwhile, `vetclinic_report@localhost` can `SELECT` from `v_veterinarian_workload`, yet `SELECT` on base table `owner` (or `clinic_user` with password hashes) and `UPDATE` on `v_appointment_schedule` both fail with `ERROR 1142`. And in `access_control_verification.txt`, revoking `SELECT` on `v_appointment_schedule` blocked `vetclinic_report` immediately until re-granted. Notice how both layers work together: MySQL restricts the backend's engine identity, while Spring Security restricts each logged-in human user."

---

## Chapter 6 `[08:30 – 10:45]` — Joined SQL View, Atomic Workflow & Savepoints
**Covers:** *INFOMAN1 Steps 4–5 · WEBDEV2 Step 5*

### Actions on Screen (VS Code + Browser + MySQL)
1. Show `infoman1/week18/release/views.sql` (`v_veterinarian_workload`).
2. In Browser: Sign in as `clinic_manager`. Open **Clinic Reports** (`Dr. Roberto Cruz`: `2` appts, `0` scheduled, `₱950.00`).
3. Switch to **Appointments & Workflows**:
   - **Book Urgent Appointment:** Pet `MochiDemo Updated`, Vet `Dr. Roberto Cruz`, future date/time (e.g. `2026-12-28T10:00`), Reason `Annual booster`, check **Urgent triage priority** → submit (`SCHEDULED`, `₱750.00` = `500` base + `250` surcharge).
   - **Success Atomic Workflow:** Select that appointment, enter Vaccine `FVRCP Demo`, Date `2026-12-30` → click **Complete Visit & Save Vaccine** → `200 OK` (`COMPLETED`, `₱1100.00`). Check **Clinic Reports** (`Dr. Roberto Cruz` updated live to `3` appts, `₱2050.00`!).
   - **Controlled Post-Write Failure & Rollback:** Book a **2nd** urgent appointment for `MochiDemo Updated` (`2026-12-29T10:00`, `₱750.00`). Try completing it with the **same** `FVRCP Demo` + `2026-12-30` → `409 Conflict` (`Transaction rolled back.`).
   - Show the appointment stayed `SCHEDULED` at `₱750.00` in both Browser AND MySQL (`SELECT id, status, consultation_fee FROM vetclinic_db.appointment WHERE pet_id = ...`).
4. Show `AppointmentService.java` (`completeVisitWithVaccination` lines 162–207).
5. Run `transactions_and_savepoint.sql` on disposable `vetclinic_test` in Terminal 2:
   ```powershell
   $env:MYSQL_PWD = $appPass; Get-Content infoman1\week18\release\transactions_and_savepoint.sql -Raw | mysql -t --force -u vetclinic_app; Remove-Item Env:MYSQL_PWD
   ```

### What to Say (Natural Narration)
> "Let's look at our joined SQL view `v_veterinarian_workload` in `views.sql`. I used a `LEFT JOIN` from `veterinarian` to `appointment` and counted `COUNT(a.id)` instead of `COUNT(*)`—because if a vet has zero appointments, `COUNT(*)` counts the NULL-padded outer-join row as `1`, whereas `COUNT(a.id)` gives `0`. Also, I put `a.status <> 'CANCELLED'` inside `SUM(CASE ...)` rather than `WHERE`, because filtering `a.status` in `WHERE` would turn the `LEFT JOIN` into an inner join and drop zero-appointment vets. Notice in `Clinic Reports`, Dr. Roberto Cruz currently shows `2` appointments and `₱950.00`.
>
> Now let's run the multi-record atomic workflow. I'll book an urgent visit for `MochiDemo Updated` with Dr. Roberto Cruz. Notice I don't send a price from JS—`AppointmentService.bookAppointment` locks the `Veterinarian` row with `FOR UPDATE`, checks slot collisions and the 5-per-day cap, and computes `₱500 + ₱250 = ₱750.00` on the server.
>
> Next, I'll complete this visit with vaccine `'FVRCP Demo'` on `2026-12-30`. Inside `AppointmentService.completeVisitWithVaccination`, `@Transactional` binds both writes to one InnoDB connection: Write 1 locks the appointment (`SELECT ... FOR UPDATE`) and runs a conditional `UPDATE` setting `COMPLETED` and `+₱350.00` (`₱1,100.00`), and Write 2 inserts the `VaccinationRecord`. Both commit together, and `Clinic Reports` immediately updates Dr. Cruz to `₱2,050.00` because views query live base tables.
>
> Now let's prove rollback after a post-write failure. I'll book a second visit (`₱750.00`) and try to complete it with the exact same `'FVRCP Demo'` on `2026-12-30`. Write 1 updates the appointment inside the uncommitted transaction, then Write 2 hits `uk_pet_vaccine_date` (`ERROR 1062`). The `DataIntegrityViolationException` exits `@Transactional`, triggering `ROLLBACK`. Checking the UI and MySQL directly confirms the appointment stayed `SCHEDULED` at `₱750.00`—no partial fee billed!
>
> And here in `transactions_and_savepoint.sql` on disposable `vetclinic_test`, Scenario 3 shows the exact distinction between a `SAVEPOINT` and a full `ROLLBACK`: after Mutation 1 updates the appointment, `SAVEPOINT after_appointment_update` sets a checkpoint before inserting `'Savepoint Test Vaccine'`. `ROLLBACK TO SAVEPOINT` undoes only the vaccine insert while keeping Mutation 1 open inside the transaction—it does not commit it. Then the final `ROLLBACK` undoes Mutation 1 as well."

---

## Chapter 7 `[10:45 – 12:30]` — Verification, Defect Diagnosis, Backup/Restore & Defense
**Covers:** *INFOMAN1 Steps 7–8 · WEBDEV2 Steps 6–7*

### Actions on Screen
1. Show `webdev2/docs/week18/evidence/maven_verify_output.txt` (bottom summary: `68/68`, `0` skipped, `BUILD SUCCESS`) and `infoman1/week18/test_matrix.md`.
2. Show `infoman1/week18/evidence/restore_verification.txt` (counts on `vetclinic_restore_check`, view `DEFINER`, `ERROR 1142` & `3819`/`1452`/`1062` checks) — or quickly query `vetclinic_restore_check` live in Terminal 2:
   ```powershell
   $env:MYSQL_PWD = $appPass; mysql -t -u vetclinic_app -e "SELECT * FROM vetclinic_restore_check.v_veterinarian_workload; CREATE TABLE vetclinic_restore_check.probe (id INT);"; Remove-Item Env:MYSQL_PWD
   ```
3. Clean up the demo pet/appointments from `vetclinic_db` *after* recording (no need to do cleanup on camera unless you want to).

### What to Say (Natural Narration)
> "Finally, let's look at verification, debugging, and recovery. Running `.\mvnw.cmd clean verify` on `finals` executed `68` tests with `0` failures and `0` skipped across unit tests (`Week16ServiceUnitTest`), full Spring Security/CSRF MockMvc tests (`Week16ApiSecurityTest`), and real MySQL transaction tests (`Week16MysqlTransactionBoundaryTest`). One important testing design choice: my MySQL transaction test class intentionally omits `@Transactional` on the test methods and reads post-conditions via `PROPAGATION_REQUIRES_NEW` `JdbcTemplate`—otherwise Spring's test runner wraps the test in an outer transaction and masks missing `@Transactional` boundaries or stale Hibernate L1 cache state.
>
> For concrete bug diagnoses I fixed during the project: first, `DEF-1`, where submitting `"  A  "` bypassed `@Size(min=3)` in Java, got trimmed to `"A"`, and failed at MySQL's `chk_pet_microchip` (`409`) instead of `400`—fixed with a dedicated `PutPetRequest` and trimmed-length `@Pattern` validation. Second, during Week 17's clean-package rehearsal, `pom.xml` was bundling `application-local.properties` inside the JAR while `mysqldump` embedded `DEFINER='root'@'localhost'`, which failed `ERROR 1227` under our least-privilege `vetclinic_restore` user. Excluding `application-local.properties` in `pom.xml` and stripping hardcoded view `DEFINER` clauses fixed both.
>
> On recovery, `restore_verification.txt` and querying `vetclinic_restore_check` directly show our restored database has all tables, portable `vetclinic_restore@localhost` views, `CHECK`/`FK`/`UNIQUE` constraints intact, and `vetclinic_app` still blocked from DDL (`ERROR 1142`).
>
> To be completely honest about remaining limitations and tradeoffs: I served static JS from Spring Boot rather than a separate frontend server to keep `SameSite=Lax` cookies and CSRF simple; I tested against real MySQL rather than H2-only to verify InnoDB `FOR UPDATE` locking; public cloud hosting wasn't provisioned so release execution was verified via the packaged JAR (`--spring.profiles.active=release`); fees are clinic billing records without a payment gateway; and `clinic_user` accounts are administrator-provisioned. Thank you!"
