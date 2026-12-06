# WEBDEV2 — Week 10 Lab Answers

Name: Geoff Benedict P. Cariño
Student ID: 2511028
GitHub repo: https://github.com/geoxify/webdev2
Date submitted: 2026-12-06

---

## Task 1 — URL Design & Controller Skeleton

**URL design table (method, path, expected status codes):**

| HTTP Method | URL Path | Expected Status Codes |
|---|---|---|
| GET | `/api/pets` | `200` |
| GET | `/api/pets/{id}` | `200`, `404` |
| POST | `/api/pets` | `201`, `400`, `409` |
| PUT | `/api/pets/{id}` | `200`, `404`, `400`, `409` |
| PATCH | `/api/pets/{id}` | `200`, `404`, `400`, `409` |
| DELETE | `/api/pets/{id}` | `204`, `404` |

**Controller skeleton code:**
```java
package com.example.webdev2.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/pets")
public class PetController {

    @GetMapping
    public ResponseEntity<?> getAllPets() {
        return null;
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getPetById(@PathVariable Long id) {
        return null;
    }

    @PostMapping
    public ResponseEntity<?> createPet(@RequestBody Object request) {
        return null;
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updatePet(@PathVariable Long id, @RequestBody Object request) {
        return null;
    }

    @PatchMapping("/{id}")
    public ResponseEntity<?> patchPet(@PathVariable Long id, @RequestBody Object request) {
        return null;
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePet(@PathVariable Long id) {
        return null;
    }
}
```

**Evidence (screenshot filename or curl output):**
```text
$ curl.exe -i http://localhost:8080/api/pets
HTTP/1.1 200 
Content-Length: 0
Date: Sun, 06 Dec 2026 10:59:15 GMT
```

**Reflection question:**
_Why do REST URLs use plural nouns (`/api/students`) rather than verb phrases (`/api/getStudents`), and what role does the HTTP method play?_

Your answer:
REST models endpoints around **resources** (things/collections such as `/api/pets` or `/api/students`) rather than RPC actions, so plural nouns identify the target collection consistently across every operation while `{id}` identifies a single item inside that collection. The **HTTP method** (`GET`, `POST`, `PUT`, `PATCH`, `DELETE`) supplies the verb/action semantics, telling the client, server, and intermediaries (caches, proxies) whether the request is a safe read, creation, full replacement, partial update, or deletion.

---

## Task 2 — GET Endpoints — List & Get by ID

**Approach / explanation:**
`GET /api/pets` calls `petService.findAll()`, which streams all `Pet` entities through `toDTO()` and returns `ResponseEntity.ok(...)` with `200 OK` (returning an empty JSON array `[]` when no records exist, never `404`). `GET /api/pets/{id}` calls `petService.findById(id)` returning an `Optional<PetDTO>` and maps it via `.map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build())`. Unlike the `Pet` JPA entity, `PetDTO` exposes only safe scalar attributes (`id`, `microchipNumber`, `name`, `species`, `breed`, `age`, `ownerId`) and excludes JPA relationship fields and collections (`owner`, `vaccinationRecords`, `appointments`).

**`PetDTO` class code:**
```java
package com.example.webdev2.dto;

public class PetDTO {

    private Long id;
    private String microchipNumber;
    private String name;
    private String species;
    private String breed;
    private Integer age;
    private Long ownerId;

    public PetDTO() {
    }

    public PetDTO(Long id, String microchipNumber, String name, String species, String breed, Integer age, Long ownerId) {
        this.id = id;
        this.microchipNumber = microchipNumber;
        this.name = name;
        this.species = species;
        this.breed = breed;
        this.age = age;
        this.ownerId = ownerId;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getMicrochipNumber() { return microchipNumber; }
    public void setMicrochipNumber(String microchipNumber) { this.microchipNumber = microchipNumber; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getSpecies() { return species; }
    public void setSpecies(String species) { this.species = species; }

    public String getBreed() { return breed; }
    public void setBreed(String breed) { this.breed = breed; }

    public Integer getAge() { return age; }
    public void setAge(Integer age) { this.age = age; }

    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }
}
```

