# Defect Log

Log only defects that have been **executed and reproduced** against the running application or automated test suite. Link real screenshots saved under `testing/screenshots/<member>/` once captured.

| ID | Module | Steps | Expected | Actual | Severity | Priority | Status | Screenshot |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| DEF-001 | Roles / RBAC (`SecurityConfig.java:26`) | Run `LoginAndRolesSecurityTest` (`TC-API-08`, `TC-API-09`): call `POST /api/v1/events/create`, `GET /api/v1/events/{id}`, `PUT /api/v1/events/{id}`, or `DELETE /api/v1/events/{id}` using a `ROLE_ATTENDEE` or `ROLE_STAFF` JWT. | All requests return `403 Forbidden` because only `ROLE_ORGANIZER` should access event management endpoints. | `SecurityConfig.java` matches exact `/api/v1/events` (missing `/**`). `POST /events/create` returned `201 Created` for both `ROLE_ATTENDEE` and `ROLE_STAFF`; `GET /events/{id}` returned `404`; `PUT /events/{id}` returned `400`; `DELETE /events/{id}` returned `204`. | Critical | P1 | Open | None captured yet |
| DEF-002 | Roles / Ticket Validation API (`SecurityConfig.java:27`) | Run `LoginAndRolesSecurityTest` (`TC-ROLE-05`, `TC-API-11`): call `POST /api/v1/ticket-validations` with `{"id": "<ticketId>", "method": "MANUAL"}` using a `STAFF` (no `ROLE_` prefix), `ROLE_ATTENDEE`, or `ROLE_ORGANIZER` JWT. | All requests return `403 Forbidden` because only `ROLE_STAFF` should validate tickets. | `SecurityConfig.java` checks singular `/api/v1/ticket-validation` instead of plural `/api/v1/ticket-validations` (`TicketValidationController.java:19`). All three unauthorized tokens returned `200 OK`. | Critical | P1 | Open | None captured yet |
| DEF-003 | Tickets API / Error Handling (`GlobalExceptionHandler.java:34-41`) | Run `LoginAndRolesSecurityTest` (`TC-API-13`): call `GET /api/v1/tickets/{ticketAId}/qr-codes` using User B's `ROLE_ATTENDEE` JWT. | Returns `404 Not Found`. | Returns `500 Internal Server Error` because `GlobalExceptionHandler.handleQrCodeNotFoundException` maps `QrCodeNotFoundException` to `HttpStatus.INTERNAL_SERVER_ERROR`. | Medium | P2 | Open | None captured yet |
| DEF-004 | Login / User Provisioning (`UserProvisioningFilter.java:40`) | Run `LoginAndRolesSecurityTest` (`TC-LOGIN-11`): call `GET /api/v1/tickets` with a valid JWT that has no `email` claim. | API handles the missing `email` claim gracefully (4xx validation/error or nullable handling) without crashing. | Throws unhandled `NullPointerException: Cannot invoke "Object.toString()" because the return value of "java.util.Map.get(Object)" is null` at `UserProvisioningFilter.java:40`. | High | P2 | Open | None captured yet |

## Field Guide

- **ID**: e.g., `DEF-001`, `DEF-002`
- **Module**: e.g., Login, Roles / RBAC, Events API, Tickets API, Ticket Validation API
- **Severity**: Critical / High / Medium / Low
- **Priority**: P1 / P2 / P3 / P4
- **Status**: Open / In Progress / Resolved / Deferred / Re-test
- **Screenshot**: Relative link to actual evidence file, e.g. `../screenshots/umama/DEF-001.png`
