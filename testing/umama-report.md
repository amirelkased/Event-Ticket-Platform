# Umama (Member 1) — Report Text (Sections 1.2, 2.3, 4, and 8)

Ready-to-paste draft sections written strictly from verified local tool versions, source code inspection, and actual Maven test execution on `2026-12-31`. No application code was modified.

---

## 1.2 Scope & Responsibilities (Umama — Member 1)

My responsibility as Member 1 is **authentication (login/logout), role-based access control (RBAC), automatic user provisioning, and API security testing** for the **Event Ticket Platform**.

- **Branch:** `umama-login-api`
- **Artifacts created:**
  - Test workspace structure under `testing/` (`README.md`, `test-cases/`, `defects/`, `postman/`, `screenshots/`).
  - Test case sheet: `testing/test-cases/umama-login.md` (36 test cases across login, roles, UI route guards, and API security).
  - Shared defect log: `testing/defects/defect-log.md` (4 reproduced defects from automated testing).
  - Automated backend security tests: `Event-Ticket-Platform-api/src/test/java/org/elkased/eventticketplatform/LoginAndRolesSecurityTest.java` (23 JUnit 5 + MockMvc tests) with H2 test configuration in `src/test/resources/application.properties`.
- **Roles tested:** `ROLE_ORGANIZER`, `ROLE_STAFF`, `ROLE_ATTENDEE`, unprefixed roles (`ORGANIZER`, `STAFF`), and dual-role (`ROLE_ORGANIZER` + `ROLE_STAFF`).
- **Out of scope for my automated backend run:** Browser/Keycloak UI flows (`TC-LOGIN-01` to `TC-LOGIN-09`, `TC-ROLE-01` to `TC-ROLE-03`, `TC-ROLE-06` to `TC-ROLE-10`, `TC-API-14`) and PostgreSQL full-text search (`?q=Tech` in `TC-API-02`), which are marked `Not run` in `umama-login.md`.

---

## 2.3 Test Environment & Tools

Verified on local machine (`2026-12-31`):

| Component | Version / Detail |
| --- | --- |
| Operating System | Windows 11 |
| Java (Backend & Tests) | Eclipse Temurin OpenJDK `21.0.12.1` (`21.0.12.1+1-LTS`) *(Note: system default `java` is Temurin `17.0.21`, so `JAVA_HOME` was pointed to JDK 21 for Maven commands)* |
| Build Tool | Apache Maven `3.9.11` |
| Backend Framework | Spring Boot `4.0.1`, Hibernate ORM `7.2.0.Final` |
| Test Stack | JUnit 5, Spring `MockMvc`, `spring-security-test`, Maven Surefire Plugin `3.5.4` |
| Test Database | In-memory H2 `2.4.240` (`MODE=PostgreSQL;NON_KEYWORDS=VALUE`) |
| Runtime Database | PostgreSQL `19.0` (Docker container on `localhost:5432`, database `event_ticket_platform`) |
| Identity Provider | Keycloak (`quay.io/keycloak/keycloak:latest` on `http://localhost:9090`, realm `event-ticket-platform`) |
| DB Admin Tool | Adminer (`adminer:latest` on `http://localhost:8888`) |
| Frontend Runtime | Node.js `v24.14.1`, npm `11.11.0`, Vite `6.3.2` (`http://localhost:5173`) |
| Containerization | Docker `29.8.1`, Docker Compose `v5.5.1` |

**Local setup notes encountered:**
1. Another Docker container (`scsim_postgres`) occupied port `5432` and had to be stopped before recreating this project's `db` container so port `5432` was bound properly.
2. The Windows `Jenkins` service (`2.583`) occupied port `8080`, causing Vite's `/api` proxy to return an HTML error page instead of JSON until Jenkins was stopped.
3. `docker-compose.yaml` does not create `event_ticket_platform` automatically, so the database was created manually via `psql`.

---

## 4. Test Execution Results (Login, Roles & API Security)

Command executed:

```powershell
$env:JAVA_HOME='C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
mvn -f Event-Ticket-Platform-api\pom.xml test
```

### Summary Numbers (Exact Maven Surefire Output)

| Test Suite | Run | Passed | Failed | Errors | Skipped |
| --- | --- | --- | --- | --- | --- |
| `EventTicketPlatformApplicationTests` | 1 | 1 | 0 | 0 | 0 |
| `LoginAndRolesSecurityTest` | 23 | 13 | 9 | 1 | 0 |
| **Total (`mvn test`)** | **24** | **14** | **9** | **1** | **0** |

