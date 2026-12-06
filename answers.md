# Lab 11 — Answer Template

**Course:** Web Development 2 &nbsp;|&nbsp; **Week:** 11 &nbsp;|&nbsp; **Lab:** Capstone Milestone 3

> **Instructions:** Fill in each section with links to your code and screenshots/recordings. Do not paste full file contents here — link to the file in your repository instead. Submit your GitHub repository URL to Moodle.

---

## Student Information

| Field | Value |
|---|---|
| Name | Geoff Benedict P. Cariño |
| Student ID | 2511028 |
| GitHub Repository URL | https://github.com/geoxify/webdev2 |
| Branch (if not `main`) | `week11` |

---

## Task 1 — Input Validation on DTOs

**DTO files with annotations** *(link to files in your repo)*:

- `CreatePetRequest.java`: https://github.com/geoxify/webdev2/blob/week11/src/main/java/com/example/webdev2/dto/CreatePetRequest.java
- `UpdatePetRequest.java`: https://github.com/geoxify/webdev2/blob/week11/src/main/java/com/example/webdev2/dto/UpdatePetRequest.java
- `EnrollmentController.java` (`EnrollmentRequest`): https://github.com/geoxify/webdev2/blob/week11/src/main/java/com/example/webdev2/controller/EnrollmentController.java

**Evidence of 400 response for missing field:**

> Paste the JSON response body you received when you sent a POST with a missing required field (`microchipNumber` omitted):

```json
{
  "status": 400,
  "message": "Validation failed: microchipNumber: microchipNumber is required",
  "timestamp": "2026-12-06T11:10:13.207386500Z",
  "errors": [
    {
      "field": "microchipNumber",
      "message": "microchipNumber is required"
    }
  ]
}
```

---

## Task 2 — Global Exception Handler

**Files created:**

- `GlobalExceptionHandler.java`: https://github.com/geoxify/webdev2/blob/week11/src/main/java/com/example/webdev2/exception/GlobalExceptionHandler.java
- `ErrorResponse.java`: https://github.com/geoxify/webdev2/blob/week11/src/main/java/com/example/webdev2/dto/ErrorResponse.java
- `ResourceNotFoundException.java`: https://github.com/geoxify/webdev2/blob/week11/src/main/java/com/example/webdev2/exception/ResourceNotFoundException.java

**Evidence — 404 response:**

> Paste the response body for a GET request to a non-existent ID (`GET /api/pets/999999`):

```json
{
  "status": 404,
  "message": "Pet with ID 999999 was not found.",
  "timestamp": "2026-12-06T11:10:07.757037100Z",
  "errors": null
}
```

**Evidence — 400 response with field errors:**

> Paste the response body for a POST with an invalid body (`{"microchipNumber":"","name":"","species":"","age":-2}`), showing the `errors` array:

```json
{
  "status": 400,
  "message": "Validation failed: name: name is required; microchipNumber: microchipNumber is required; age: age must be zero or positive; microchipNumber: microchipNumber must be between 3 and 50 characters; species: species is required",
  "timestamp": "2026-12-06T11:10:13.234199800Z",
  "errors": [
    {
      "field": "name",
      "message": "name is required"
    },
    {
      "field": "microchipNumber",
      "message": "microchipNumber is required"
    },
    {
      "field": "age",
      "message": "age must be zero or positive"
    },
    {
      "field": "microchipNumber",
      "message": "microchipNumber must be between 3 and 50 characters"
    },
    {
      "field": "species",
      "message": "species is required"
    }
  ]
}
```

---

## Task 3 — CORS Configuration

**File created:**

- `WebConfig.java`: https://github.com/geoxify/webdev2/blob/week11/src/main/java/com/example/webdev2/config/WebConfig.java

**Evidence — CORS headers present:**

> Paste the curl output or describe the browser Network tab result showing `Access-Control-Allow-Origin`:

```text
$ curl.exe -s -i -X OPTIONS http://localhost:8080/api/pets -H "Origin: http://localhost:3000" -H "Access-Control-Request-Method: POST"
HTTP/1.1 200 
Vary: Origin
Vary: Access-Control-Request-Method
Vary: Access-Control-Request-Headers
Access-Control-Allow-Origin: http://localhost:3000
Access-Control-Allow-Methods: GET,POST,PUT,PATCH,DELETE,OPTIONS
Access-Control-Allow-Credentials: true
Access-Control-Max-Age: 1800
Allow: GET, HEAD, POST, PUT, DELETE, OPTIONS, PATCH
Content-Length: 0
Date: Sun, 06 Dec 2026 11:10:07 GMT
```

---

## Task 4 — Pagination and Filtering

**Files updated:**

- Repository method added: https://github.com/geoxify/webdev2/blob/week11/src/main/java/com/example/webdev2/repository/PetRepository.java (`Page<Pet> findBySpeciesIgnoreCase(String species, Pageable pageable)`)
- Service method updated: https://github.com/geoxify/webdev2/blob/week11/src/main/java/com/example/webdev2/service/PetService.java (`findAll(int page, int size, String sort, String direction, String species)`)
- Controller method updated: https://github.com/geoxify/webdev2/blob/week11/src/main/java/com/example/webdev2/controller/PetController.java (`GET /api/pets`)

**Evidence — paginated response:**

> Paste the JSON response for `GET /api/pets?page=0&size=5&sort=name,asc`:

```json
{
  "content": [
    {"id":1,"microchipNumber":"MC-2026-001","name":"Bantay","species":"Dog","breed":"Aspin","age":null,"ownerId":null},
    {"id":6,"microchipNumber":"MC-2026-006","name":"Bella","species":"Cat","breed":"Persian","age":null,"ownerId":null},
    {"id":4,"microchipNumber":"MC-2026-004","name":"Coco","species":"Parrot","breed":"African Grey","age":null,"ownerId":null},
    {"id":2,"microchipNumber":"MC-2026-002","name":"Luna","species":"Cat","breed":"Siamese","age":null,"ownerId":null},
    {"id":5,"microchipNumber":"MC-2026-005","name":"Max","species":"Dog","breed":"Beagle","age":null,"ownerId":null}
  ],
  "empty": false,
  "first": true,
  "last": false,
  "number": 0,
  "numberOfElements": 5,
  "pageable": {
    "offset": 0,
    "pageNumber": 0,
    "pageSize": 5,
    "paged": true,
    "sort": {"empty":false,"sorted":true,"unsorted":false},
    "unpaged": false
  },
  "size": 5,
  "sort": {"empty":false,"sorted":true,"unsorted":false},
  "totalElements": 6,
  "totalPages": 2
}
```

**Evidence — filtered response:**

> Paste the JSON response for `GET /api/pets?species=Dog`:

```json
{
  "content": [
    {"id":1,"microchipNumber":"MC-2026-001","name":"Bantay","species":"Dog","breed":"Aspin","age":null,"ownerId":null},
    {"id":3,"microchipNumber":"MC-2026-003","name":"Milo","species":"Dog","breed":"Golden Retriever","age":null,"ownerId":null},
    {"id":5,"microchipNumber":"MC-2026-005","name":"Max","species":"Dog","breed":"Beagle","age":null,"ownerId":null}
  ],
  "empty": false,
  "first": true,
  "last": true,
  "number": 0,
  "numberOfElements": 3,
  "pageable": {
    "offset": 0,
    "pageNumber": 0,
    "pageSize": 20,
    "paged": true,
    "sort": {"empty":false,"sorted":false,"unsorted":true},
    "unpaged": false
  },
  "size": 20,
  "sort": {"empty":false,"sorted":false,"unsorted":true},
  "totalElements": 3,
  "totalPages": 1
}
```

**Evidence — max size cap:**

> What response did you get when you requested `?size=999`? What was the actual page size in the metadata?

