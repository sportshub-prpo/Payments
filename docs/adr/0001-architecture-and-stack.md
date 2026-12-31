# ADR-0001: Architecture and Tech Stack

## Context

**SportHub** lets Facility Managers manage sports venues and open time slots, Students book slots and join trainer-led activities, and Trainers create activities with a capacity (either in a booked court or outdoors).

## Decision

We split the app into **6 microservices** using a **contract-first** API approach and the same Java stack across all repos:

1. **Services:**
   - `facilities` (`:8081`, Luka) — venues, courts/halls, opening hours, and free slots.
   - `reservations` (`:8082`, Luka) — temporary `HOLD`s, bookings, and cancellations.
   - `payments` (`:8083`, Rok) — checkout with `Idempotency-Key`, webhooks, payment events, and RFC 9457 errors (`payments` DB).
   - `notifications` (`:8084`, Rok) — alert subscriptions, in-app inbox, and emails via SMTP/Mailpit (`notifications` DB).
   - `users` (`:8085`, Kristjan) — user profiles, roles, and contact/channel settings.
   - `sessions` *(formerly `activities`)* (`:8086`, Kristjan) — trainer activities and student sign-ups.
2. **Database per service:** Each service has its own repo and PostgreSQL database. Services never read each other's tables directly — they only pass UUIDs and talk over REST or RabbitMQ.
3. **Tech stack:**
   - **Backend:** Java 25, Quarkus, and Maven (`./mvnw`) split into `-api`, `-services`, and `-persistence` modules.
   - **Database:** PostgreSQL with JPA/Hibernate, Quarkus Panache repositories, MapStruct mappers, and Liquibase migrations.
   - **API:** Contract-first OpenAPI 3.1 (`openapi/openapi.yaml`), linted with Spectral and mocked with Prism.
   - **Testing & Observability:** JUnit 5 + Mockito unit tests, Quarkus integration tests, ArchUnit layer rules, SmallRye Health probes, and Micrometer/Prometheus metrics.
   - **Events & Auth:** RabbitMQ (`sporthub.events` topic exchange) for async events (`PaymentSucceeded`, `PaymentFailed`, `BookingConfirmed`, `SlotFreed`, etc.) and Keycloak (OIDC/JWT) for login and roles.


## Consequences

### Pros
- Each team member owns their services end-to-end (API, DB, tests, Docker/K8s).
- Services can be built, tested, and deployed independently.
- Prism mocks let us test cross-service flows early.

### Trade-offs
- Flows that span multiple services (like `HOLD` → payment → webhook → confirmed booking) need idempotency, retries, and RabbitMQ events instead of a single DB transaction.
- More setup work: 6 repos, 6 databases, and 6 CI pipelines to keep in sync.
- REST calls between services can fail or time out, so we have to handle those errors properly.