The Maven build ended with `BUILD FAILURE` intentionally because 10 test assertions detected real defects in the existing application code (no application code was changed, and no failing test was weakened).

### Breakdown of `LoginAndRolesSecurityTest` Results

- **Passed (13):** `TC-LOGIN-10`, `TC-ROLE-04`, `TC-ROLE-11`, `TC-API-01`, `TC-API-02` *(single event GET only; `?q=Tech` search uses PostgreSQL `to_tsvector` and was not run on H2)*, `TC-API-03`, `TC-API-04`, `TC-API-05`, `TC-API-06`, `TC-API-07`, `TC-API-10`, `TC-API-12`, `TC-API-13` *(ticket details `404` check)*.
- **Failed (9):** `TC-ROLE-05`, `TC-API-08` (attendee & staff), `TC-API-09` (GET, PUT, DELETE), `TC-API-11` (attendee & organizer), `TC-API-13` *(QR code returned `500` instead of `404`)*.
- **Errors (1):** `TC-LOGIN-11` (`NullPointerException` when `email` claim is missing).
- **Not run in Maven (18 UI/Keycloak cases + search part of `TC-API-02`):** `TC-LOGIN-01`–`TC-LOGIN-09`, `TC-ROLE-01`–`TC-ROLE-03`, `TC-ROLE-06`–`TC-ROLE-10`, `TC-API-14`.

---

## 8. Defects Found & Recommendations

Four distinct defects were reproduced by `LoginAndRolesSecurityTest` and logged in `testing/defects/defect-log.md`:

| Defect ID | Severity | Priority | Root Cause in Code | Impact | Affected Tests |
| --- | --- | --- | --- | --- | --- |
| `DEF-001` | Critical | P1 | `SecurityConfig.java:26` matches exact `/api/v1/events` instead of `/api/v1/events/**`. | Any authenticated user (`ROLE_ATTENDEE`, `ROLE_STAFF`) can bypass `hasRole("ORGANIZER")` and call `/api/v1/events/create` (`201 Created`) and `/api/v1/events/{id}`. | `TC-API-08`, `TC-API-09` (5 failures) |
| `DEF-002` | Critical | P1 | `SecurityConfig.java:27` checks singular `/api/v1/ticket-validation`, while `TicketValidationController.java:19` maps plural `/api/v1/ticket-validations`. | Any authenticated user — including `ROLE_ATTENDEE`, `ROLE_ORGANIZER`, or unprefixed `STAFF` — can validate tickets (`200 OK`). | `TC-ROLE-05`, `TC-API-11` (3 failures) |
| `DEF-003` | Medium | P2 | `GlobalExceptionHandler.java:34-41` maps `QrCodeNotFoundException` to `500 Internal Server Error`. | Requesting another user's (or missing) QR code returns `500` instead of `404 Not Found`. | `TC-API-13` QR check (1 failure) |
| `DEF-004` | High | P2 | `UserProvisioningFilter.java:40` calls `claims.get("email").toString()` with no null check. | First authenticated request from a user without an `email` JWT claim throws an unhandled `NullPointerException`. | `TC-LOGIN-11` (1 error) |

### Key Recommendations (Not Applied — Testing Only)

1. Update `SecurityConfig.java` to protect `/api/v1/events/**` with `hasRole("ORGANIZER")` (careful not to block `POST /api/v1/events/{eventId}/ticket-types/{ticketTypeId}/tickets` for attendees!) and fix `/api/v1/ticket-validations/**` with `hasRole("STAFF")`.
2. Change `handleQrCodeNotFoundException` in `GlobalExceptionHandler.java` to return `HttpStatus.NOT_FOUND` (`404`).
3. Add null/blank checks on `preferred_username` and `email` in `UserProvisioningFilter.java`.
4. Update `README.md` role instructions to specify `ROLE_ORGANIZER` and `ROLE_STAFF` (with the `ROLE_` prefix) instead of `ORGANIZER` / `ATTENDEE`, and add `POSTGRES_DB: event_ticket_platform` to `docker-compose.yaml`.
5. Complete Keycloak client/user setup and execute the remaining browser/UI test cases marked `Not run` in `umama-login.md`, saving real screenshots to `testing/screenshots/umama/`.
