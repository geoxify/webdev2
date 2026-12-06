# WEBDEV2 — Week 9 Lab Answers

Name: Geoff Benedict P. Cariño
Student ID: 2511028
GitHub repo: https://github.com/geoxify/webdev2
Date submitted: 2026-12-06

> **Environment Note:** All Week 9 work lives on the `week9` branch (created from `week8`) at the repository root and runs against MySQL (`jdbc:mysql://localhost:3306/webdev2_week9`) with `spring.jpa.show-sql=true` and `logging.level.org.hibernate.SQL=DEBUG`.

---

## Task 1 — One-to-One + One-to-Many Mappings

**Approach / explanation:**
For the bidirectional 1:1 relationship, `User` (`app_users`) is the owning side holding `@OneToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL)` and `@JoinColumn(name = "profile_id")`, while `UserProfile` (`user_profiles`) is the inverse side using `@OneToOne(mappedBy = "profile")` with `User.assignProfile(...)` keeping both references synchronized. For the bidirectional 1:N relationship, `Employee` (`employees`) is the owning side with `@ManyToOne(fetch = FetchType.LAZY)` and `@JoinColumn(name = "department_id", nullable = false)`, while `Department` (`departments`) is the inverse side using `@OneToMany(mappedBy = "department", ...)` and `addEmployee()` / `removeEmployee()` helper methods that update both `employees` and `employee.department`.

**Code / endpoint(s) used (if applicable):**
```java
// User.java (owning side of 1:1)
@OneToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
@JoinColumn(name = "profile_id")
private UserProfile profile;

public void setProfile(UserProfile profile) {
    this.profile = profile;
    if (profile != null && profile.getUser() != this) {
        profile.setUser(this);
    }
}

public void assignProfile(UserProfile profile) {
    setProfile(profile);
}

// UserProfile.java (inverse side of 1:1)
@OneToOne(mappedBy = "profile")
private User user;
```

```java
// Department.java (inverse side of 1:N; refined in Task 4 to PERSIST/MERGE)
@OneToMany(mappedBy = "department", cascade = CascadeType.ALL, orphanRemoval = true)
private List<Employee> employees = new ArrayList<>();

public void addEmployee(Employee employee) {
    employees.add(employee);
    employee.setDepartment(this);
}

public void removeEmployee(Employee employee) {
    employees.remove(employee);
    employee.setDepartment(null);
}

// Employee.java (owning side of 1:N)
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "department_id", nullable = false)
private Department department;
```

**Evidence (screenshot filename, request/response sample, or file reference in this folder):**
Running `Task1MappingTest` (`./mvnw.cmd test -Dtest=Task1MappingTest`) persisted `Department` + `Employee`s and `User` + `UserProfile`, then read linked records back via `findAll()`:
```text
Hibernate: insert into departments (location,name) values (?,?)
Hibernate: insert into employees (department_id,email,name,role) values (?,?,?,?)
Hibernate: insert into employees (department_id,email,name,role) values (?,?,?,?)
Hibernate: select d1_0.id,d1_0.location,d1_0.name from departments d1_0
Hibernate: select e1_0.id,e1_0.department_id,e1_0.email,e1_0.name,e1_0.role from employees e1_0
INFO ... Task1MappingTest : Task 1 1:N findAll departments=[Department{id=1, name='Clinic Operations', location='Building A'}], employees=[Employee{id=1, name='Alice Santos', role='Receptionist', email='alice@vetclinic.local'}, Employee{id=2, name='Marco Reyes', role='Vet Tech', email='marco@vetclinic.local'}]
Hibernate: insert into user_profiles (bio,full_name,phone_number) values (?,?,?)
Hibernate: insert into app_users (created_at,email,profile_id,username) values (?,?,?,?)
INFO ... Task1MappingTest : Task 1 1:1 saved user=User{id=2, username='geoxify_t1', email='geoff@example.com', createdAt=2026-12-06T18:49:22.937926200}, profile=UserProfile{id=1, fullName='Geoff Cariño', phoneNumber='09171234567'}
Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
```

