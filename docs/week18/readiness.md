# WEBDEV2 Week 18 — Release-Readiness Audit (`readiness.md`)

**Assessment Slot:** Separate Ongoing Assessment 6 — Administrative Release-Readiness Audit *(not a feature milestone or duplicate of Final Exam rubric points)*  
**Course:** Web Development 2 (`WEBDEV2`)  
**Student:** Geoff Benedict P. Cariño (`2511028`)  
**Submitted Repository & Branch:** [`https://github.com/geoxify/webdev2/tree/finals`](https://github.com/geoxify/webdev2/tree/finals)  
**Linked INFOMAN1 Release Folder:** [`https://github.com/geoxify/infoman1/tree/main/week18`](https://github.com/geoxify/infoman1/tree/main/week18)

---

## 1. Requirement-to-Document & Video Timestamp Map (Lecture Readiness)

| Final Exam Requirement | Document / Source File | Video Chapter & Target Time |
|---|---|---|
| Project identity, topology & `finals` release setup | [`docs/week18/submission.md`](./submission.md), [`docs/week18/setup.md`](./setup.md), `application-release.properties` | Ch. 1 (`00:00 – 01:30`) |
| Full-stack request trace, layering, DTOs, validation & `ErrorResponse` | [`docs/week18/lecture.md`](./lecture.md) §1, `PetController.java`, `PetService.java`, `GlobalExceptionHandler.java`, `app.js` | Ch. 3 (`03:00 – 04:30`) |
| Two-resource CRUD, relationship selection, pagination/filter & UI states | [`docs/week18/user_guide.md`](./user_guide.md), `index.html`, `app.js`, `PetController.java`, `OwnerController.java` | Ch. 4 (`04:30 – 06:30`) |
| Security: BCrypt(12), `HttpSession`, CSRF, roles/ownership & direct API checks | [`docs/week18/lecture.md`](./lecture.md) §2, `SecurityConfig.java`, `ClinicAccessGuard.java`, `AuthController.java` | Ch. 5 (`06:30 – 08:30`) |
| Atomic 2-table workflow, post-write rollback, concurrency lock & report | [`docs/week18/lecture.md`](./lecture.md) §3, `AppointmentService.java`, `ReportController.java`, `ReportService.java` | Ch. 6 (`08:30 – 10:45`) |
| Automated tests, defect diagnoses, packaged JAR release & defense | [`docs/week18/lecture.md`](./lecture.md) §4–5, [`docs/week18/test_report.md`](./test_report.md), `pom.xml` | Ch. 7 (`10:45 – 12:30`) |

---

## 2. Individual Ownership & Known-Limitations Declaration (Lecture Readiness)

- **Individual Authorship:** Geoff Benedict P. Cariño (`2511028`, `geoxify`) is the sole author of all application code, database scripts, automated tests, and documentation in `webdev2` (`finals`) and `infoman1/week18/`.
- **Known Limitations Declared:**
  1. **Local Packaged Release Rehearsal:** Verified via clean packaged JAR execution (`--spring.profiles.active=release`) on `localhost:8080` (`vetclinic_db`) and `localhost:8081` (`vetclinic_restore_check`) rather than paid cloud hosting.
  2. **Simulated Billing Fees & Admin-Only Provisioning:** Consultation fees are clinic records in MySQL (no external payment gateway), and `clinic_user` accounts are provisioned locally by an administrator without self-service registration.

---

## 3. Repository Files, Revision & Permissions Checklist (Lab Readiness)

| Check Item | Verification Result |
|---|---|
| Branch `finals` created cleanly from `week17` without altering `week13`–`week17` history | `[x]` Verified (`git switch week17 && git switch -c finals`) |
| Maven wrapper (`mvnw`, `mvnw.cmd`, `.mvn/`), `pom.xml`, Vanilla JS (`src/main/resources/static/`), and tests at branch root | `[x]` Verified |
| `docs/week18/` deliverables (`submission.md`, `lecture.md`, `setup.md`, `user_guide.md`, `test_report.md`, `readiness.md`, `evidence/`) | `[x]` Verified (`68/68` passing in `evidence/maven_verify_output.txt`) |
| Zero secrets committed (`application-local.properties` and `.env*` gitignored & excluded from JAR) | `[x]` Verified in `.gitignore` & `pom.xml` |
| Repository accessible to assessors (`https://github.com/geoxify/webdev2/tree/finals`) | `[ ]` Verify after `git push -u origin finals` |

---

## 4. Video Signed-Out Playback & Setup Artifacts Check (Lab Readiness)

- **Setup & Config Artifacts Accessible:** [`.env.example`](../../.env.example), [`application-release.properties`](../../src/main/resources/application-release.properties), [`application-local.properties.example`](../../src/main/resources/application-local.properties.example), [`docs/week18/setup.md`](./setup.md), and [`infoman1/week18/release/`](https://github.com/geoxify/infoman1/tree/main/week18/release) are present in the repositories.
- **Unlisted YouTube Video Pre-Submission Check (Complete Before Submitting to Moodle):**
  - `[ ]` Visibility set strictly to **Unlisted** (not Private or Public).
  - `[ ]` Tested playback in a **signed-out / Incognito** browser window.
  - `[ ]` Narration audio is clear and code/terminal/browser text is readable at 1080p.
  - `[ ]` Zero passwords, `.env` files, or private credentials appeared on screen during recording.
  - `[ ]` Final video URL and exact observed timestamps pasted into [`docs/week18/submission.md`](./submission.md) and Moodle assignments.