**`toDTO()` mapping method code:**
```java
public PetDTO toDTO(Pet pet) {
    Long ownerId = pet.getOwner() != null ? pet.getOwner().getId() : null;
    return new PetDTO(
            pet.getId(),
            pet.getMicrochipNumber(),
            pet.getName(),
            pet.getSpecies(),
            pet.getBreed(),
            pet.getAge(),
            ownerId
    );
}
```

**Evidence (screenshot filename or curl/Postman output):**
Live `curl` responses (plus `PetRestApiMilestone3Test.testGetAllReturnsEmptyArrayWhenNoRecords` verifying `200 []` when empty):
```text
=== GET /api/pets (200 [...]) ===
HTTP/1.1 200 
Content-Type: application/json
Transfer-Encoding: chunked
Date: Sun, 06 Dec 2026 11:00:52 GMT

[{"id":1,"microchipNumber":"MC-2026-001","name":"Bantay","species":"Dog","breed":"Aspin","age":null,"ownerId":null},{"id":2,"microchipNumber":"MC-2026-002","name":"Luna","species":"Cat","breed":"Siamese","age":null,"ownerId":null},{"id":3,"microchipNumber":"MC-2026-003","name":"Milo","species":"Dog","breed":"Golden Retriever","age":null,"ownerId":null},{"id":4,"microchipNumber":"MC-2026-004","name":"Coco","species":"Parrot","breed":"African Grey","age":null,"ownerId":null},{"id":5,"microchipNumber":"MC-2026-005","name":"Max","species":"Dog","breed":"Beagle","age":null,"ownerId":null},{"id":6,"microchipNumber":"MC-2026-006","name":"Bella","species":"Cat","breed":"Persian","age":null,"ownerId":null}]

=== GET /api/pets/1 (200 with body) ===
HTTP/1.1 200 
Content-Type: application/json
Transfer-Encoding: chunked
Date: Sun, 06 Dec 2026 11:00:52 GMT

{"id":1,"microchipNumber":"MC-2026-001","name":"Bantay","species":"Dog","breed":"Aspin","age":null,"ownerId":null}

=== GET /api/pets/999999 (404 Not Found) ===
HTTP/1.1 404 
Content-Length: 0
Date: Sun, 06 Dec 2026 11:00:52 GMT
```

**Reflection question:**
_What would go wrong if you returned the JPA entity directly from `@GetMapping("/{id}")` instead of a DTO?_

Your answer:
Returning a JPA entity directly can trigger **infinite JSON recursion** across bidirectional relationships (`Owner` ↔ `Pet` ↔ `Appointment`), throw **`LazyInitializationException`** when Jackson serializes `FetchType.LAZY` proxies (`owner`, `vaccinationRecords`, `appointments`) outside the transaction/session, leak internal or sensitive database fields, and tightly couple the external API contract to the database schema so any internal column or entity refactor breaks API consumers.

---

## Task 3 — POST Endpoint — Create with 201 + Location

**Approach / explanation:**
`CreatePetRequest` accepts only client-supplied creation fields (`microchipNumber`, `name`, `species`, `breed`, `age`, `ownerId`) with Jakarta Bean Validation (`@NotBlank`, `@Min(0)`) and excludes `id`. In `PetService.create()`, the request DTO is validated, checked for duplicate `microchipNumber`, mapped into a new `Pet` entity, saved via `petRepository.save(pet)`, and mapped back to `PetDTO` with `toDTO()`. In `PetController.createPet()`, the newly assigned `id` is appended to the current request URI using `ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(created.getId()).toUri()` and returned via `ResponseEntity.created(location).body(created)` (`201 Created`).

