# Veterinary Clinic & Student Enrollment REST API Documentation

**Base URL:** `http://localhost:8080` (or configured `SERVER_PORT` / same-origin release host)  
**Content-Type:** `application/json`  
**Authentication & CSRF:** All domain and report endpoints (`/api/pets/**`, `/api/owners/**`, `/api/appointments/**`, `/api/veterinarians`, `/api/reports/**`, `/api/auth/me`) require an authenticated `HttpSession` (`JSESSIONID`, `HttpOnly`, `SameSite=Lax`). All mutating requests (`POST`, `PUT`, `PATCH`, `DELETE`) require a valid `X-CSRF-TOKEN` header obtained from `GET /api/auth/csrf` (rotated on login).  
**CORS Policy:** `/api/**` allows configured origins (`CORS_ALLOWED_ORIGINS` / `app.cors.allowed-origins`, defaulting to `http://localhost:3000,http://localhost:5500` in dev and `http://localhost:8080` in `release` profile) with methods `GET, POST, PUT, PATCH, DELETE, OPTIONS`, all headers, and credentials (`allowCredentials=true`).

---

## Health & Smoke Check Endpoint (`/api/health`)

### 0. Application & Database Readiness Probe

`GET /api/health` *(public — no session required)*

Performs a lightweight `SELECT 1` connectivity check against the configured MySQL datasource without exposing JDBC URLs, usernames, stack traces, or internal configuration.

#### Response Codes

| Code | Description |
|---|---|
| `200 OK` | Application and MySQL datasource are reachable (`{ "status": "UP", "database": "UP" }`). |
| `503 Service Unavailable` | Application is running but MySQL probe failed (`{ "status": "DEGRADED", "database": "DOWN" }`). |

#### Example Response (`200 OK`)

```json
{
  "status": "UP",
  "database": "UP"
}
```

> **Note:** `/api/health` verifies startup and database reachability only. Functional release verification still requires authenticated workflow checks (login, CRUD, report, and atomic transaction).

---

## Standard Error Response Shape

All `4xx` and `5xx` REST API errors are handled centrally by `GlobalExceptionHandler` and return the following JSON structure (`ErrorResponse`):

```json
{
  "status": 400,
  "message": "Validation failed: microchipNumber: microchipNumber is required",
  "timestamp": "2026-12-06T11:10:00Z",
  "errors": [
    {
      "field": "microchipNumber",
      "message": "microchipNumber is required"
    }
  ]
}
```

- `status` (`integer`): HTTP status code.
- `message` (`string`): Human-readable summary of the error.
- `timestamp` (`string`, ISO-8601 UTC): Time the error occurred.
- `errors` (`array | null`): List of `{ field, message }` objects for validation failures, or `null` for non-validation errors.

---

## Pet Endpoints (`/api/pets`)

### 1. List Pets (Paginated & Filtered)

`GET /api/pets`

Retrieves a paginated, sorted list of clinic pets with optional case-insensitive species filtering.

#### Query Parameters

| Parameter | Type | Default | Description |
|---|---|---|---|
| `page` | `integer` | `0` | Zero-based page index (`>= 0`). |
| `size` | `integer` | `20` | Page size (`1`–`100`; values above `100` are capped to `100`). |
| `sort` | `string` | `id` | Sort field (`id`, `microchipNumber`, `name`, `species`, `breed`, `age`), or `field,direction` (e.g., `name,asc`). |
| `direction` | `string` | `asc` | Sort direction: `asc` or `desc`. |
| `species` | `string` | *(none)* | Optional case-insensitive species filter (e.g., `Dog`). |

#### Response Codes

| Code | Description |
|---|---|
| `200 OK` | Returns a Spring `Page<PetDTO>` object containing `content`, `totalElements`, `totalPages`, `size`, and `number`. |
| `400 Bad Request` | Invalid `sort` field or `direction` value (`ErrorResponse`). |
| `500 Internal Server Error` | Unexpected server error (`ErrorResponse`). |

