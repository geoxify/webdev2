# WEBDEV2 Week 16 — F4: Test Execution & Transaction Report

**Branch Tested:** `week16`  
**Execution Date:** `2026-12-06` (`20:58:48`–`20:59:09` `+08:00`)  
**Environment:** Windows 11, Java `24.0.2` (release target `17`), Spring Boot `4.1.2`, Hibernate `7.4.13.Final`, MySQL `26.7.0` (`vetclinic_test` for JUnit, `vetclinic_db` for live UAT)  
**Raw Test Log:** [`evidence/maven_test_output.txt`](./evidence/maven_test_output.txt)

---

## 1. Automated Test Execution Summary

**Command Executed (after final code edit):**
```powershell
.\mvnw.cmd test | Tee-Object -FilePath "docs\week16\evidence\maven_test_output.txt"
```

| Test Class | Executed | Failures | Errors | Skipped | Time (s) |
|---|---:|---:|---:|---:|---:|
| `Lab11Milestone3Test` | 6 | 0 | 0 | 0 | 11.13 |
| `PetBatchTransactionTest` | 1 | 0 | 0 | 0 | 0.665 |
| `PetCrudIntegrationTest` | 2 | 0 | 0 | 0 | 0.159 |
| `PetRepositoryTest` | 2 | 0 | 0 | 0 | 0.043 |
| `PetRestApiMilestone3Test` | 7 | 0 | 0 | 0 | 0.293 |
| `Task1MappingTest` | 2 | 0 | 0 | 0 | 0.073 |
| `Task2EnrollmentTest` | 2 | 0 | 0 | 0 | 0.091 |
| `Task3FetchStrategyTest` | 1 | 0 | 0 | 0 | 1.597 |
| `Task4CascadeOrphanTest` | 2 | 0 | 0 | 0 | 0.182 |
| `Task5CapstoneModelTest` | 1 | 0 | 0 | 0 | 0.058 |
| `TaskControllerTest` | 8 | 0 | 0 | 0 | 0.114 |
| `TaskServiceTest` | 5 | 0 | 0 | 0 | 0.011 |
| `TaskValidationTest` | 6 | 0 | 0 | 0 | 0.043 |
| `Week13FrontendApiIntegrationTest` | 4 | 0 | 0 | 0 | 0.169 |
| `Week14CrudAndTransactionTest` | 2 | 0 | 0 | 0 | 0.369 |
| `Week15SecurityIntegrationTest` | 1 | 0 | 0 | 0 | 2.657 |
| `Week16ApiSecurityTest` | 5 | 0 | 0 | 0 | 2.687 |
| `Week16MysqlTransactionBoundaryTest` | 2 | 0 | 0 | 0 | 0.134 |
| `Week16ServiceUnitTest` | 6 | 0 | 0 | 0 | 0.711 |
| **Total (`BUILD SUCCESS`)** | **65** | **0** | **0** | **0** | **26.324** |

> *Discovery Note:* `pom.xml` configures Maven Surefire to exclude `**/*ApplicationTests.java` (inherited from initial Spring Boot starter); all 19 domain, API, security, service unit, and MySQL integration test classes (`65` test cases) were discovered and executed with zero skipped assertions.

---

## 2. Real MySQL Transaction Boundary Pre/Post State (`Week16MysqlTransactionBoundaryTest`)

| Case | Before State (`vetclinic_test`) | Action Across `AppointmentService` `@Transactional` Proxy | Independent `REQUIRES_NEW` `JdbcTemplate` Post-State |
|---|---|---|---|
| **MYSQL-TX-1 (Commit)** | `appointment`: `status = 'SCHEDULED'`, `consultation_fee = 500.00`; `vaccination_record` count = `0` for `MC-TXC-*` | `completeVisitWithVaccination(apptId, "5-in-1 DHPP", 2026-12-28)` | `appointment.status = 'COMPLETED'`, `consultation_fee = 850.00`, `vaccination_record` count = `1` |
| **MYSQL-TX-2 (Post-Write Rollback)** | `appointment`: `status = 'SCHEDULED'`, `consultation_fee = 650.00`; `vaccination_record` count = `1` (`Anti-Rabies`, `2026-10-01`) | `completeVisitWithVaccination(apptId, "Anti-Rabies", 2026-10-01)` — Write 1 updates `appointment`, Write 2 throws `DataIntegrityViolationException` (`ERROR 1062` `uk_pet_vaccine_date`) | `appointment.status = 'SCHEDULED'`, `consultation_fee = 650.00`, `vaccination_record` count = `1` (Write 1 rolled back completely) |

---

## 3. Regression & Cleanup Summary

- After fixing `DEF-1` (trimmed DTO validation + `PutPetRequest`), `DEF-2` (`Pet.vaccinationRecords` `CascadeType.REMOVE` + `test_schema_sync.sql` + `app.seed.users.enabled=false`), and `DEF-3` (`app.js` submit button label reset & cancel detail refresh), the full `.\mvnw.cmd test` suite ran end-to-end (`65/65` passed).
- Synthetic UAT rows created during live browser acceptance testing on `vetclinic_db` were removed cleanly after UAT-9, restoring `vetclinic_db` to its clean 6-pet, 6-appointment baseline.
