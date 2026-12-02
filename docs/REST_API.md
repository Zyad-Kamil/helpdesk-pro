
# HelpDesk Pro — REST API

## 1. Overview

HelpDesk Pro exposes a versioned REST API for ticket management.
The API provides complete CRUD operations and reuses the existing
business logic implemented in TicketService.

Base URL: http://localhost:8080/api/v1/tickets

## 2. Architecture

HTTP Client (Bruno)
-> TicketRestController
-> TicketService
-> TicketRepository
-> H2 Database

The REST layer is independent of the Thymeleaf presentation layer.
Both controllers share the same business services.

## 3. Available endpoints

| Method | Endpoint | Description | Success |
|--------|----------|-------------|---------|
| GET | /api/v1/tickets | List tickets | 200 |
| GET | /api/v1/tickets/{id} | Retrieve a ticket | 200 |
| POST | /api/v1/tickets | Create a ticket | 201 |
| PUT | /api/v1/tickets/{id} | Update a ticket | 200 |
| DELETE | /api/v1/tickets/{id} | Delete a ticket | 204 |

## 4. Request example

POST /api/v1/tickets

Content-Type: application/json

```json
{
  "title": "Network incident",
  "description": "Internet connection unavailable",
  "requesterName": "Alice Martin",
  "requesterEmail": "alice@example.com",
  "priority": "HIGH"
}
```

The creation endpoint returns HTTP 201 Created, the created
ticket and a Location header identifying the new resource.

## 5. Input validation

- Title: required, maximum 150 characters.
- Description: required, maximum 4000 characters.
- Requester name: required, maximum 160 characters.
- Requester email: required, valid email, maximum 255 characters.
- Priority: LOW, MEDIUM, HIGH or CRITICAL.
- Default priority on creation: MEDIUM.

## 6. Error handling

RestExceptionHandler centralizes REST exception handling
and returns structured JSON error responses.

| HTTP status | Description |
|-------------|-------------|
| 400 | Invalid input, malformed JSON or invalid identifier |
| 404 | Resource not found |
| 409 | Business rule violation or duplicate resource |

Example:

```json
{
  "timestamp": "2026-11-30T12:00:00Z",
  "status": 404,
  "error": "Not Found",
  "message": "Ticket introuvable (identifiant 999999).",
  "path": "/api/v1/tickets/999999"
}
```

Validation errors also include a fieldErrors object
when request-body validation fails.

## 7. Business rules

- Newly created tickets have the OPEN status.
- Closed tickets cannot be edited.
- Business rules are enforced by TicketService.
- Entity relationships and status transitions are managed
  through dedicated service operations.
- REST responses use TicketResponse DTOs rather than
  exposing JPA entities directly.

## 8. Automated integration tests

TicketRestControllerTests contains 17 test scenarios covering:

- Ticket creation and persistence.
- Ticket listing and retrieval.
- Ticket modification and deletion.
- HTTP response status codes.
- Location header verification.
- Input validation.
- Malformed JSON.
- Unknown resource identifiers.
- Business rule enforcement.

The tests use Spring Boot, MockMvc and the existing
transactional H2 test infrastructure.

Run REST integration tests:

```powershell
.\mvnw.cmd "-Dtest=TicketRestControllerTests" test
```

Run the complete test suite:

```powershell
.\mvnw.cmd clean test
```

## 9. Design decisions

- Versioned API endpoints using /api/v1.
- Separation of MVC and REST presentation layers.
- Reuse of existing business services.
- DTO-based request and response models.
- Centralized exception handling.
- Automated integration and regression testing.

## 10. Scope and limitations

This API exposes ticket CRUD operations.
Advanced relationship management and status transitions
remain available through the existing web application.

The API is intended for the academic demonstration
environment. Production deployment would require
appropriate authentication and authorization controls.