#### Example Request

```http
GET /api/pets?page=0&size=5&sort=name,asc&species=Dog
```

#### Example Response (`200 OK`)

```json
{
  "content": [
    {
      "id": 1,
      "microchipNumber": "MC-2026-001",
      "name": "Bantay",
      "species": "Dog",
      "breed": "Aspin",
      "age": null,
      "ownerId": null
    }
  ],
  "totalElements": 3,
  "totalPages": 1,
  "size": 5,
  "number": 0,
  "first": true,
  "last": true,
  "empty": false
}
```

---

### 2. Get Pet by ID

`GET /api/pets/{id}`

Retrieves a single clinic pet by its unique numeric ID.

#### Path Parameters

| Parameter | Type | Required | Description |
|---|---|---|---|
| `id` | `long` | Yes | Numeric pet ID. |

#### Response Codes

| Code | Description |
|---|---|
| `200 OK` | Returns the matching `PetDTO`. |
| `400 Bad Request` | Invalid non-numeric `id` (`ErrorResponse`). |
| `404 Not Found` | No pet exists with the specified `id` (`ErrorResponse`). |
| `500 Internal Server Error` | Unexpected server error (`ErrorResponse`). |

#### Example Request

```http
GET /api/pets/1
```

#### Example Response (`200 OK`)

```json
{
  "id": 1,
  "microchipNumber": "MC-2026-001",
  "name": "Bantay",
  "species": "Dog",
  "breed": "Aspin",
  "age": null,
  "ownerId": null
}
```

#### Example Not Found Response (`404 Not Found`)

```json
{
  "status": 404,
  "message": "Pet with ID 999999 was not found.",
  "timestamp": "2026-12-06T11:10:00Z",
  "errors": null
}
```

---

### 3. Create Pet

`POST /api/pets`

Registers a new clinic pet and returns the created resource with a `Location` header.

#### Request Body (`CreatePetRequest`)

| Field | Type | Required | Constraints |
|---|---|---|---|
| `microchipNumber` | `string` | Yes | `@NotBlank`, `@Size(min = 3, max = 50)`, unique (case-insensitive) |
| `name` | `string` | Yes | `@NotBlank`, `@Size(max = 100)` |
| `species` | `string` | Yes | `@NotBlank`, `@Size(max = 50)` |
| `breed` | `string` | No | `@Size(max = 100)` |
| `age` | `integer` | No | `@Min(0)` |
| `ownerId` | `long` | No | `@Min(1)`, must reference an existing `Owner` if provided |

#### Response Codes

| Code | Description |
|---|---|
| `201 Created` | Pet created; returns `PetDTO` and `Location` header (`/api/pets/{id}`). |
| `400 Bad Request` | Bean Validation failed (`ErrorResponse` with `errors` array) or malformed JSON. |
| `404 Not Found` | Referenced `ownerId` does not exist (`ErrorResponse`). |
| `409 Conflict` | `microchipNumber` already exists (`ErrorResponse`). |
| `500 Internal Server Error` | Unexpected server error (`ErrorResponse`). |

#### Example Request

```json
{
  "microchipNumber": "MC-2026-099",
  "name": "Mochi",
  "species": "Cat",
  "breed": "Scottish Fold",
  "age": 2
}
```

#### Example Response (`201 Created`)

```json
{
  "id": 7,
  "microchipNumber": "MC-2026-099",
  "name": "Mochi",
  "species": "Cat",
  "breed": "Scottish Fold",
  "age": 2,
  "ownerId": null
}
```

---

### 4. Replace Pet (Full Update)

`PUT /api/pets/{id}`

Replaces all updatable fields of an existing pet (omitted optional fields are reset to `null`).

#### Request Body (`PutPetRequest`)

