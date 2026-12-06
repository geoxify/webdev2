# WEBDEV2 Week 15 — F3: Authentication and Authorization (Lecture)

**Course:** Web Development 2 (`WEBDEV2`)  
**Milestone:** F3 — Controlled Access: Authentication, Authorization & CSRF (Week 15)  
**Student:** Geoff Benedict P. Cariño (`2511028`)  
**Repository & Branch:** [`https://github.com/geoxify/webdev2/tree/week15`](https://github.com/geoxify/webdev2/tree/week15)  
**Shared INFOMAN1 Folder:** [`infoman1/week15/`](https://github.com/geoxify/infoman1/tree/main/week15)

---

## 1. Authentication vs. Authorization & Boundary Enforcement

- **Authentication** answers *"Who is making this request?"* (`ClinicUserDetailsService` loads `ClinicUser` from MySQL `clinic_user`, `BCryptPasswordEncoder(12)` verifies the password, and `HttpSessionSecurityContextRepository` binds the authenticated `ClinicUserPrincipal` to the server-side `HttpSession`).
- **Authorization** answers *"What may this authenticated principal do?"* (`SecurityFilterChain` URL/HTTP-method matchers + `@EnableMethodSecurity` `@PreAuthorize` expressions + `ClinicAccessGuard` object-ownership checks + `PetService.patch` payload checks).
- **UI Hiding Is Not Security:** `app.js` hides mutation forms and action buttons for `ROLE_READER` and `ROLE_OWNER` purely for usability. Every rule is independently enforced on the backend so direct `curl`/PowerShell/Postman requests cannot bypass role or ownership limits by submitting forged buttons or JSON payloads (e.g., `ROLE_OWNER` attempting `PATCH /api/pets/1` with `{"ownerId": 2}`).
- **MySQL Grants vs. Application Roles:** The MySQL runtime account (`'vetclinic_app'@'localhost'`) holds DML grants on `vetclinic_db.*` so the backend can serve all clinic workflows; MySQL does not distinguish between `clinic_reader` and `clinic_manager`. Application authorization inside Spring Security enforces human-user permissions.

### Application Role & Ownership Permission Matrix

| Endpoint / Action | Anonymous | `ROLE_READER` | `ROLE_OWNER` (linked `ownerId`) | `ROLE_MANAGER` |
|---|---|---|---|---|
| `GET /`, `/index.html`, `/styles.css`, `/app.js`, `/config.js` | `200` (static shell only, zero secrets) | `200` | `200` | `200` |
| `GET /api/auth/csrf`, `POST /api/auth/login`, `POST /api/auth/logout` | `200` (login/logout require CSRF; invalid login → `401`) | `200` | `200` | `200` |
| `GET /api/auth/me` | **`401 Unauthorized`** | `200` | `200` | `200` |
| `GET /api/pets`, `GET /api/pets/species-list` | **`401`** | `200` (all pets) | `200` (**scoped to own `ownerId` only**) | `200` (all pets) |
| `GET /api/pets/{id}`, `GET /api/pets/{id}/vaccinations`, `GET /api/appointments/pet/{petId}` | **`401`** | `200` | `200` own pet / **`403` other pet** | `200` |
| `PATCH /api/pets/{id}` | **`401`** | **`403`** | `200` own pet (**`403` if reassigning `ownerId` or other pet**) | `200` |
| `POST /api/pets`, `PUT /api/pets/{id}`, `DELETE /api/pets/{id}`, `POST /api/pets/batch` | **`401`** | **`403`** | **`403`** | `201` / `200` / `204` |
| `GET /api/owners` | **`401`** | `200` (all) | `200` (**own owner record only**) | `200` (all) |
| `GET /api/owners/{id}`, `PATCH /api/owners/{id}` | **`401`** | `200` (`GET`) / **`403`** (`PATCH`) | `200` own `ownerId` / **`403` other `ownerId`** | `200` |
| `POST /api/owners`, `PUT /api/owners/{id}`, `DELETE /api/owners/{id}` | **`401`** | **`403`** | **`403`** | `201` / `200` / `204` |
| `GET /api/appointments`, `GET /api/appointments/{id}` | **`401`** | `200` (all) | `200` own pets' appointments / **`403` others** | `200` (all) |
| `POST /api/appointments/book`, `POST /api/appointments/{id}/complete-visit`, `PATCH /api/appointments/{id}/cancel` | **`401`** | **`403`** | **`403`** | `201` / `200` |
| `GET /api/veterinarians` | **`401`** | `200` | `200` | `200` |
| `GET /api/reports/workload` | **`401`** | `200` | **`403 Forbidden`** | `200` |

---

## 2. Session Design & Password Handling

### Server-Side `HttpSession` Design
- The Vanilla JS frontend (`src/main/resources/static/`) is served from the **same origin** (`http://localhost:8080`) as the REST API, eliminating cross-origin cookie friction while keeping API and UI concerns decoupled.
- Spring Security stores the authenticated `SecurityContext` in an `HttpSession` via `HttpSessionSecurityContextRepository`.
- Cookie configuration in `application.properties`:
  - `server.servlet.session.cookie.http-only=true` — prevents JavaScript (`document.cookie`) from reading `JSESSIONID` during XSS.
  - `server.servlet.session.cookie.same-site=lax` — protects against cross-site cookie transmission on third-party POSTs while permitting normal top-level navigation.
  - `server.servlet.session.cookie.secure=${SESSION_COOKIE_SECURE:false}` — set to `true` under HTTPS deployment.
- Session fixation protection (`sessionManagement.sessionFixation().changeSessionId()`) rotates the session ID on `POST /api/auth/login`, and `POST /api/auth/logout` invokes `SecurityContextLogoutHandler` (`invalidateHttpSession=true`, `clearAuthentication=true`) so the old session immediately fails with `401`.
- Neither passwords nor session IDs are ever stored in `localStorage` or `sessionStorage`.

### Password Storage & Safe Provisioning
- `SecurityConfig` configures `BCryptPasswordEncoder(12)` (adaptive salted bcrypt hashing, stored as 60-character `$2a$12$...` strings in `clinic_user.password_hash`).
- `ClinicUser.toString()` explicitly omits `passwordHash`, and `CurrentUserDTO` returns only `{ id, username, displayName, role, ownerId }`.
- Public self-registration is omitted to avoid arbitrary role assignment; local test accounts are provisioned via opt-in `ClinicUserSeeder` (`app.seed.users.enabled`) reading passwords from environment variables or gitignored `application-local.properties`.

---

## 3. CSRF vs. CORS & Token Lifecycle

| Threat / Mechanism | Purpose | How This Project Implements It |
|---|---|---|
| **CORS** (`WebConfig.java`) | Governs which browser origins may read cross-origin responses from `/api/**` | Explicit origin list (`app.cors.allowed-origins`, default `http://localhost:3000,http://localhost:5500`) with `allowCredentials(true)`. Never `*` with credentials. **CORS is not authentication or authorization.** |
| **CSRF** (`SecurityConfig.java` + `AuthController.java`) | Prevents malicious third-party sites from triggering state-changing requests using the victim's `JSESSIONID` cookie | `HttpSessionCsrfTokenRepository` (header `X-CSRF-TOKEN`) + `CsrfTokenRequestAttributeHandler`. `GET /api/auth/csrf` exposes the token to the same-origin JS client (`state.csrf` in memory only). |

**CSRF Token Lifecycle in `app.js`:**
1. On startup, `app.js` calls `GET /api/auth/csrf` and stores `{ headerName, token }` in memory (`state.csrf`).
2. `POST /api/auth/login` includes `[state.csrf.headerName]: state.csrf.token` and `credentials: same-origin` (or `include` when cross-origin).
3. On successful login, `AuthController.login` rotates the session ID and generates a fresh CSRF token, and `app.js` immediately calls `await fetchCsrfToken()` to load the rotated post-login token.
4. Every `POST`/`PUT`/`PATCH`/`DELETE` attaches the active `X-CSRF-TOKEN` header.
5. On `POST /api/auth/logout`, the session is invalidated and `app.js` fetches a fresh pre-auth CSRF token for subsequent sign-ins.

---

## 4. Annotated `SecurityConfig` & Error Handling Walkthrough

```java
// SecurityConfig.java (Spring Boot 4.1.2 / Spring Security 7)
@Bean
public SecurityFilterChain securityFilterChain(...) throws Exception {
    // CsrfTokenRequestAttributeHandler validates plain header tokens from HttpSessionCsrfTokenRepository
    CsrfTokenRequestAttributeHandler requestHandler = new CsrfTokenRequestAttributeHandler();
    requestHandler.setCsrfRequestAttributeName("_csrf");

    http
        .cors(Customizer.withDefaults())                 // Applies WebConfig explicit-origin CORS
        .csrf(csrf -> csrf                               // Enforces X-CSRF-TOKEN on all POST/PUT/PATCH/DELETE
            .csrfTokenRepository(csrfTokenRepository)
            .csrfTokenRequestHandler(requestHandler))
        .securityContext(sc -> sc.securityContextRepository(securityContextRepository))
        .sessionManagement(sm -> sm
            .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
            .sessionFixation(sf -> sf.changeSessionId())) // Rotates JSESSIONID on login
        .httpBasic(AbstractHttpConfigurer::disable)       // Avoids browser Basic Auth prompts
        .formLogin(AbstractHttpConfigurer::disable)       // Avoids HTML 302 login redirects on fetch()
        .logout(AbstractHttpConfigurer::disable)          // Custom JSON POST /api/auth/logout handles invalidation
        .exceptionHandling(eh -> eh
            .authenticationEntryPoint(authenticationEntryPoint) // 401 JSON ErrorResponse
            .accessDeniedHandler(accessDeniedHandler))          // 403 JSON ErrorResponse (CSRF vs Role/Ownership)
        .authorizeHttpRequests(auth -> auth ...);
}
```

- **Distinguishing `401`, `403` (Role/Ownership), and `403` (CSRF):**
  - `RestAuthenticationEntryPoint` handles unauthenticated requests with HTTP `401` JSON (`"Authentication required. Please sign in to continue."`), so `app.js` detects `401` cleanly and shows the Sign-In prompt instead of failing with `SyntaxError: unexpected token <`.
  - `RestAccessDeniedHandler` catches filter-level `CsrfException` (`"Invalid or missing CSRF token..."`) vs role denials, while `GlobalExceptionHandler.handleAccessDeniedException` catches `@PreAuthorize` / service-layer `AccessDeniedException` (`AuthorizationDeniedException`) before the generic `500` handler can mask it!
