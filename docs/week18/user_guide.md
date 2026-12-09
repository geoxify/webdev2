# WEBDEV2 Week 18 — Paws & Care Clinic Portal User Guide

**Application Entry Point:** `http://localhost:8080/` (Vanilla HTML/CSS/JavaScript served same-origin by Spring Boot on branch [`finals`](https://github.com/geoxify/webdev2/tree/finals))

---

## 1. User Roles & Permissions

All authentication (`HttpSession` + `BCryptPasswordEncoder(12)`), CSRF protection (`X-CSRF-TOKEN`), and role/ownership checks are enforced on the server.

| Role | Example Local Account | Allowed Screens & Actions | Blocked Actions (`403 Forbidden` if attempted via API) |
|---|---|---|---|
| **Clinic Manager** (`ROLE_MANAGER`) | `clinic_manager` | Full access: view & manage Pets, Owners, Veterinarians, Book/Cancel/Complete Appointments, and Clinic Reports | — |
| **Clinic Viewer** (`ROLE_READER`) | `clinic_reader` | Read-only access to Pets, Owners, Appointments, Veterinarians, and Clinic Reports (`v_veterinarian_workload`) | All create, edit, patch, book, cancel, complete, and delete operations (forms/buttons hidden) |
| **Pet Owner Portal** (`ROLE_OWNER`) | `owner_carlos` | Scoped read access to own Owner profile, own registered Pets, own Appointments, and `PATCH` quick-update on own pet/owner details | Viewing other owners' records, creating/deleting pets/owners, booking/completing appointments, and `Clinic Reports` tab |

---

## 2. Signing In & Signing Out

1. Open `http://localhost:8080/`. Unauthenticated visitors see the **Clinic Portal Sign In** form; protected data is never loaded anonymously.
2. Enter your provisioned `username` and `password` and click **Sign In**.
3. On success, the header displays your display name, role badge, and **Sign Out** button. Refreshing the browser preserves your active `HttpSession` until you click **Sign Out** or the server session expires.
4. Clicking **Sign Out** invalidates the server `HttpSession` and returns immediately to the Sign In screen.

---

## 3. Portal Screens & Supported Workflows

### Tab 1 — Patients (Pets)
- **Filter, Sort & Paginate:** Filter by species (dropdown or custom query), sort (`id`, `name`, `age`, `species`), choose page size (`5`, `10`, `20`), and page through results (`Previous` / `Next`). Empty filter matches show a non-error empty-state message.
- **Inspect Pet Detail & Vaccinations:** Click **Inspect** on any row or enter a numeric Pet ID in **Inspect Pet by ID** to view owner contact details, vaccination history, and appointments.
- **Register / Edit Pet (`ROLE_MANAGER`):**
  - Required fields: `Microchip Number` (min 3 non-whitespace chars, unique), `Pet Name`, `Species`.
  - Optional fields: `Breed`, `Age` (`>= 0`), `Registered Owner`.
  - Click **Edit** on a pet row to load it into **Edit Mode (`PUT`)**; click **Cancel Edit** to return to **Create Mode (`POST`)**.
- **Quick Update Age (`PATCH`):** On the Pet Detail panel, submit a non-negative integer and click **Patch Age** (`ROLE_MANAGER` or owning `ROLE_OWNER`).
- **Delete Policy:** Clicking **Delete** opens a confirmation dialog. Deleting a pet that has **no** appointments succeeds (`204 No Content`, cascading its `vaccination_record` rows). Deleting a pet with existing appointments is blocked (`409 Conflict`) to preserve medical history.

### Tab 2 — Owners Directory
- **View Owners & Linked Pets:** Inspect any owner to view contact info and registered pets.
- **Create / Edit / Delete Owner (`ROLE_MANAGER`):** Required `First Name`, `Last Name`, and `Phone Number` (7–20 non-whitespace chars). Deleting an owner who still owns registered pets is blocked (`409 Conflict`, `fk_pet_owner ON DELETE RESTRICT`).

### Tab 3 — Appointments & Workflows
- **Book Clinic Appointment (`ROLE_MANAGER`):** Choose Pet, Veterinarian, Date & Time, Reason for Visit, and optional **Urgent triage priority** (`+₱250.00`). Consultation fee (`₱500.00`–`₱700.00` base + surcharge) and `SCHEDULED` status are computed strictly by the server, with pessimistic locking enforcing no exact-slot double-booking and a maximum of `5` scheduled appointments per veterinarian per day.
- **Complete Visit & Record Vaccine (`ROLE_MANAGER` — Atomic 2-Table Workflow):** Select a `SCHEDULED` appointment, enter `Vaccine Administered` and `Vaccination Date`, and click **Complete Visit & Save Vaccine**. Inside one database transaction, the server marks the appointment `COMPLETED` (`+₱350.00` vaccine fee) and inserts a `vaccination_record`. If the pet already has that exact vaccine on that date (`uk_pet_vaccine_date`), both writes roll back (`409 Conflict`) so no partial fee or status update is saved.
- **Cancel Appointment (`ROLE_MANAGER`):** Cancels a `SCHEDULED` appointment (`CANCELLED`); completed or already-cancelled appointments cannot be cancelled (`409 Conflict`).

### Tab 4 — Clinic Reports (`ROLE_MANAGER` & `ROLE_READER`)
- Displays live aggregated **Veterinarian Workload** (`Total Appts`, `Scheduled`, `Total Fee Billed` excluding `CANCELLED` visits), matching INFOMAN1's `v_veterinarian_workload` SQL view.

---

## 4. Accessibility & Limitations

- **Keyboard Navigation:** The primary tab bar supports `ArrowRight`, `ArrowLeft`, `Home`, and `End` keys with `aria-selected` updates; tables and controls wrap cleanly down to `375px` mobile viewports.
- **Current Scope Limitations:**
  - Payments/billing amounts are simulated consultation fees stored in MySQL (`DECIMAL(10,2)`), not connected to an external payment gateway.
  - Self-service user registration and password reset are intentionally omitted; clinic accounts are provisioned locally by an administrator.