**Reflection question:**
_Which entity owns the `Department`–`Employee` relationship and why, and what value must `mappedBy` contain?_

Your answer:
`Employee` owns the `Department`–`Employee` relationship because in a relational database the many side (`employees` table) holds the foreign key column (`department_id`), so `Employee` declares `@JoinColumn(name = "department_id", nullable = false)` and is what Hibernate reads/writes to persist the FK. On `Department`, `mappedBy` must contain `"department"` — the exact Java field name on the `Employee` entity, not the database column name (`department_id`).

---

## Task 2 — Many-to-Many Join Table + Association Entity

**Approach / explanation:**
In Part 1 (commit `0604cde`), I implemented a direct `@ManyToMany` between `Student` and `Course` using `@JoinTable(name = "student_course", joinColumns = @JoinColumn(name = "student_id"), inverseJoinColumns = @JoinColumn(name = "course_id"))` on `Student` and `mappedBy = "courses"` on `Course`. Because a direct `@ManyToMany` cannot hold relationship attributes such as `enrollmentDate` or `grade`, I replaced it in Part 2 (commit `d51ded1`) with an explicit `Enrollment` association entity containing `@ManyToOne` links to `Student` and `Course` plus `@UniqueConstraint(name = "uk_student_course", columnNames = {"student_id", "course_id"})`.

**Code / endpoint(s) used (if applicable):**
```java
// Part 1: Basic @ManyToMany with @JoinTable (commit 0604cde)
@ManyToMany(cascade = {CascadeType.PERSIST, CascadeType.MERGE})
@JoinTable(
        name = "student_course",
        joinColumns = @JoinColumn(name = "student_id"),
        inverseJoinColumns = @JoinColumn(name = "course_id")
)
private Set<Course> courses = new HashSet<>();

// Course.java (Part 1)
@ManyToMany(mappedBy = "courses")
private Set<Student> students = new HashSet<>();
```

```java
// Part 2: Enrollment.java (Association Entity with uk_student_course)
@Entity
@Table(
        name = "enrollment",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_student_course",
                columnNames = {"student_id", "course_id"}
        )
)
public class Enrollment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "enrollment_date", nullable = false)
    private LocalDate enrollmentDate;

    @Column(length = 10)
    private String grade;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;
}

// Student.java & Course.java (Part 2)
// Student: @OneToMany(mappedBy = "student", cascade = {CascadeType.PERSIST, CascadeType.MERGE}, orphanRemoval = true)
// Course:  @OneToMany(mappedBy = "course", cascade = {CascadeType.PERSIST, CascadeType.MERGE})
```
Endpoint: `POST /api/enrollments` (`EnrollmentController.enroll` -> `EnrollmentService.enroll`, returning `201 Created` on success and `409 Conflict` when `DataIntegrityViolationException` is thrown).

**Evidence (screenshot filename, request/response sample, or file reference in this folder):**
Part 1 `student_course` schema & insert SQL (`Task2JoinTableTest` + MySQL `DESCRIBE student_course`):
```text
Field       Type    Null  Key  Default  Extra
student_id  bigint  NO    PRI  NULL
course_id   bigint  NO    PRI  NULL

Hibernate: insert into student_course (student_id,course_id) values (?,?)
Hibernate: insert into student_course (student_id,course_id) values (?,?)
```

