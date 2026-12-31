# SportHub — Payments Service

This is the **payments** microservice for **SportHub**, our web app for booking sports courts/facilities and signing up for trainer-led activities.

## What this service does

- Starts a `PENDING` payment for a reservation `HOLD` using an `Idempotency-Key` header so duplicate requests don't charge twice.
- Processes payment webhook callbacks (`POST /v1/payments/webhook`) to transition payments to `SUCCEEDED` or `FAILED`. *(Outbound call to a simulated external payment provider checkout is planned/optional.)*
- Stores payment records in its own PostgreSQL database (`payments`) using Quarkus Panache and Liquibase migrations (`001-create-payments.sql`, run automatically on startup).
- Returns RFC 9457 (`application/problem+json`) error responses.
- Publishes `PaymentSucceeded` (`payment.succeeded`) and `PaymentFailed` (`payment.failed`) events to RabbitMQ on the `sporthub.events` topic exchange.
- Exposes health probes (`/q/health/live`, `/q/health/ready`), Prometheus metrics (`/q/metrics`), and Swagger UI (`/q/swagger-ui`).

## Team & Services

| Service | Owner | Port | Database | Role |
| :--- | :--- | :--- | :--- | :--- |
| `facilities` | Luka | `:8081` | `facilities_db` | Venues, courts/halls, opening hours, and time slots |
| `reservations` | Luka | `:8082` | `reservations_db` | Slot holds, bookings, and cancellations |
| **`payments`** | **Rok** | **`:8083`** | **`payments`** | **Checkout, idempotency, webhooks, and payment events** |
| `notifications` | Rok | `:8084` | `notifications` | Alert subscriptions, in-app inbox, and emails |
| `users` | Kristjan | `:8085` | `users_db` | User profiles, roles, and notification settings |
| `sessions` *(formerly `activities`)* | Kristjan | `:8086` | `activities_db` | Trainer activities (max `N` spots) and applications |

## Docs

- [ADR-0001: Architecture & Stack](docs/adr/0001-architecture-and-stack.md)
- [C4 Context Diagram](docs/c4-context.md)

## Requirements

- **Java 25**
- **Maven Wrapper** (`./mvnw`)
- **Node.js / `npx`** (for Spectral and Prism)
- **Docker** (for Dev Services PostgreSQL/RabbitMQ and container builds)

## Build, Run & Test

```bash
# Build and run all tests (unit, integration, ArchUnit)
./mvnw verify

# Run locally in dev mode (http://localhost:8083, Dev UI at /q/dev-ui)
# Quarkus Dev Services automatically starts temporary PostgreSQL and RabbitMQ containers if Docker is running
./mvnw -pl payments-api -am quarkus:dev

# Lint the OpenAPI spec
npx @stoplight/spectral-cli lint openapi/openapi.yaml

# Run a local mock server on http://127.0.0.1:4010
npx @stoplight/prism-cli mock openapi/openapi.yaml
```

## Runtime Configuration (Docker / Kubernetes)

When running outside `quarkus:dev`, configure the database via environment variables (see [k8s/deployment.yaml](k8s/deployment.yaml)):

- `QUARKUS_DATASOURCE_JDBC_URL` (e.g., `jdbc:postgresql://payments-db:5432/payments`)
- `QUARKUS_DATASOURCE_USERNAME`
- `QUARKUS_DATASOURCE_PASSWORD`
- RabbitMQ broker host/port/credentials (not yet added to `k8s/deployment.yaml`)
