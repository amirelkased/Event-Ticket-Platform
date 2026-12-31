# Testing Workspace

This folder holds all Software Quality Engineering (SQE) test documentation, API collections, defect logs, and evidence screenshots for the **Event Ticket Platform**.

No application source code is modified during testing; all test artifacts live under `testing/`.

## Folder Structure

| Path | Purpose |
| --- | --- |
| `testing/test-cases/` | Manual and API test case tables organized by team member and module (e.g. `umama-login.md` for Member 1: login, roles, and API security/RBAC). |
| `testing/defects/` | Shared defect log (`defect-log.md`) recording bugs discovered during test execution with reproduction steps, expected vs. actual results, severity, priority, status, and screenshot links. |
| `testing/postman/` | Exported Postman collections and environments (without committing real secrets or live tokens) for API testing. |
| `testing/screenshots/` | Test execution evidence screenshots separated per team member: `umama/`, `member2/`, `member3/`, and `member4/`. |

## Team Convention

- Record **Actual** results and **Status** only after executing a test case.
- Log a defect in `testing/defects/defect-log.md` only after reproducing it, and attach real screenshot evidence stored in your folder under `testing/screenshots/`.
- Do not commit secrets, passwords, or real access tokens.