| Field | Type | Required | Constraints |
|---|---|---|---|
| `microchipNumber` | `string` | Yes | Non-blank (`@Pattern`), `@Size(min = 3, max = 50)`, unique across other pets |
| `name` | `string` | Yes | Non-blank (`@Pattern`), `@Size(max = 100)` |
| `species` | `string` | Yes | Non-blank (`@Pattern`), `@Size(max = 50)` |
| `breed` | `string` | No | `@Size(max = 100)` |
| `age` | `integer` | No | `@Min(0)` |
| `ownerId` | `long` | No | `@Min(1)` |

#### Response Codes

| Code | Description |
|---|---|
| `200 OK` | Pet replaced; returns updated `PetDTO`. |
| `400 Bad Request` | Missing required fields or validation failure (`ErrorResponse`). |
| `404 Not Found` | Pet `id` or referenced `ownerId` does not exist (`ErrorResponse`). |
| `409 Conflict` | `microchipNumber` belongs to another pet (`ErrorResponse`). |
| `500 Internal Server Error` | Unexpected server error (`ErrorResponse`). |

#### Example Request

```json
{
  "microchipNumber": "MC-2026-099",
  "name": "Mochi Updated",
  "species": "Cat",
  "breed": "British Shorthair",
  "age": 3
}
```

#### Example Response (`200 OK`)

```json
{
  "id": 7,
  "microchipNumber": "MC-2026-099",
  "name": "Mochi Updated",
  "species": "Cat",
  "breed": "British Shorthair",
  "age": 3,
  "ownerId": null
}
```

---

### 5. Partially Update Pet

`PATCH /api/pets/{id}`

Updates only the non-null fields provided in the request body while leaving all omitted fields unchanged.

#### Request Body (`UpdatePetRequest`)

| Field | Type | Required | Constraints |
|---|---|---|---|
| `microchipNumber` | `string` | No | If provided: non-blank, `@Size(min = 3, max = 50)`, unique |
| `name` | `string` | No | If provided: non-blank, `@Size(max = 100)` |
| `species` | `string` | No | If provided: non-blank, `@Size(max = 50)` |
| `breed` | `string` | No | If provided: `@Size(max = 100)` |
| `age` | `integer` | No | If provided: `@Min(0)` |
| `ownerId` | `long` | No | If provided: `@Min(1)` |

#### Response Codes

| Code | Description |
|---|---|
| `200 OK` | Pet updated; returns updated `PetDTO`. |
| `400 Bad Request` | Validation failure on a provided field (`ErrorResponse`). |
| `404 Not Found` | Pet `id` or referenced `ownerId` does not exist (`ErrorResponse`). |
| `409 Conflict` | `microchipNumber` belongs to another pet (`ErrorResponse`). |
| `500 Internal Server Error` | Unexpected server error (`ErrorResponse`). |

#### Example Request

```json
{
  "age": 4
}
```

#### Example Response (`200 OK`)

```json
{
  "id": 7,
  "microchipNumber": "MC-2026-099",
  "name": "Mochi Updated",
  "species": "Cat",
  "breed": "British Shorthair",
  "age": 4,
  "ownerId": null
}
```

---

### 6. Delete Pet

`DELETE /api/pets/{id}`

Deletes an existing clinic pet by ID.

#### Response Codes

| Code | Description |
|---|---|
| `204 No Content` | Pet deleted successfully (empty body; cascades `vaccination_record` rows). |
| `400 Bad Request` | Invalid non-numeric `id` (`ErrorResponse`). |
| `404 Not Found` | No pet exists with the specified `id` (`ErrorResponse`). |
| `409 Conflict` | Pet has existing clinic `appointment` history (`ON DELETE RESTRICT` policy; `ErrorResponse`). |
| `500 Internal Server Error` | Unexpected server error (`ErrorResponse`). |

#### Example Request

```http
DELETE /api/pets/7
```

---

### 7. Get Pets by Species (Legacy List)

`GET /api/pets/species`

Returns a non-paginated list of pets matching the given species (case-insensitive).