```text
Requesting GET /api/pets?size=999 returned HTTP 200 OK with metadata "size": 100 and "pageable.pageSize": 100 (capped at PetService.MAX_PAGE_SIZE = 100 instead of 999), with totalElements: 6 and totalPages: 1.
```

---

## Task 5 — Documentation and Test Collection

**Files committed:**

- `API.md` location in repo: https://github.com/geoxify/webdev2/blob/week11/API.md
- `api_tests.json` location in repo: https://github.com/geoxify/webdev2/blob/week11/api_tests.json

**Test collection run evidence:**

> Paste a screenshot link or describe the test run result (e.g., "5/5 requests passed"):

```text
Verified all 46/46 JUnit 5 / MockMvc tests passing via `./mvnw test` (including `Lab11Milestone3Test`, `PetRestApiMilestone3Test`, and `PetCrudIntegrationTest`) and verified live HTTP responses against `http://localhost:8080` for POST (201), GET (200), PUT (200), PATCH (200), DELETE (204), 400 validation errors, 404 not found, OPTIONS CORS preflight, pagination (`?page=0&size=5&sort=name,asc`), species filtering (`?species=Dog`), and max size cap (`?size=999`).
```

**List the requests in your collection:**

| Request name | Method | Path | Expected status |
|---|---|---|---|
| 1. Create Pet (Happy Path - 201) | POST | `/api/pets` | 201 |
| 2. List Pets Paginated & Sorted (200) | GET | `/api/pets?page=0&size=5&sort=name,asc` | 200 |
| 3. List Pets Filtered by Species (200) | GET | `/api/pets?species=Dog` | 200 |
| 4. List Pets Max Size Cap (size=999 -> 100) | GET | `/api/pets?size=999` | 200 |
| 5. Get Pet by ID (Happy Path - 200) | GET | `/api/pets/{{createdPetId}}` | 200 |
| 6. Replace Pet via PUT (Happy Path - 200) | PUT | `/api/pets/{{createdPetId}}` | 200 |
| 7. Partial Update Pet via PATCH (Happy Path - 200) | PATCH | `/api/pets/{{createdPetId}}` | 200 |
| 8. Get Pets by Species Endpoint (200) | GET | `/api/pets/species?name=Dog` | 200 |
| 9. Search Pets by Name (200) | GET | `/api/pets/search?keyword=Luna` | 200 |
| 10. List Distinct Species (200) | GET | `/api/pets/species-list` | 200 |
| 11. Delete Pet (Happy Path - 204) | DELETE | `/api/pets/{{createdPetId}}` | 204 |
| 12. Validation Error Test (400 with errors array) | POST | `/api/pets` | 400 |
| 13. Not Found Error Test (404 ErrorResponse) | GET | `/api/pets/999999` | 404 |
| 14. CORS Preflight OPTIONS Check (200) | OPTIONS | `/api/pets` | 200 |
| 15. Batch Register Pets (Happy Path - 201) | POST | `/api/pets/batch` | 201 |
| 16. Enroll Student (Validation 400 / Not Found 404 / Happy Path 201) | POST | `/api/enrollments` | 201 |

---

## Reflection

> In 2–3 sentences: which of the five topics from Week 11 had the biggest impact on your capstone API? What surprised you most when implementing it?

Implementing the centralized `GlobalExceptionHandler` with a uniform `ErrorResponse` DTO had the biggest impact because it eliminated inconsistent empty 404 bodies and ad-hoc error maps across all endpoints, giving every failure (`400`, `404`, `409`, `500`) a predictable `{ status, message, timestamp, errors }` contract. What surprised me most was how subtle `MockMvc` / Jackson serialization details can be—such as `Page.empty()` throwing `UnsupportedOperationException` during JSON serialization in standalone tests compared to `new PageImpl<>(List.of(), PageRequest.of(0, 20), 0)`, and needing to support both `?sort=name,asc` and `?sort=name&direction=asc` cleanly in `PetService`.