**`CreatePetRequest` class code:**
```java
package com.example.webdev2.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public class CreatePetRequest {

    @NotBlank(message = "microchipNumber is required")
    private String microchipNumber;

    @NotBlank(message = "name is required")
    private String name;

    @NotBlank(message = "species is required")
    private String species;

    private String breed;

    @Min(value = 0, message = "age must be zero or positive")
    private Integer age;

    private Long ownerId;

    public CreatePetRequest() {
    }

    public CreatePetRequest(String microchipNumber, String name, String species, String breed, Integer age, Long ownerId) {
        this.microchipNumber = microchipNumber;
        this.name = name;
        this.species = species;
        this.breed = breed;
        this.age = age;
        this.ownerId = ownerId;
    }

    public String getMicrochipNumber() { return microchipNumber; }
    public void setMicrochipNumber(String microchipNumber) { this.microchipNumber = microchipNumber; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getSpecies() { return species; }
    public void setSpecies(String species) { this.species = species; }

    public String getBreed() { return breed; }
    public void setBreed(String breed) { this.breed = breed; }

    public Integer getAge() { return age; }
    public void setAge(Integer age) { this.age = age; }

    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }
}
```

**Controller `createPet()` method code:**
```java
@PostMapping
public ResponseEntity<PetDTO> createPet(@Valid @RequestBody CreatePetRequest request) {
    PetDTO created = petService.create(request);
    URI location = ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(created.getId())
            .toUri();
    return ResponseEntity.created(location).body(created);
}
```

**Evidence (screenshot filename or curl/Postman output):**
```text
$ curl.exe -i -X POST http://localhost:8080/api/pets -H "Content-Type: application/json" -d '{"microchipNumber":"MC-CURL-2026","name":"Yuki","species":"Cat","breed":"Siamese","age":2}'
HTTP/1.1 201 
Location: http://localhost:8080/api/pets/25
Content-Type: application/json
Transfer-Encoding: chunked
Date: Sun, 06 Dec 2026 11:00:52 GMT

{"id":25,"microchipNumber":"MC-CURL-2026","name":"Yuki","species":"Cat","breed":"Siamese","age":2,"ownerId":null}
```

**Reflection question:**
_Why does the REST contract specify `201 Created` for a successful POST rather than `200 OK`, and why is the `Location` header useful to include?_

Your answer:
`201 Created` explicitly communicates that the request resulted in the creation of a new server-side resource (unlike `200 OK`, which only indicates a generic successful request). Including the `Location` header gives the client the canonical URL of the newly created resource (e.g., `http://localhost:8080/api/pets/25`) so the client can immediately fetch, update, or reference it without hardcoding or guessing URL path conventions.

---

## Task 4 — PUT, PATCH & DELETE

**Approach / explanation:**
In `PetService.update()` (for `PUT /api/pets/{id}`), the full `UpdatePetRequest` is validated for required fields and overwrites **every** updatable field on the loaded `Pet` entity (`microchipNumber`, `name`, `species`, `breed`, `age`, `owner`), returning `Optional.empty()` (`404`) if the ID does not exist. In `PetService.patch()` (for `PATCH /api/pets/{id}`), each field on `UpdatePetRequest` is checked for `!= null` and only non-null fields are applied, leaving omitted fields untouched. For `DELETE /api/pets/{id}`, `petService.deleteById(id)` returns `true` (`204 No Content`) when the record existed and was deleted, and `false` (`404 Not Found`) on subsequent calls without throwing an unhandled exception.