#### Query Parameters

| Parameter | Type | Required | Description |
|---|---|---|---|
| `name` | `string` | Yes | Species name (e.g., `dog`). |

#### Response Codes

| Code | Description |
|---|---|
| `200 OK` | Returns `List<PetDTO>`. |
| `500 Internal Server Error` | Unexpected server error (`ErrorResponse`). |

#### Example Request & Response

```http
GET /api/pets/species?name=dog
```

```json
[
  {
    "id": 1,
    "microchipNumber": "MC-2026-001",
    "name": "Bantay",
    "species": "Dog",
    "breed": "Aspin",
    "age": null,
    "ownerId": null
  }
]
```

---

### 8. Search Pets by Name

`GET /api/pets/search`

Searches for pets whose name contains the given keyword (case-insensitive).

#### Query Parameters

| Parameter | Type | Required | Description |
|---|---|---|---|
| `keyword` | `string` | Yes | Substring to match against pet names. |

#### Response Codes

| Code | Description |
|---|---|
| `200 OK` | Returns `List<PetDTO>`. |
| `500 Internal Server Error` | Unexpected server error (`ErrorResponse`). |

#### Example Request & Response

```http
GET /api/pets/search?keyword=lu
```

```json
[
  {
    "id": 2,
    "microchipNumber": "MC-2026-002",
    "name": "Luna",
    "species": "Cat",
    "breed": "Siamese",
    "age": null,
    "ownerId": null
  }
]
```

---

### 9. List Distinct Species

`GET /api/pets/species-list`

Returns all distinct species values stored in the clinic database.

#### Response Codes

| Code | Description |
|---|---|
| `200 OK` | Returns `List<String>`. |
| `500 Internal Server Error` | Unexpected server error (`ErrorResponse`). |

#### Example Request & Response

```http
GET /api/pets/species-list
```

```json
["Dog", "Cat", "Parrot"]
```

---

### 10. Batch Register Pets

`POST /api/pets/batch`

Registers multiple pets inside a single database transaction (rolls back all inserts if any item fails).

#### Request Body

JSON array of `CreatePetRequest` objects.

#### Response Codes

| Code | Description |
|---|---|
| `201 Created` | All pets registered; returns confirmation message string. |
| `400 Bad Request` | One or more items failed Bean Validation (`ErrorResponse`). |
| `404 Not Found` | A referenced `ownerId` does not exist (`ErrorResponse`). |
| `409 Conflict` | Duplicate `microchipNumber` detected; transaction rolled back (`ErrorResponse`). |
| `500 Internal Server Error` | Unexpected server error (`ErrorResponse`). |

#### Example Request & Response

```json
[
  {
    "microchipNumber": "MC-BATCH-001",
    "name": "Koda",
    "species": "Dog",
    "breed": "Husky",
    "age": 2
  }
]
```

```text
Batch registered 1 pets.
```

---

## Enrollment Endpoints (`/api/enrollments`)

### 11. Enroll Student in Course

`POST /api/enrollments`

Creates a student-course enrollment record with an optional grade.

#### Request Body (`EnrollmentRequest`)

| Field | Type | Required | Constraints |
|---|---|---|---|
| `studentId` | `long` | Yes | `@NotNull`, `@Min(1)` |
| `courseId` | `long` | Yes | `@NotNull`, `@Min(1)` |
| `grade` | `string` | No | `@Size(max = 10)` |

#### Response Codes

| Code | Description |
|---|---|
| `201 Created` | Enrollment created; returns `EnrollmentResponse`. |
| `400 Bad Request` | Missing or invalid fields (`ErrorResponse` with `errors` array). |
| `404 Not Found` | Student or Course ID not found (`ErrorResponse`). |
| `409 Conflict` | Student is already enrolled in the specified course (`ErrorResponse`). |
| `500 Internal Server Error` | Unexpected server error (`ErrorResponse`). |