Part 2 `enrollment` schema (`DESCRIBE enrollment`) and `Task2EnrollmentTest` proving successful enroll (`201`) + rejected duplicate (`DataIntegrityViolationException` / `409 Conflict`):
```text
Field            Type         Null  Key  Default  Extra
id               bigint       NO    PRI  NULL     auto_increment
enrollment_date  date         NO         NULL
grade            varchar(10)  YES        NULL
course_id        bigint       NO    MUL  NULL
student_id       bigint       NO    MUL  NULL

Hibernate: insert into enrollment (course_id,enrollment_date,grade,student_id) values (?,?,?,?)
Hibernate: insert into enrollment (course_id,enrollment_date,grade,student_id) values (?,?,?,?)
WARN ... org.hibernate.orm.jdbc.error : HHH000247: ErrorCode: 1062, SQLState: 23000
WARN ... org.hibernate.orm.jdbc.error : Duplicate entry '2-3' for key 'enrollment.uk_student_course'
INFO ... Task2EnrollmentTest : Task 2 duplicate enrollment rejected: could not execute statement [Duplicate entry '3-4' for key 'enrollment.uk_student_course'] ... constraint [enrollment.uk_student_course]
Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
```

**Reflection question:**
_When must a many-to-many relationship be modeled as an association entity instead of a direct `@ManyToMany`, and what did the unique constraint protect in your test?_

Your answer:
A many-to-many relationship must be modeled as an association entity whenever the relationship itself carries domain attributes (such as `enrollmentDate` and `grade`), requires its own lifecycle/identity, or needs independent queries or constraints. The `uk_student_course` unique constraint on `(student_id, course_id)` prevented a student from enrolling in the same course more than once at the database level, rejecting the duplicate insert with MySQL error `1062` (`DataIntegrityViolationException`, mapped to `409 Conflict` by `EnrollmentService`).

---

## Task 3 — Fetch Strategies Experiment — LAZY vs EAGER

**Approach / explanation:**
All `@ManyToOne` and `@OneToMany` associations were configured with `FetchType.LAZY`. In `EmployeeFetchService`, I added a non-transactional method (`getDepartmentNameOutsideTransaction`) that triggers `LazyInitializationException`, then compared two fixes: (a) wrapping the service read in `@Transactional(readOnly = true)` (`getDepartmentNameTransactional`), and (b) using a single-query `JOIN FETCH` repository method (`findByIdWithDepartmentFetchJoin`, alongside an `@EntityGraph` variant `findWithDepartmentById`).

**Code / endpoint(s) used (if applicable):**
```java
// EmployeeRepository.java
@Query("SELECT e FROM Employee e JOIN FETCH e.department WHERE e.id = :id")
Optional<Employee> findByIdWithDepartmentFetchJoin(@Param("id") Long id);

@EntityGraph(attributePaths = "department")
Optional<Employee> findWithDepartmentById(Long id);

// EmployeeFetchService.java
public String getDepartmentNameOutsideTransaction(Long employeeId) {
    Employee employee = employeeRepository.findById(employeeId)
            .orElseThrow(() -> new IllegalArgumentException("Employee not found: " + employeeId));
    return employee.getDepartment().getName(); // detached proxy -> LazyInitializationException
}

@Transactional(readOnly = true)
public String getDepartmentNameTransactional(Long employeeId) {
    Employee employee = employeeRepository.findById(employeeId)
            .orElseThrow(() -> new IllegalArgumentException("Employee not found: " + employeeId));
    return employee.getDepartment().getName();
}

public String getDepartmentNameWithFetchJoin(Long employeeId) {
    Employee employee = employeeRepository.findByIdWithDepartmentFetchJoin(employeeId)
            .orElseThrow(() -> new IllegalArgumentException("Employee not found: " + employeeId));
    return employee.getDepartment().getName();
}
```

