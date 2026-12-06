# WebDev 2 — Week 8 Lab: Database-Backed CRUD Application

**Course:** WEBDEV2  
**Week:** 8 (Midterm)  
**Student:** geoxify (`geoffbenedict.carino@lorma.edu`)  
**Repository:** `https://github.com/geoxify/webdev2`  
**Branch:** `week8` (branched from `week7`)  
**Database:** MySQL (`jdbc:mysql://localhost:3306/webdev2_week8`)  

> **Environment Note:** Local MySQL server on this workstation listens on port `3306` (same port used in Week 7's `webdev2_lab7` configuration) instead of `3307`. All SQL logging properties (`spring.jpa.show-sql=true` and `logging.level.org.hibernate.SQL=DEBUG`) are enabled in `src/main/resources/application.properties`.

---

## Task 1 — Create the Repository Interface

### `PetRepository.java` (Initial Task 1 Declaration)

```java
package com.example.webdev2.repository;

import com.example.webdev2.model.Pet;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link Pet} entities.
 */
public interface PetRepository extends JpaRepository<Pet, Long> {
}
```

### Smoke-Test Output (`PetDataSeeder` + MySQL CLI)

`PetDataSeeder` (`CommandLineRunner`) seeds six clinic pets inspired by `infoman1_vetclinic` when `pet` is empty and executes `petRepository.findAll()` with zero custom SQL:

```text
2026-12-06T18:35:59.038+08:00  INFO 28344 --- [webdev2] [           main] c.example.webdev2.runner.PetDataSeeder   : Seeded 6 clinic pets into webdev2_week8.
2026-12-06T18:35:59.060+08:00 DEBUG 28344 --- [webdev2] [           main] org.hibernate.SQL                        : select p1_0.id,p1_0.breed,p1_0.microchip_number,p1_0.name,p1_0.species from pet p1_0
2026-12-06T18:35:59.075+08:00  INFO 28344 --- [webdev2] [           main] c.example.webdev2.runner.PetDataSeeder   : Task 1 Smoke Test — petRepository.findAll() returned 6 records: [Pet{id=1, microchipNumber='MC-2026-001', name='Bantay', species='Dog', breed='Aspin'}, Pet{id=2, microchipNumber='MC-2026-002', name='Luna', species='Cat', breed='Siamese'}, Pet{id=3, microchipNumber='MC-2026-003', name='Milo', species='Dog', breed='Golden Retriever'}, Pet{id=4, microchipNumber='MC-2026-004', name='Coco', species='Parrot', breed='African Grey'}, Pet{id=5, microchipNumber='MC-2026-005', name='Max', species='Dog', breed='Beagle'}, Pet{id=6, microchipNumber='MC-2026-006', name='Bella', species='Cat', breed='Persian'}]
```

MySQL CLI verification (`DESCRIBE pet;` and `SELECT * FROM pet;`):

```text
Field             Type          Null  Key  Default  Extra
id                bigint        NO    PRI  NULL     auto_increment
breed             varchar(255)  YES        NULL
microchip_number  varchar(255)  NO    UNI  NULL
name              varchar(255)  YES        NULL
species           varchar(255)  YES        NULL

id  breed             microchip_number  name    species
1   Aspin             MC-2026-001       Bantay  Dog
2   Siamese           MC-2026-002       Luna    Cat
3   Golden Retriever  MC-2026-003       Milo    Dog
4   African Grey      MC-2026-004       Coco    Parrot
5   Beagle            MC-2026-005       Max     Dog
6   Persian           MC-2026-006       Bella   Cat
```

---

## Task 2 — Full CRUD via Service Layer and REST Controller

### Key Snippets: `PetService.java`

```java
@Service
public class PetService {

    private final PetRepository petRepository;

    public PetService(PetRepository petRepository) {
        this.petRepository = petRepository;
    }

    public Pet registerPet(Pet p) {
        if (p == null || p.getMicrochipNumber() == null || p.getMicrochipNumber().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "microchipNumber is required");
        }
        p.setId(null);
        return petRepository.save(p);
    }

    public List<Pet> getAllPets() {
        return petRepository.findAll();
    }

    public Pet getPetById(Long id) {
        return petRepository.findById(id).orElseThrow(() -> new PetNotFoundException(id));
    }

    public Pet updatePet(Long id, Pet updated) {
        Pet current = getPetById(id);
        if (updated == null || updated.getMicrochipNumber() == null || updated.getMicrochipNumber().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "microchipNumber is required");
        }
        current.setMicrochipNumber(updated.getMicrochipNumber());
        current.setName(updated.getName());
        current.setSpecies(updated.getSpecies());
        current.setBreed(updated.getBreed());
        return petRepository.save(current);
    }

    public void removePet(Long id) {
        if (!petRepository.existsById(id)) {
            throw new PetNotFoundException(id);
        }
        petRepository.deleteById(id);
    }
}
```

### Key Snippets: `PetController.java`

```java
@RestController
@RequestMapping("/api/pets")
public class PetController {

    private final PetService petService;

    public PetController(PetService petService) {
        this.petService = petService;
    }

    @PostMapping
    public ResponseEntity<Pet> registerPet(@RequestBody Pet pet) {
        Pet created = petService.registerPet(pet);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<List<Pet>> getAllPets() {
        return ResponseEntity.ok(petService.getAllPets());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Pet> getPetById(@PathVariable Long id) {
        return ResponseEntity.ok(petService.getPetById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Pet> updatePet(@PathVariable Long id, @RequestBody Pet pet) {
        return ResponseEntity.ok(petService.updatePet(id, pet));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> removePet(@PathVariable Long id) {
        petService.removePet(id);
        return ResponseEntity.noContent().build();
    }
}
```

### Live Request/Response Samples (All 5 Operations)

1. **`POST /api/pets`** (`201 Created`)
   - Request body:
     ```json
     {"microchipNumber":"MC-2026-099","name":"Oreo","species":"Cat","breed":"Tuxedo"}
     ```
   - Response (`201`):
     ```json
     {"microchipNumber":"MC-2026-099","name":"Oreo","species":"Cat","breed":"Tuxedo","id":16}
     ```

2. **`GET /api/pets`** (`200 OK`)
   - Response (`200`):
     ```json
     [{"microchipNumber":"MC-2026-001","name":"Bantay","species":"Dog","breed":"Aspin","id":1},{"microchipNumber":"MC-2026-002","name":"Luna","species":"Cat","breed":"Siamese","id":2},{"microchipNumber":"MC-2026-003","name":"Milo","species":"Dog","breed":"Golden Retriever","id":3},{"microchipNumber":"MC-2026-004","name":"Coco","species":"Parrot","breed":"African Grey","id":4},{"microchipNumber":"MC-2026-005","name":"Max","species":"Dog","breed":"Beagle","id":5},{"microchipNumber":"MC-2026-006","name":"Bella","species":"Cat","breed":"Persian","id":6}]
     ```

3. **`GET /api/pets/{id}`** (`200 OK` when present; `404 Not Found` when absent)
   - `GET /api/pets/16` (`200`):
     ```json
     {"microchipNumber":"MC-2026-099","name":"Oreo","species":"Cat","breed":"Tuxedo","id":16}
     ```
   - `GET /api/pets/999` (`404`):
     ```json
     {"timestamp":"2026-12-06T10:39:26.222Z","status":404,"error":"Not Found","path":"/api/pets/999"}
     ```

4. **`PUT /api/pets/{id}`** (`200 OK`)
   - Request (`PUT /api/pets/16`):
     ```json
     {"microchipNumber":"MC-2026-099","name":"Oreo Updated","species":"Cat","breed":"Domestic Shorthair"}
     ```
   - Response (`200`):
     ```json
     {"microchipNumber":"MC-2026-099","name":"Oreo Updated","species":"Cat","breed":"Domestic Shorthair","id":16}
     ```

5. **`DELETE /api/pets/{id}`** (`204 No Content`)
   - Request: `DELETE /api/pets/16`
   - Response: HTTP `204 No Content` (empty body); subsequent `GET /api/pets/16` returns `404 Not Found`.

---

## Task 3 — Derived & Custom JPQL Query Methods

### Updated `PetRepository.java`

```java
package com.example.webdev2.repository;

import com.example.webdev2.model.Pet;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

/**
 * Spring Data JPA repository for {@link Pet} entities.
 */
public interface PetRepository extends JpaRepository<Pet, Long> {

    List<Pet> findBySpeciesIgnoreCase(String species);

    List<Pet> findByNameContainingIgnoreCase(String keyword);

    @Query("SELECT DISTINCT p.species FROM Pet p")
    List<String> findAllSpecies();
}
```

### Sample JSON Responses

1. **`GET /api/pets/species?name=Dog`** (`200 OK`)
   ```json
   [{"microchipNumber":"MC-2026-001","name":"Bantay","species":"Dog","breed":"Aspin","id":1},{"microchipNumber":"MC-2026-003","name":"Milo","species":"Dog","breed":"Golden Retriever","id":3},{"microchipNumber":"MC-2026-005","name":"Max","species":"Dog","breed":"Beagle","id":5}]
   ```

2. **`GET /api/pets/search?keyword=lu`** (`200 OK`)
   ```json
   [{"microchipNumber":"MC-2026-002","name":"Luna","species":"Cat","breed":"Siamese","id":2}]
   ```

3. **`GET /api/pets/species-list`** (`200 OK`)
   ```json
   ["Dog","Cat","Parrot"]
   ```

---

## Task 4 — `@Transactional` and Rollback Verification

### `batchRegister` Method in `PetService.java`

```java
@Transactional
public void batchRegister(List<Pet> pets) {
    for (Pet p : pets) {
        petRepository.save(p);
    }
}
```

### Observed Failure & Rollback Evidence

Sending `POST /api/pets/batch` with two pets sharing `microchipNumber: "MC-DUP-777"` (`Rocky` and `RockyClone`) returned HTTP `500 Internal Server Error` and emitted the following Hibernate SQL log and JDBC exception:

```text
2026-12-06T18:39:26.345+08:00 DEBUG 24772 --- [webdev2] [nio-8080-exec-8] org.hibernate.SQL                        : insert into pet (breed,microchip_number,name,species) values (?,?,?,?)
Hibernate: insert into pet (breed,microchip_number,name,species) values (?,?,?,?)
2026-12-06T18:39:26.347+08:00 DEBUG 24772 --- [webdev2] [nio-8080-exec-8] org.hibernate.SQL                        : insert into pet (breed,microchip_number,name,species) values (?,?,?,?)
Hibernate: insert into pet (breed,microchip_number,name,species) values (?,?,?,?)
2026-12-06T18:39:26.349+08:00  WARN 24772 --- [webdev2] [nio-8080-exec-8] org.hibernate.orm.jdbc.error             : HHH000247: ErrorCode: 1062, SQLState: 23000
2026-12-06T18:39:26.349+08:00  WARN 24772 --- [webdev2] [nio-8080-exec-8] org.hibernate.orm.jdbc.error             : Duplicate entry 'MC-DUP-777' for key 'pet.UKk92of6wx70ej50626uc0vvdm7'
2026-12-06T18:39:26.352+08:00 ERROR 24772 --- [webdev2] [nio-8080-exec-8] o.a.c.c.C.[.[.[/].[dispatcherServlet]    : Servlet.service() for servlet [dispatcherServlet] in context with path [] threw exception [Request processing failed: org.springframework.dao.DataIntegrityViolationException: could not execute statement [Duplicate entry 'MC-DUP-777' for key 'pet.UKk92of6wx70ej50626uc0vvdm7'] ...] with root cause

java.sql.SQLIntegrityConstraintViolationException: Duplicate entry 'MC-DUP-777' for key 'pet.UKk92of6wx70ej50626uc0vvdm7'
```

Querying MySQL immediately afterward (`USE webdev2_week8; SELECT * FROM pet;`) confirmed **zero rows from the failed batch were saved**:

```text
id  breed             microchip_number  name    species
1   Aspin             MC-2026-001       Bantay  Dog
2   Siamese           MC-2026-002       Luna    Cat
3   Golden Retriever  MC-2026-003       Milo    Dog
4   African Grey      MC-2026-004       Coco    Parrot
5   Beagle            MC-2026-005       Max     Dog
6   Persian           MC-2026-006       Bella   Cat
```

### Written Explanation

Because `batchRegister` is annotated with `@Transactional`, Spring opens a single database transaction when the method begins. The first `petRepository.save(p)` executes `insert into pet ...` within that uncommitted transaction (`IDENTITY` generation requires immediate `INSERT`), and the second `save(p)` executes a second `insert into pet ...` that violates MySQL's `UNIQUE` index on `microchip_number` (`ErrorCode: 1062`), throwing `DataIntegrityViolationException` (an unchecked `RuntimeException`). Spring's `TransactionInterceptor` intercepts the runtime exception and rolls back the entire transaction, discarding the first insert (`Rocky`) as well so the database remains completely atomic.

---

## Task 5 — Debugging a Persistence Error

### Identified Defects in the Broken Snippet

1. **Missing `@GeneratedValue` on `@Id private Long id;`:** Because no primary-key generation strategy is configured and `new Pet()` leaves `id == null`, Hibernate cannot assign a primary key before `persist()`.
2. **`p.setMicrochipNumber(null)` violates `@Column(unique = true, nullable = false)`:** Passing `null` for `microchipNumber` violates the `NOT NULL` constraint on `pet.microchip_number` (and bypasses service-level input validation).
3. **Missing `species` (and `breed`) fields on `Pet`:** Omitting `species` removes the `species` column from the entity mapping and breaks `findBySpeciesIgnoreCase` and `SELECT DISTINCT p.species FROM Pet p`.
4. **Missing getters/setters and no-argument constructor in the snippet:** JPA requires a public/protected no-arg constructor, and service/JSON serialization rely on getters and setters.

### Three-Step Debugging Process (Stack Trace -> SQL Log -> Fix)

1. **Step 1 — Stack Trace Analysis (Reproduced Stage 1: Missing `@GeneratedValue`):**
   Running `petRepository.save(p)` with `@GeneratedValue` removed produced:
   ```text
   org.springframework.orm.jpa.JpaSystemException: Identifier of entity 'com.example.webdev2.model.Pet' must be manually assigned before calling 'persist()'
   ...
   Caused by: org.hibernate.id.IdentifierGenerationException: Identifier of entity 'com.example.webdev2.model.Pet' must be manually assigned before calling 'persist()'
       at org.hibernate.event.internal.AbstractSaveEventListener.performSave(AbstractSaveEventListener.java:217)
   ```
   **SQL Log Observation:** **No `INSERT` SQL appeared in the log** at all for the `save(p)` call because Hibernate aborted inside `AbstractSaveEventListener.performSave` prior to issuing any JDBC statement.

2. **Step 2 — SQL Log & Constraint Trace (Reproduced Stage 2: `microchipNumber = null`):**
   After restoring `@GeneratedValue(strategy = GenerationType.IDENTITY)`, re-running `p.setMicrochipNumber(null); petRepository.save(p);` produced an `INSERT` in the SQL log followed by a MySQL constraint error:
   ```text
   2026-12-06T18:40:30.475+08:00 DEBUG 7556 --- [webdev2] [           main] org.hibernate.SQL                        : insert into pet (breed,microchip_number,name,species) values (?,?,?,?)
   Hibernate: insert into pet (breed,microchip_number,name,species) values (?,?,?,?)
   2026-12-06T18:40:30.899+08:00  WARN 7556 --- [webdev2] [           main] org.hibernate.orm.jdbc.error             : HHH000247: ErrorCode: 1048, SQLState: 23000
   2026-12-06T18:40:30.900+08:00  WARN 7556 --- [webdev2] [           main] org.hibernate.orm.jdbc.error             : Column 'microchip_number' cannot be null
   org.springframework.dao.DataIntegrityViolationException: could not execute statement [Column 'microchip_number' cannot be null] [insert into pet (breed,microchip_number,name,species) values (?,?,?,?)]; constraint [microchip_number]
   ```
   Here the SQL log confirmed Hibernate generated the `INSERT` statement, and MySQL rejected `null` for `microchip_number` (`ErrorCode: 1048`).

3. **Step 3 — Applied Fixes:**
   - Added `@GeneratedValue(strategy = GenerationType.IDENTITY)` to `Pet.id`.
   - Restored `species` and `breed` fields, no-argument constructor, convenience constructor, and getters/setters on `Pet`.
   - Enforced non-null/non-blank `microchipNumber` in `PetService.registerPet` (returning `400 Bad Request` on invalid input) and supplied valid non-null `microchipNumber` values when saving.

### Fixed `Pet` Entity and Service Snippet

```java
@Entity
@Table(name = "pet")
public class Pet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String microchipNumber;

    private String name;

    private String species;

    private String breed;

    public Pet() {
    }

    public Pet(String microchipNumber, String name, String species, String breed) {
        this.microchipNumber = microchipNumber;
        this.name = name;
        this.species = species;
        this.breed = breed;
    }

    // getters, setters, and toString()
}
```

```java
public Pet registerPet(Pet p) {
    if (p == null || p.getMicrochipNumber() == null || p.getMicrochipNumber().isBlank()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "microchipNumber is required");
    }
    p.setId(null);
    return petRepository.save(p);
}
```

---

## Automated Test Verification

Executed `./mvnw.cmd test` against MySQL (`webdev2_week8`):
- `PetRepositoryTest` (2 tests): passed
- `PetCrudIntegrationTest` (2 tests): passed
- `PetBatchTransactionTest` (1 test): passed
- `TaskControllerTest`, `TaskServiceTest`, `TaskValidationTest` (20 tests): passed
- **Total:** 25/25 tests passed, 0 failures, 0 errors.