#### Example Request

```json
{
  "studentId": 1,
  "courseId": 1,
  "grade": "1.25"
}
```

#### Example Response (`201 Created`)

```json
{
  "id": 1,
  "studentId": 1,
  "courseId": 1,
  "enrollmentDate": "2026-12-06",
  "grade": "1.25"
}
```

---

## Week 13 Related Resource Endpoints (F1 Read Portal)

### 12. Get Pet Vaccination Records

`GET /api/pets/{id}/vaccinations`

Returns all `VaccinationRecordDTO` entries for the specified pet, or `404 Not Found` (`ErrorResponse`) if the pet does not exist.

```json
[
  {
    "id": 2,
    "vaccineName": "5-in-1 DHPP",
    "vaccinationDate": "2026-06-15",
    "petId": 1
  }
]
```

### 13. List Owners & Owner Detail

- `GET /api/owners` → `200 OK` returning `List<OwnerDTO>` (`id`, `firstName`, `lastName`, `phoneNumber`, `petCount`)
- `GET /api/owners/{id}` → `200 OK` returning `OwnerDetailDTO` (`id`, `firstName`, `lastName`, `phoneNumber`, `pets: PetDTO[]`), or `404 Not Found` (`ErrorResponse`)

### 14. List Clinic Veterinarians

- `GET /api/veterinarians` → `200 OK` returning `List<VeterinarianDTO>` (`id`, `firstName`, `lastName`, `specialization`, `licenseNumber`)

### 15. List Appointments & Lookup by ID or Pet

- `GET /api/appointments` → `200 OK` returning `List<AppointmentDTO>`
- `GET /api/appointments/{id}` → `200 OK` returning `AppointmentDTO`, or `404 Not Found` (`ErrorResponse`)
- `GET /api/appointments/pet/{petId}` → `200 OK` returning `List<AppointmentDTO>` for the specified pet, or `404 Not Found` if `petId` does not exist

---

## Week 14 Owner CRUD & Atomic Business Workflows (F2)

### 16. Create, Update, Patch, and Delete Owners (`/api/owners`)

- **`POST /api/owners`** (`OwnerUpsertRequest`: `firstName`, `lastName`, `phoneNumber` 7–20 chars) → `201 Created` + `Location: /api/owners/{id}` + `OwnerDTO`, or `400 Bad Request` (`ErrorResponse` with `errors[]`).
- **`PUT /api/owners/{id}`** (`OwnerUpsertRequest`: full replacement of all three owner fields) → `200 OK` + `OwnerDTO`, `400 Bad Request`, or `404 Not Found`.
- **`PATCH /api/owners/{id}`** (`PatchOwnerRequest`: updates only non-null fields) → `200 OK` + `OwnerDTO`, `400 Bad Request`, or `404 Not Found`.
- **`DELETE /api/owners/{id}`** → `204 No Content` (empty body) when owner has no pets; **`409 Conflict`** if the owner still has registered pets (`fk_pet_owner ON DELETE RESTRICT` policy); `404 Not Found` if missing.

### 17. Book Clinic Appointment (Server-Priced & Pessimistically Locked)

`POST /api/appointments/book`

- **Request Body (`BookAppointmentRequest`):** `{ "petId": 2, "veterinarianId": 1, "appointmentDate": "2026-12-23T11:00:00", "reasonForVisit": "Annual checkup & vaccine", "urgent": true }`
  - Client **cannot** supply `consultationFee` or `status`; the server derives base fee from veterinarian specialization (`500.00`–`700.00`), adds `250.00` when `urgent=true`, sets `status="SCHEDULED"`, locks `Veterinarian` (`SELECT ... FOR UPDATE`), enforces daily vet capacity (`<= 5` scheduled/day) and no exact-slot double-booking.
- **Responses:** `201 Created` (`Location` + `AppointmentDTO`), `400 Bad Request`, `404 Not Found` (`petId` or `veterinarianId`), `409 Conflict` (double-booked or over daily capacity).