**Evidence (screenshot filename, request/response sample, or file reference in this folder):**
Stack trace and SQL log comparison from `Task3FetchStrategyTest` (with Hibernate `Statistics` enabled):
```text
=== VARIANT 1: Non-transactional LAZY read ===
Hibernate: select e1_0.id,e1_0.department_id,e1_0.email,e1_0.name,e1_0.role from employees e1_0 where e1_0.id=?
INFO ... Task3FetchStrategyTest : VARIANT 1 SQL count = 1, exception stack trace:
org.hibernate.LazyInitializationException: Could not initialize proxy [com.example.webdev2.model.Department#2] - no session
	at org.hibernate.proxy.AbstractLazyInitializer.initialize(AbstractLazyInitializer.java:178)
	at org.hibernate.proxy.AbstractLazyInitializer.getImplementation(AbstractLazyInitializer.java:348)
	...
	at com.example.webdev2.model.Department$HibernateProxy.getName(Unknown Source)
	at com.example.webdev2.service.EmployeeFetchService.getDepartmentNameOutsideTransaction(EmployeeFetchService.java:27)

=== VARIANT 2: @Transactional(readOnly = true) ===
Hibernate: select e1_0.id,e1_0.department_id,e1_0.email,e1_0.name,e1_0.role from employees e1_0 where e1_0.id=?
Hibernate: select d1_0.id,d1_0.location,d1_0.name from departments d1_0 where d1_0.id=?
INFO ... Task3FetchStrategyTest : VARIANT 2 result='Surgery Unit', SQL count = 2

=== VARIANT 3: JOIN FETCH query ===
Hibernate: select e1_0.id,e1_0.department_id,d1_0.id,d1_0.location,d1_0.name,e1_0.email,e1_0.name,e1_0.role from employees e1_0 join departments d1_0 on d1_0.id=e1_0.department_id where e1_0.id=?
INFO ... Task3FetchStrategyTest : VARIANT 3 result='Surgery Unit', SQL count = 1
```
**SQL comparison observation:** Variant 1 issued 1 `SELECT` for `employees` and failed because the repository transaction had already closed before `getDepartment().getName()` ran. `@Transactional(readOnly = true)` resolved the exception by keeping the Hibernate session open, issuing 2 separate `SELECT` statements (one for `employees`, one lazy-load for `departments`). `JOIN FETCH` loaded both entities in 1 SQL `JOIN` query even without a surrounding service transaction; blanket `EAGER` on collections is avoided because it forces extra joins/queries on every read—even when child data is unneeded—and causes N+1 queries or `MultipleBagFetchException` on list fetches.

**Reflection question:**
_What causes `LazyInitializationException`, and why is prefer-LAZY plus explicit fetch join/`@EntityGraph` preferable to marking everything EAGER?_

Your answer:
`LazyInitializationException` occurs when code accesses an uninitialized Hibernate proxy or lazy collection after the `EntityManager` / Hibernate `Session` that loaded the parent entity has closed (detached state). Defaulting associations to `FetchType.LAZY` and selectively using `JOIN FETCH` or `@EntityGraph` on the queries that actually need the related entities keeps routine queries lightweight, prevents accidental N+1 query storms, and fetches the required graph in a single predictable SQL join.

---

## Task 4 — Cascade + orphanRemoval — Safe vs. Dangerous

