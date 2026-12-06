# WEBDEV2 — Week 17 (F5) Submission Index

**Course:** Web Development 2 (`WEBDEV2`)  
**Milestone:** Week 17 — F5: Deployment, Documentation and Release  
**Student:** Geoff Benedict P. Cariño (`2511028`)  
**Repository:** `https://github.com/geoxify/webdev2`  
**Submitted Branch:** [`week17`](https://github.com/geoxify/webdev2/tree/week17)  
**Shared INFOMAN1 Release Folder:** [`infoman1/week17`](https://github.com/geoxify/infoman1/tree/main/week17)

---

## Weekly Documentation & Evidence

- **Setup, Build & Release Deployment Guide:** [docs/week17/setup.md](docs/week17/setup.md)
- **User Guide (Roles, Screens & Workflows):** [docs/week17/user_guide.md](docs/week17/user_guide.md)
- **Release UAT Report (`UAT-REL-1`..`UAT-REL-6` + JAR Restart Persistence):** [docs/week17/uat.md](docs/week17/uat.md)
- **Lecture Reasoning (Topology, Config/Cookie/Origin, Schema Ownership & Findings):** [docs/week17/lecture.md](docs/week17/lecture.md)
- **Checkpoint, Release Notes, Limitations & Week 18 Outline:** [docs/week17/checkpoint.md](docs/week17/checkpoint.md)
- **Safe Environment & Local Config Examples (No Secrets):** [.env.example](.env.example) | [src/main/resources/application-release.properties](src/main/resources/application-release.properties) | [src/main/resources/application-local.properties.example](src/main/resources/application-local.properties.example)
- **REST API Reference & Postman Collection:** [API.md](API.md) | [api_tests.json](api_tests.json)
- **Evidence Artifacts:**
  - [docs/week17/evidence/maven_verify_output.txt](docs/week17/evidence/maven_verify_output.txt)
  - [docs/week17/evidence/release_jar_uat.txt](docs/week17/evidence/release_jar_uat.txt)
  - [docs/week17/evidence/browser_f5_signout.png](docs/week17/evidence/browser_f5_signout.png)

## Frontend Entry Point

- Vanilla HTML/CSS/JavaScript portal served same-origin at `http://localhost:8080/` (`src/main/resources/static/index.html`, `styles.css`, `app.js`, `config.js`).
