# Postman Collections

Store exported Postman collections and environment templates here for API testing.

## Guidelines

- Base API URL: `http://localhost:8080/api/v1`
- Keycloak Token URL: `http://localhost:9090/realms/event-ticket-platform/protocol/openid-connect/token`
- Client ID: `event-ticket-platform-app`
- Store exported `.json` collection files in this folder with descriptive names (e.g., `event-ticket-platform-auth-api.postman_collection.json`).
- **Do not commit real passwords, client secrets, or live JWT tokens.** Use Postman environment placeholders instead (e.g., `{{baseUrl}}`, `{{organizerToken}}`, `{{staffToken}}`, `{{attendeeToken}}`).
