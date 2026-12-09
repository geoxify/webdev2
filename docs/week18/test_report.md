# WEBDEV2 Week 18 — Final Test Execution & Release Verification Report (`test_report.md`)

**Tested Branch:** [`finals`](https://github.com/geoxify/webdev2/tree/finals)  
**Execution Date:** `2026-12-10` (finished `00:08:42+08:00`)  
**Environment:** Windows, Oracle JDK `24.0.2` (compile target `17`), Apache Maven `3.10.0`, Spring Boot `4.1.2`, Spring Security `7`, Hibernate `7.4.13.Final`, MySQL Community Server `26.7.0` (`vetclinic_test` for JUnit suite; `vetclinic_db` & `vetclinic_restore_check` for runtime verification)  
**Raw Verification Log:** [`evidence/maven_verify_output.txt`](./evidence/maven_verify_output.txt)  
**Shared INFOMAN1 Test Matrix:** [`infoman1/week18/test_matrix.md`](https://github.com/geoxify/infoman1/blob/main/week18/test_matrix.md)

---

## 1. Automated Build & Test Execution (`.\mvnw.cmd clean verify`)

**Command Executed:**
```powershell
.\mvnw.cmd clean verify
```
*(Saved as UTF-8 in [`evidence/maven_verify_output.txt`](./evidence/maven_verify_output.txt).)*

| Test Class / Display Name | Executed | Failures | Errors | Skipped | Time (s) |
|---|---:|---:|---:|---:|---:|
| `Lab11Milestone3Test` | 6 | 0 | 0 | 0 | 20.94 |
| `PetBatchTransactionTest` | 1 | 0 | 0 | 0 | 1.168 |
| `PetCrudIntegrationTest` | 2 | 0 | 0 | 0 | 0.231 |
| `PetRepositoryTest` | 2 | 0 | 0 | 0 | 0.058 |
| `PetRestApiMilestone3Test` | 7 | 0 | 0 | 0 | 0.391 |
| `Task1MappingTest` | 2 | 0 | 0 | 0 | 0.075 |
| `Task2EnrollmentTest` | 2 | 0 | 0 | 0 | 0.114 |
| `Task3FetchStrategyTest` | 1 | 0 | 0 | 0 | 4.160 |
| `Task4CascadeOrphanTest` | 2 | 0 | 0 | 0 | 0.280 |
| `Task5CapstoneModelTest` | 1 | 0 | 0 | 0 | 0.116 |
| `TaskControllerTest` | 8 | 0 | 0 | 0 | 0.177 |
| `TaskServiceTest` | 5 | 0 | 0 | 0 | 0.009 |
| `TaskValidationTest` | 6 | 0 | 0 | 0 | 0.060 |
| `Week13FrontendApiIntegrationTest` | 4 | 0 | 0 | 0 | 0.293 |
| `Week14CrudAndTransactionTest` | 2 | 0 | 0 | 0 | 0.537 |
| `Week15SecurityIntegrationTest` | 1 | 0 | 0 | 0 | 4.726 |
| `Week16ApiSecurityTest` | 5 | 0 | 0 | 0 | 5.115 |
| `Week16MysqlTransactionBoundaryTest` | 2 | 0 | 0 | 0 | 0.199 |
| `Week16ServiceUnitTest` | 6 | 0 | 0 | 0 | 1.251 |
| `Week17ReleaseVerificationTest` | 3 | 0 | 0 | 0 | 0.079 |
| **Total (`BUILD SUCCESS`)** | **68** | **0** | **0** | **0** | **01:01 min** |

> *Discovery Note:* `pom.xml` configures Maven Surefire to exclude `**/*ApplicationTests.java`; all 20 unit, MVC, REST API, Spring Security/CSRF, MySQL transaction-boundary, and release-readiness test classes (`68` test cases) executed against real MySQL `26.7.0` (`vetclinic_test`) with zero failures and zero skipped assertions.

---

## 2. Packaged Artifact & Secret-Exclusion Verification

```powershell
jar tf target/webdev2-0.0.1-SNAPSHOT.jar | Select-String -Pattern "local|env"
```
- **Observed Output:** Only `BOOT-INF/classes/application-local.properties.example` (placeholder template) and `ZipLocalFileHeaderRecord.class` matched — confirming `application-local.properties` and `.env.local` are excluded from `target/webdev2-0.0.1-SNAPSHOT.jar`.

---

## 3. Security, Transaction & Database Parity Summary

- **Security & CSRF (`Week15SecurityIntegrationTest`, `Week16ApiSecurityTest`, `Week17ReleaseVerificationTest`):** Verified `401` JSON denial on anonymous `/api/pets` and `/api/reports/workload`, `403` role/ownership denials with valid `X-CSRF-TOKEN` (`ROLE_READER` mutations, `ROLE_OWNER` reports and cross-owner reads/patches), `400` field-level validation on whitespace-padded microchips and incomplete `PUT`, `404` missing ID, `409` duplicate/FK conflicts, `204` cascade pet delete when zero appointments exist, and secret-free `200 UP` `/api/health`.
- **Real MySQL Transaction Boundaries (`Week16MysqlTransactionBoundaryTest`, `Week14CrudAndTransactionTest`):** Verified without `@Transactional` on the test methods using independent `PROPAGATION_REQUIRES_NEW` `JdbcTemplate` reads that `completeVisitWithVaccination` commits both `appointment` (`COMPLETED`, `850.00`) and `vaccination_record` atomically, and rolls back Write 1 completely (`SCHEDULED`, `650.00`) when Write 2 hits `uk_pet_vaccine_date` (`ERROR 1062`).
- **Database Verification (`infoman1/week18/test_matrix.md`):** `DB-T01` through `DB-T16` passed on `2026-12-09`, covering CRUD, `CHECK`/`UNIQUE`/`FK` constraints, `v_veterinarian_workload` parity, `SAVEPOINT` partial vs. full `ROLLBACK`, `vetclinic_app` DDL denial (`ERROR 1142`), `vetclinic_report` view-only isolation + `REVOKE`/restore, and `vetclinic_restore_check` verification.

---

## 4. Remaining Limitations

- **Local Packaged Release Rehearsal:** Verified via clean packaged JAR execution (`--spring.profiles.active=release`) on localhost ports rather than a paid cloud host; external TLS deployment requires a reverse proxy setting `SESSION_COOKIE_SECURE=true` and `FORWARD_HEADERS_STRATEGY=native`.
- **Simulated Billing & Admin Provisioning:** Consultation fees are stored clinic billing amounts in MySQL without an external payment gateway, and `clinic_user` accounts are administrator-provisioned rather than self-registered.
- **Unlisted Walkthrough Recording:** Recorded and uploaded at [https://youtu.be/ZN1kw8q1MbE](https://youtu.be/ZN1kw8q1MbE) (linked in [`submission.md`](./submission.md)).