**`UpdatePetRequest` class code:**
```java
package com.example.webdev2.dto;

import jakarta.validation.constraints.Min;

public class UpdatePetRequest {

    private String microchipNumber;
    private String name;
    private String species;
    private String breed;

    @Min(value = 0, message = "age must be zero or positive")
    private Integer age;

    private Long ownerId;

    public UpdatePetRequest() {
    }

    public UpdatePetRequest(String microchipNumber, String name, String species, String breed, Integer age, Long ownerId) {
        this.microchipNumber = microchipNumber;
        this.name = name;
        this.species = species;
        this.breed = breed;
        this.age = age;
        this.ownerId = ownerId;
    }

    public String getMicrochipNumber() { return microchipNumber; }
    public void setMicrochipNumber(String microchipNumber) { this.microchipNumber = microchipNumber; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getSpecies() { return species; }
    public void setSpecies(String species) { this.species = species; }

    public String getBreed() { return breed; }
    public void setBreed(String breed) { this.breed = breed; }

    public Integer getAge() { return age; }
    public void setAge(Integer age) { this.age = age; }

    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }
}
```

**Controller code for PUT, PATCH, DELETE:**
```java
@PutMapping("/{id}")
public ResponseEntity<PetDTO> updatePet(@PathVariable Long id,
                                        @Valid @RequestBody UpdatePetRequest request) {
    return petService.update(id, request)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
}

@PatchMapping("/{id}")
public ResponseEntity<PetDTO> patchPet(@PathVariable Long id,
                                       @Valid @RequestBody UpdatePetRequest request) {
    return petService.patch(id, request)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
}

@DeleteMapping("/{id}")
public ResponseEntity<Void> deletePet(@PathVariable Long id) {
    return petService.deleteById(id)
            ? ResponseEntity.noContent().build()
            : ResponseEntity.notFound().build();
}
```

**Evidence (screenshot filename or curl/Postman output):**
```text
=== PUT /api/pets/25 (200 full replacement) ===
HTTP/1.1 200 
Content-Type: application/json
Transfer-Encoding: chunked
Date: Sun, 06 Dec 2026 11:00:52 GMT

{"id":25,"microchipNumber":"MC-CURL-2026","name":"Yuki Updated","species":"Cat","breed":"Ragdoll","age":3,"ownerId":null}

=== PATCH /api/pets/25 (200 partial update — only age changed from 3 to 4) ===
HTTP/1.1 200 
Content-Type: application/json
Transfer-Encoding: chunked
Date: Sun, 06 Dec 2026 11:00:52 GMT

{"id":25,"microchipNumber":"MC-CURL-2026","name":"Yuki Updated","species":"Cat","breed":"Ragdoll","age":4,"ownerId":null}

=== DELETE /api/pets/25 (204 No Content) ===
HTTP/1.1 204 
Date: Sun, 06 Dec 2026 11:00:52 GMT

=== Second DELETE /api/pets/25 (404 Not Found — idempotency verified) ===
HTTP/1.1 404 
Content-Length: 0
Date: Sun, 06 Dec 2026 11:00:52 GMT
```

**Reflection question:**
_What is the difference between `PUT` and `PATCH` in terms of what the client sends, and what must the service-layer `patch()` method do differently from `update()`?_

Your answer:
With `PUT`, the client sends a **complete representation** of the resource so every updatable field is replaced (and omitted optional fields become `null`). With `PATCH`, the client sends **only the fields to change**. Consequently, the service-layer `patch()` method must inspect each field in the request DTO for `!= null` and update only those non-null properties on the existing entity, whereas `update()` unconditionally overwrites all updatable fields.

---

## Task 5 — Full DTO Layer Audit + Capstone Milestone 3

**DTO class list (names only — confirm no entity class names appear):**
- `CreatePetRequest`
- `UpdatePetRequest`
- `PetDTO`
- `EnrollmentRequest`
- `EnrollmentResponse`

_(Verified both manually and programmatically via `PetRestApiMilestone3Test.testDtoLayerAuditNoEntitiesInRestControllers`: zero `@Entity` classes appear in any `@RestController` return type or `@RequestBody` parameter.)_