**Approach / explanation:**
For the `Department`–`Employee` composition relationship, I configured `Department.employees` with `cascade = {CascadeType.PERSIST, CascadeType.MERGE}` and `orphanRemoval = true` so saving a department persists new employees and removing an employee from `department.getEmployees()` via `removeEmployee()` deletes the orphaned row. For the shared `Student`–`Enrollment`–`Course` relationship, I avoided `CascadeType.REMOVE` / `CascadeType.ALL` toward `Course` (`PERSIST`/`MERGE` only on `Course.enrollments` and no cascade on `Enrollment.course`), ensuring that deleting a `Student` (and that student's `Enrollment` rows) leaves the shared `Course` intact for other enrolled students.

**Code / endpoint(s) used (if applicable):**
```java
// Safe composition case (Department.java)
@OneToMany(
        mappedBy = "department",
        fetch = FetchType.LAZY,
        cascade = {CascadeType.PERSIST, CascadeType.MERGE},
        orphanRemoval = true
)
private List<Employee> employees = new ArrayList<>();

// Shared-reference case (Student.java, Course.java, Enrollment.java)
// Student.java: cascade = {PERSIST, MERGE}, orphanRemoval = true (only removes Student's own Enrollment rows)
@OneToMany(mappedBy = "student", cascade = {CascadeType.PERSIST, CascadeType.MERGE}, orphanRemoval = true)
private List<Enrollment> enrollments = new ArrayList<>();

// Course.java: NO REMOVE / NO orphanRemoval
@OneToMany(mappedBy = "course", cascade = {CascadeType.PERSIST, CascadeType.MERGE})
private List<Enrollment> enrollments = new ArrayList<>();

// Enrollment.java: NO CascadeType.REMOVE toward shared Course
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "course_id", nullable = false)
private Course course;
```

**Evidence (screenshot filename, request/response sample, or file reference in this folder):**
Before/after database state and SQL output from `Task4CascadeOrphanTest`:
```text
Task 4(a) BEFORE removeEmployee — departments=1, employees=[Employee{id=4, name='Elena Cruz', role='Radiologist', email='elena.t4@vetclinic.local'}, Employee{id=5, name='Ben Lopez', role='Technician', email='ben.t4@vetclinic.local'}]
Hibernate: delete from employees where id=?
Task 4(a) AFTER removeEmployee — departments=1, employees=[Employee{id=4, name='Elena Cruz', role='Radiologist', email='elena.t4@vetclinic.local'}]

Task 4(b) BEFORE Student delete — courses=[Course{id=5, code='WEBDEV2-T4', title='JPA Relationships'}], students=[Student{id=4, studentNumber='2511028-S1', fullName='Geoff Student1'}, Student{id=5, studentNumber='2511028-S2', fullName='Maria Student2'}], enrollments=[Enrollment{id=5, enrollmentDate=2026-12-06, grade='1.25'}, Enrollment{id=6, enrollmentDate=2026-12-06, grade='1.50'}]
Hibernate: delete from enrollment where id=?
Hibernate: delete from students where id=?
Task 4(b) AFTER Student delete — courses=[Course{id=5, code='WEBDEV2-T4', title='JPA Relationships'}], students=[Student{id=5, studentNumber='2511028-S2', fullName='Maria Student2'}], enrollments=[Enrollment{id=6, enrollmentDate=2026-12-06, grade='1.50'}]
Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
```

**Reflection question:**
_What is the difference between `CascadeType.REMOVE` and `orphanRemoval = true`, and in which situation is each appropriate or dangerous?_

Your answer:
`CascadeType.REMOVE` propagates `EntityManager.remove(parent)` so deleting the parent entity also deletes its child entities, whereas `orphanRemoval = true` additionally deletes a child entity whenever it is detached or removed from the parent's collection (`parent.removeChild(child)` or `clear()`) even while the parent itself remains saved. `orphanRemoval = true` is appropriate for strict composition / weak entities that cannot exist independently (like `Department` -> `Employee` or `Pet` -> `VaccinationRecord`), while `CascadeType.REMOVE` (or `CascadeType.ALL`) is dangerous on shared references like `Student`–`Course` or `Enrollment` -> `Course` because deleting one student or enrollment would wipe out a shared course still referenced by other students.

---

## Task 5 — Capstone Milestone 2 — ERD to JPA Entity Model

**Approach / explanation:**
I translated the Veterinary Clinic ERD (`infoman1_vetclinic`, saved at [screenshot/task5_erd.png](screenshot/task5_erd.png)) into five JPA entities: `Owner`, `Pet`, `Veterinarian`, `Appointment`, and `VaccinationRecord`. `Owner` 1:N `Pet` places the `owner_id` FK on `Pet`; `Pet` 1:N `VaccinationRecord` models the identifying weak entity with `orphanRemoval = true`; and `Pet` M:N `Veterinarian` is resolved by the `Appointment` association entity holding `pet_id`, `veterinarian_id`, `appointment_date`, `reason_for_visit`, and `status`. All `@ManyToOne` and `@OneToMany` links use `FetchType.LAZY`, with `PERSIST`/`MERGE` cascades (and `orphanRemoval = true` only on `Pet.vaccinationRecords`) backed by `JpaRepository` interfaces and verified via `Task5CapstoneModelTest`.

### ERD Diagram & ERD-to-JPA Mapping Table

Diagram saved in repo: `screenshot/task5_erd.png`

```mermaid
erDiagram
    OWNER ||--o{ PET : "owns (1:N)"
    PET ||--o{ VACCINATION_RECORD : "has (1:N weak)"
    PET ||--o{ APPOINTMENT : "is seen in (1:N)"
    VETERINARIAN ||--o{ APPOINTMENT : "conducts (1:N)"
```

| ERD Table | JPA Entity | `@Id` Field | Relationship & Cardinality | Owning Side | FK / Join Table | Fetch & Cascade Justification |
|---|---|---|---|---|---|---|
| `owner` | `Owner` | `id` (`IDENTITY`) | `Owner` 1:N `Pet` | `Pet` | `pet.owner_id` | `LAZY` avoids loading all pets per owner; `PERSIST, MERGE` only matches `ON DELETE RESTRICT` so owner removal cannot silently delete clinic pet records |
| `pet` | `Pet` | `id` (`IDENTITY`) | `Pet` N:1 `Owner`; `Pet` 1:N `VaccinationRecord`; `Pet` 1:N `Appointment` | `Pet` (toward `Owner`) | `pet.owner_id` | `LAZY` prevents loading owner/history on catalog reads; `orphanRemoval = true` on `vaccinationRecords` enforces weak-entity `ON DELETE CASCADE` composition |
| `vaccination_record` | `VaccinationRecord` | `id` (`IDENTITY`) | `VaccinationRecord` N:1 `Pet` | `VaccinationRecord` | `vaccination_record.pet_id` + `uk_pet_vaccine_date` | `LAZY` avoids fetching `Pet` when listing vaccine rows; no `REMOVE` cascade to `Pet` because deleting one shot must not delete the pet |
| `veterinarian` | `Veterinarian` | `id` (`IDENTITY`) | `Veterinarian` 1:N `Appointment` | `Appointment` | `appointment.veterinarian_id` | `LAZY` avoids loading a vet's full calendar; `PERSIST, MERGE` only matches `ON DELETE RESTRICT` to preserve historical visits |
| `appointment` | `Appointment` | `id` (`IDENTITY`) | Resolves `Pet` M:N `Veterinarian` | `Appointment` | `appointment.pet_id`, `appointment.veterinarian_id` + `uk_pet_vet_datetime` | `LAZY` on both `@ManyToOne` sides (overriding JPA's `EAGER` default); no `REMOVE` cascade so canceling an appointment never deletes the `Pet` or `Veterinarian` |

**Code / endpoint(s) used (if applicable):**
```java
// Owner.java
@OneToMany(mappedBy = "owner", fetch = FetchType.LAZY, cascade = {CascadeType.PERSIST, CascadeType.MERGE})
private List<Pet> pets = new ArrayList<>();

// Pet.java
@JsonIgnore
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "owner_id")
private Owner owner;

@JsonIgnore
@OneToMany(mappedBy = "pet", fetch = FetchType.LAZY, cascade = {CascadeType.PERSIST, CascadeType.MERGE}, orphanRemoval = true)
private List<VaccinationRecord> vaccinationRecords = new ArrayList<>();

// Appointment.java (Association entity resolving Pet M:N Veterinarian)
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "pet_id", nullable = false)
private Pet pet;

@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "veterinarian_id", nullable = false)
private Veterinarian veterinarian;

// AppointmentRepository.java
@Query("SELECT a FROM Appointment a JOIN FETCH a.pet p JOIN FETCH p.owner JOIN FETCH a.veterinarian")
List<Appointment> findAllWithDetails();
```

**Evidence (screenshot filename, request/response sample, or file reference in this folder):**
Smoke test SQL log & output (`Task5CapstoneModelTest`) + full test suite (`./mvnw.cmd test`):
```text
Hibernate: insert into owner (first_name,last_name,phone_number) values (?,?,?)
Hibernate: insert into pet (age,breed,microchip_number,name,owner_id,species) values (?,?,?,?,?,?)
Hibernate: insert into vaccination_record (pet_id,vaccination_date,vaccine_name) values (?,?,?)
Hibernate: insert into vaccination_record (pet_id,vaccination_date,vaccine_name) values (?,?,?)
Hibernate: insert into veterinarian (first_name,last_name,license_number,specialization) values (?,?,?,?)
Hibernate: insert into appointment (appointment_date,pet_id,reason_for_visit,status,veterinarian_id) values (?,?,?,?,?)
Hibernate: select o1_0.id,o1_0.first_name,o1_0.last_name,p1_0.owner_id,p1_0.id,p1_0.age,p1_0.breed,p1_0.microchip_number,p1_0.name,p1_0.species,o1_0.phone_number from owner o1_0 left join pet p1_0 on o1_0.id=p1_0.owner_id where o1_0.id=?
Hibernate: select vr1_0.id,vr1_0.pet_id,vr1_0.vaccination_date,vr1_0.vaccine_name from vaccination_record vr1_0 where vr1_0.pet_id=?
Hibernate: select a1_0.id,a1_0.appointment_date,a1_0.pet_id,p1_0.id,p1_0.age,p1_0.breed,p1_0.microchip_number,p1_0.name,o1_0.id,o1_0.first_name,o1_0.last_name,o1_0.phone_number,p1_0.species,a1_0.reason_for_visit,a1_0.status,a1_0.veterinarian_id,v1_0.id,v1_0.first_name,v1_0.last_name,v1_0.license_number,v1_0.specialization from appointment a1_0 join pet p1_0 on p1_0.id=a1_0.pet_id join owner o1_0 on o1_0.id=p1_0.owner_id join veterinarian v1_0 on v1_0.id=a1_0.veterinarian_id
INFO ... Task5CapstoneModelTest : Task 5 Smoke Test — Owner=Owner{id=1, firstName='Geoff', lastName='Cariño', phoneNumber='09171234567'}, Pets=[Pet{id=11, microchipNumber='MC-CAP-2026-01', name='Kobe', species='Dog', breed='Shiba Inu'}], Vaccinations=[VaccinationRecord{id=2, vaccineName='5-in-1 DHPP', vaccinationDate=2026-10-01}, VaccinationRecord{id=1, vaccineName='Anti-Rabies', vaccinationDate=2026-09-15}], Appointments=[Appointment{id=1, appointmentDate=2026-12-10T10:30, reasonForVisit='Annual wellness check and booster', status='SCHEDULED'}]

Full suite (`./mvnw.cmd test`): Tests run: 33, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS
```

**Reflection question:**
_For one relationship in your capstone model, state the cardinality, the owning side, where the FK/join table lives, and why you chose that fetch and cascade setting._

Your answer:
For the `Pet`–`Veterinarian` relationship (cardinality **M:N**, decomposed into two **1:N** links via the `Appointment` association entity), `Appointment` is the owning side of both relationships because the `appointment` table holds both foreign key columns (`pet_id` and `veterinarian_id`). Both `@ManyToOne` associations on `Appointment` explicitly use `FetchType.LAZY` (instead of JPA's `EAGER` default) so querying appointments does not eagerly join `Pet` and `Veterinarian` unless requested via `AppointmentRepository.findAllWithDetails()` (`JOIN FETCH`), and no `CascadeType.REMOVE` is configured on `Appointment` (while `Pet.appointments` and `Veterinarian.appointments` allow only `PERSIST` and `MERGE`) so canceling or deleting an appointment never deletes the shared `Pet` or `Veterinarian`.

---

## Self-Check

- [x] All Week 9 work on the `week9` branch (project at branch root, no `week9/` folder)
- [x] This file completed and renamed `answers.md`
- [ ] Repository link pasted into Moodle (no files uploaded)