### 18. Complete Visit & Record Administered Vaccine (Atomic 2-Table Workflow)

`POST /api/appointments/{id}/complete-visit`

- **Request Body (`CompleteVisitRequest`):** `{ "vaccineName": "FVRCP Live", "vaccinationDate": "2026-12-23" }`
- **Atomic Transaction Behavior:** Inside a single `@Transactional` service boundary:
  1. Locks the `appointment` row (`SELECT ... FOR UPDATE`) and verifies `status == 'SCHEDULED'`.
  2. **Write 1:** Conditional `UPDATE appointment SET status = 'COMPLETED', consultation_fee = consultation_fee + 350.00 WHERE id = :id AND status = 'SCHEDULED'` (verifies `changedRows == 1`).
  3. **Write 2:** Inserts `vaccination_record` for `appointment.pet_id`.
  4. **Rollback Guarantee:** If Write 2 fails (e.g., duplicate `(pet_id, vaccine_name, vaccination_date)` violating `uk_pet_vaccine_date`), the runtime exception rolls back Write 1 completely and returns `409 Conflict`.
- **Responses:** `200 OK` (`AppointmentDTO`), `400 Bad Request`, `404 Not Found`, `409 Conflict` (non-`SCHEDULED` status or duplicate vaccine rollback).

### 19. Cancel Scheduled Appointment

`PATCH /api/appointments/{id}/cancel`

- **Responses:** `200 OK` (`AppointmentDTO` with `status="CANCELLED"`), `404 Not Found`, `409 Conflict` (if already `COMPLETED` or `CANCELLED`).

---

## Week 15 Authentication, CSRF & Reports (F3)

All `/api/pets/**`, `/api/owners/**`, `/api/appointments/**`, `/api/veterinarians`, `/api/reports/**`, and `/api/auth/me` endpoints now require an authenticated `HttpSession` (`401 Unauthorized` JSON when anonymous), and all mutating requests (`POST`, `PUT`, `PATCH`, `DELETE`) require a valid `X-CSRF-TOKEN` header (`403 Forbidden` JSON when missing or invalid).

### 20. Fetch CSRF Token

`GET /api/auth/csrf` *(public)*

- **Response (`200 OK`):** `{ "headerName": "X-CSRF-TOKEN", "parameterName": "_csrf", "token": "..." }`

### 21. Session Sign-In & Sign-Out

- **`POST /api/auth/login`** *(CSRF-protected)* — Request `{ "username": "...", "password": "..." }` → `200 OK` `CurrentUserDTO` (`id`, `username`, `displayName`, `role`, `ownerId`; never returns `passwordHash`) or `401 Unauthorized` `ErrorResponse`. Rotates session ID and CSRF token on success.
- **`POST /api/auth/logout`** *(CSRF-protected)* → `200 OK` `{ "message": "Signed out successfully." }`, invalidating the server `HttpSession` (subsequent requests carrying the prior `JSESSIONID` return `401 Unauthorized`).
- **`GET /api/auth/me`** *(authenticated)* → `200 OK` `CurrentUserDTO` or `401 Unauthorized` `ErrorResponse`.

### 22. Veterinarian Workload Report (`ROLE_MANAGER`, `ROLE_READER`)

`GET /api/reports/workload`

- **Responses:** `200 OK` `List<VeterinarianWorkloadDTO>`, `401 Unauthorized` (anonymous), `403 Forbidden` (`ROLE_OWNER`).

### 23. Health & Database Readiness Probe (F5)

`GET /api/health` *(public)*

- **Responses:**
  - `200 OK`: `{ "status": "UP", "database": "UP" }` when MySQL responds to `SELECT 1`
  - `503 Service Unavailable`: `{ "status": "DEGRADED", "database": "DOWN" }` when database connectivity fails
- Exposes zero JDBC URLs, credentials, or internal environment details.