**409 Conflict scenario:**
`Pet.microchipNumber` has a business uniqueness rule (no two registered pets may share the same microchip number). `PetService.create()`, `update()`, and `patch()` check `petRepository.existsByMicrochipNumberIgnoreCase(...)` / `existsByMicrochipNumberIgnoreCaseAndIdNot(...)` and throw `DuplicateMicrochipException`, which `RestExceptionHandler` maps to `409 Conflict` with `{ "message": "..." }`.

Request:
```http
POST /api/pets
Content-Type: application/json

{"microchipNumber":"MC-CURL-2026","name":"Yuki Copy","species":"Cat","breed":"Siamese","age":1}
```

Response:
```http
HTTP/1.1 409 
Content-Type: application/json
Transfer-Encoding: chunked
Date: Sun, 06 Dec 2026 11:00:52 GMT

{"message":"A pet with microchipNumber 'MC-CURL-2026' already exists."}
```

**Capstone Milestone 3 smoke-check evidence:**
Verified both via live `curl` against `http://localhost:8080/api/pets` and via `./mvnw.cmd test` (`PetRestApiMilestone3Test` + `PetCrudIntegrationTest` — `Tests run: 40, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS`):

```text
=== 1. POST /api/pets -> 201 + Location ===
HTTP/1.1 201 
Location: http://localhost:8080/api/pets/25
{"id":25,"microchipNumber":"MC-CURL-2026","name":"Yuki","species":"Cat","breed":"Siamese","age":2,"ownerId":null}

=== 2. GET /api/pets/25 -> 200 ===
HTTP/1.1 200 
{"id":25,"microchipNumber":"MC-CURL-2026","name":"Yuki","species":"Cat","breed":"Siamese","age":2,"ownerId":null}

=== 3. PUT /api/pets/25 -> 200 ===
HTTP/1.1 200 
{"id":25,"microchipNumber":"MC-CURL-2026","name":"Yuki Updated","species":"Cat","breed":"Ragdoll","age":3,"ownerId":null}

=== 4. PATCH /api/pets/25 -> 200 (only age changed; other fields unchanged) ===
HTTP/1.1 200 
{"id":25,"microchipNumber":"MC-CURL-2026","name":"Yuki Updated","species":"Cat","breed":"Ragdoll","age":4,"ownerId":null}

=== 5. DELETE /api/pets/25 -> 204 ===
HTTP/1.1 204 

=== 6. GET /api/pets/25 -> 404 ===
HTTP/1.1 404 
Content-Length: 0
```

- [x] `POST` → `201`
- [x] `GET /{new-id}` → `200`
- [x] `PUT /{id}` → `200`
- [x] `PATCH /{id}` → `200` (other fields unchanged)
- [x] `DELETE /{id}` → `204`
- [x] `GET /{deleted-id}` → `404`

**Reflection question:**
_For one endpoint in your capstone API, state: the method, the URL, what status code it returns on success, what status code it returns when the resource is not found, and why there is no JPA entity in the controller method signature._

Your answer:
For `PetController.patchPet()`, the HTTP method is `PATCH` and the URL is `/api/pets/{id}` (`@PatchMapping("/{id}")`). It returns `200 OK` with the updated `PetDTO` JSON body when the pet is found and updated, and `404 Not Found` (empty body via `ResponseEntity.notFound().build()`) when no pet exists for `{id}`. There is no `Pet` JPA entity in either the `@RequestBody UpdatePetRequest` parameter or the `ResponseEntity<PetDTO>` return type because decoupling the API contract from persistence entities prevents clients from injecting unauthorized internal fields (like `id` or relationships), avoids lazy-loading/serialization failures, and lets the database schema evolve independently of the REST API.

---

## Self-Check

- [x] All Week 10 work on the `week10` branch (project at branch root, no `week10/` folder)
- [x] This file completed and renamed `answers.md`
- [x] No JPA entity class appears in any controller method signature
- [ ] Repository link pasted into Moodle (no files uploaded)
