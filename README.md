# DeskFlow — Internal Helpdesk Ticket Management System

A portfolio-oriented internal IT support desk built with **Java 21, Spring Boot, Spring Security, Spring Data JPA/Hibernate and PostgreSQL**. The frontend is responsive HTML/CSS/JavaScript served by Spring Boot, so UI and API use the same origin and cookie-based session. This is a fresh, **AI-assisted implementation**, created in actual development phases on December 24, 2026. It is a learning and interview demonstration, not a claim of prior professional deployment or work performed independently. Work on a separate copy and learn the architecture before presenting it.

## Features

- Dashboard of total, open, in-progress, resolved, closed and pending tickets; bar chart and urgency/ownership indicators.
- Requester creates tickets with a title, description, category and priority; stable `HD-00001` style ticket reference.
- Agent/admin assigns and reassigns between support staff; escalates or changes priority; follows a controlled status lifecycle.
- Lifecycle: **OPEN → IN_PROGRESS → RESOLVED → CLOSED**, with optional `RESOLVED → IN_PROGRESS` reopen. Assignment required before starting; closed tickets are read-only. Skipping states returns `409 Conflict`.
- Requester can read and comment only on their own tickets; other users' tickets return `404` to avoid disclosing their existence. Support staff can manage all requests. Authenticated role checks happen in the service (not just the browser).
- Conversation and separate immutable activity events for creation, assignment, status, priority and commenting.
- Search by ticket number/title/description, filter by status/priority/category/assignee, unassigned queue, closed ticket view, paginated responses and deterministic updated-time ordering.
- Validated request DTOs and consistent JSON responses (`400`, `401`, `403`, `404`, `409`). Database IDs, foreign keys, indexes, optimistic lock (`@Version`) and transaction boundaries support consistency.
- Public requester-only signup with unique case-normalized usernames, validated passwords, BCrypt and CSRF; no administrative self-registration.
- Session authentication, BCrypt credential hashes, CSRF tokens on state-changing methods, separate role-restricted endpoints and password-free response DTOs. All sample account names and tickets are fictional.

## Quick start — Docker + PostgreSQL

Requirements: Docker Desktop or compatible Docker + Compose. In this repository:

```bash
docker compose up --build
```

Open **http://localhost:8080**. Click **Create an account** to register a new requester, then sign in, or use a prefilled demo role button. If ports are occupied, adjust the local host mapping. The compose file binds database and web ports to loopback only. The database volume persists the demo records; `docker compose down` stops containers without deleting data.

Alternatively use a local **JDK 21 with Maven 3.9+** and PostgreSQL 16. Create a database and user, grant schema creation rights (or precreate a `helpdesk` schema), then export environment variables (see `.env.example`, which is an example only):

```bash
export DATABASE_URL=jdbc:postgresql://127.0.0.1:5432/helpdesk
export DATABASE_USER=helpdesk
export DATABASE_PASSWORD='your-local-postgresql-password'
export DATABASE_SCHEMA=helpdesk
export APP_DEMO_SEED=true
mvn spring-boot:run
```

Environment variables are not automatically loaded from `.env.example`. Set them in your shell or IDE. To build the runnable jar use `mvn -B verify` then `java -jar target/helpdesk-1.0.0.jar` with the same environment variables.

### Synthetic public demo users

Only when `APP_DEMO_SEED=true`, the bootstrap creates sample accounts and sample tickets on an empty database. Turn this **off** for non-demo deployments; the fixture credentials are deliberately public and unsuitable for real access.

| Username | Role | Visibility and actions |
|---|---|---|
| `requester` | Requester | Own requests only; create, read and comment |
| `requester2` | Requester | Own separate requests, demonstrating isolation |
| `agent` / `agent2` | Agent | All tickets, manage assignment, priority and lifecycle |
| `admin` | Admin | All support staff operations (no user administration UI in this version) |

Demo password for these test-only accounts: `DemoPass!2026`. Passwords are encoded by BCrypt in the database. **Do not submit personal, company-confidential or production data.** Demo data is shared and may be updated by other visitors.

## How the code works

```mermaid
flowchart LR
 A[HTML / CSS / JS Browser] -->|HTTP + session / CSRF| B[Spring Security Filter Chain]
 B --> C[ApiController]
 C -->|Validated DTOs| D[TicketService @Transactional]
 D --> E[Spring Data JPA Repositories]
 E --> F[(PostgreSQL isolated schema)]
 D --> G[DTO response or ApiErrorHandler]
 G --> A
```

- **Controller** binds request parameters, validates request bodies, receives authenticated principal, delegates to service and chooses status codes.
- **Service** enforces role scope, determines allowed state transitions, maintains timestamps/events and updates ticket and comments in a transaction. DTO mapping happens in the transaction because open-in-view is off.
- **Repositories** extend `JpaRepository`; ticket queries use `JpaSpecificationExecutor` to combine optional filters. Pagination caps page size to 100. A stable timestamp/id sort is used.
- **Entities** represent database tables. `app_users` has one role; each `tickets` row has a requester and nullable assignee; `ticket_comments` and `ticket_events` link to their ticket and actor.
- **Security** uses form login with session cookie, an explicit CSRF endpoint and role/ownership enforcement. The server returns `401` for unauthenticated access, `403` for forbidden functionality, and `404` for inaccessible tickets.
- **Frontend** calls JSON endpoints via `fetch`, encodes user-controlled strings before DOM rendering, and refreshes queue/dashboard on successful mutations. No dependency on third-party script CDNs.

```mermaid
erDiagram
    APP_USERS ||--o{ TICKETS : requests
    APP_USERS o|--o{ TICKETS : assigned_to
    TICKETS ||--o{ TICKET_COMMENTS : has
    APP_USERS ||--o{ TICKET_COMMENTS : authors
    TICKETS ||--o{ TICKET_EVENTS : tracks
    APP_USERS ||--o{ TICKET_EVENTS : creates
```

## REST API reference

Every `/api` route except `/api/csrf` and `POST /api/signup` requires a valid session. For `POST` and `PATCH`, supply the CSRF header and session cookies. `GET /actuator/health` is a public health check.

| Method | Path | Purpose / success |
|---|---|---|
| GET | `/api/csrf` | Fresh CSRF header/token (200) |
| POST | `/api/signup` | Public registration; requester-only account (201), duplicate (409), invalid (400) |
| POST | `/login` | Form username/password, CSRF; session cookie (204) |
| POST | `/logout` | Invalidate session, CSRF (204) |
| GET | `/api/session` | Signed-in identity and role, safe DTO (200) |
| GET | `/api/staff` | Assignable agent/admin options, staff only (200) |
| GET | `/api/dashboard` | Role-scoped totals and five recent tickets (200) |
| GET | `/api/tickets?q=&status=&priority=&category=&assigneeId=&unassigned=&page=0&size=20` | Scoped list and pagination (200) |
| POST | `/api/tickets` | New OPEN ticket, `Location` response header (201) |
| GET | `/api/tickets/{id}` | Ticket detail (200) |
| PATCH | `/api/tickets/{id}/assignment` | Assignment/reassignment, staff only (200) |
| PATCH | `/api/tickets/{id}/status` | Controlled transition, staff only (200) |
| PATCH | `/api/tickets/{id}/priority` | Priority update, staff only (200) |
| GET | `/api/tickets/{id}/comments?page=0&size=100` | Newest-first comments (200) |
| POST | `/api/tickets/{id}/comments` | Add comment unless closed (201) |
| GET | `/api/tickets/{id}/history?page=0&size=100` | Newest-first event audit (200) |

Example JSON body for `POST /api/tickets`:

```json
{
  "title": "VPN access not working",
  "description": "Synthetic demo: the test VPN disconnects after startup.",
  "category": "NETWORK",
  "priority": "HIGH"
}
```

Request JSON for the other mutations: `{ "assigneeId": 1 }` (choose an actual ID from staff), `{ "status": "IN_PROGRESS" }`, `{ "priority": "URGENT" }`, `{ "body": "Synthetic issue reproduced." }`. Lifecycle updates reject invalid transitions. A requester's attempted assignment returns `403`.

### Repeatable API testing (curl or Postman)

First GET `/api/csrf`; retain response cookies and set request header with the returned `headerName` and `token`. POST form-encoded `username` and `password` to `/login` with those cookies/token. Obtain a new CSRF token after successful login; use the same cookie jar for authenticated requests. In Postman, set base URL to `http://localhost:8080`, use its Cookie Manager and environment variables for the token. Avoid using real personal data. For an automated end-to-end smoke suite:

```bash
python3 scripts/api_smoke.py --url http://localhost:8080 --report /tmp/deskflow-api-smoke.csv
```

This script intentionally creates a synthetic ticket and progresses it through the lifecycle. **Use only a local or specifically authorized disposable demo database**. It covers >10 distinct method/path combinations plus separate negative and role-isolation cases. It keeps actual response evidence and status in a CSV.

Run integration tests with `mvn test` (H2 in PostgreSQL compatibility mode, actual Spring MVC, service/repositories, security filters; does not claim H2 is PostgreSQL). `scripts/ui_smoke.py` additionally exercises the real browser entry point using Python Playwright and local Chromium. See `docs/` for generated evidence, environment and date once tests are completed.

## Deploy with Render (free demo only)

The application runs in one container with the UI and backend together. Render hosts both; Vercel is not necessary for this application and separating them would add cross-origin session/CSRF complexity.

1. In your Render account, select **New Web Service** and connect your own approved GitHub repository. Choose **Docker** runtime and **Free** instance. Avoid paid services, card upgrades and paid database plans.
2. Use an available PostgreSQL database. Because free databases may be limited to one per workspace and expire, the two portfolio apps can share a PostgreSQL instance using different schemas. The helpdesk uses `helpdesk`; Payroll must use its own separate schema and must never point at the helpdesk schema. In production, prefer separate database users/privileges and explicit migration tooling.
3. Set the following secret/environment configuration on Render, not in source code:
   - `DATABASE_URL`: JDBC form, e.g. `jdbc:postgresql://HOST:5432/DB_NAME` (add `?sslmode=require` if needed by provider; do not paste a raw `postgres://...` URL).
   - `DATABASE_USER`, `DATABASE_PASSWORD`: existing DB credentials as secrets.
   - `DATABASE_SCHEMA=helpdesk` (simple lowercase identifier). Connection initialization creates the schema if it doesn't exist; Hibernate explicitly uses that schema.
   - `APP_DEMO_SEED=true` for synthetic portfolio demo only, `APP_DDL_AUTO=update`, `SESSION_COOKIE_SECURE=true` for HTTPS.
4. Render binds `PORT`; the app exposes health at `/actuator/health`. The included `render.yaml` can be used for a Free Web Service without creating another database. A first boot may take time on free compute; the included Java memory options target the 512MB free container and should be measured under load.
5. After deployment, verify `/actuator/health`, sign-in, dashboard and workflow from a fresh browser. A deploy command or live URL alone is not proof the service operates. If the DB expires, the service may stop working; reconnect an authorized free DB separately. Never send DB credentials in chat or commit `.env`.

## Interview walkthrough (explain, don't memorize)

1. **What problem?** An internal support team needs one owner and clear status for requests, avoiding scattered email threads. DeskFlow records creation, ownership, resolution and comments.
2. **Architecture?** Spring MVC controller receives validated JSON, service applies business rules/transaction, JPA repository queries PostgreSQL, response DTO hides password hashes. Frontend uses REST API endpoints directly.
3. **Example flow:** Requester creates a ticket → initially `OPEN` with requester relation and event → agent assigns it → `IN_PROGRESS` → comments → `RESOLVED` → `CLOSED`. Each mutation creates an event. No direct status skip or modification after closure.
4. **Why separate layers?** Controller handles HTTP, service holds business logic/transaction, repository abstracts SQL, entities map database relationships. Testing each layer and changing data storage is easier.
5. **How did you test?** Run the included HTTP and integration checks yourself; explain validation (`400`), authentication (`401`), permission (`403`), isolation (`404`), invalid state (`409`) and successful create (`201`). Distinguish your actual contribution and AI assistance.
6. **PostgreSQL:** Foreign keys enforce valid relationships, indexes reduce common status/requester/assignee lookup costs, transactional service updates ticket and event together, optimistic locking prevents lost updates during racing writes. Database and deployment secret values stay in environment settings.

## Demo limitations / next steps

- Not production-certified. The public seed accounts are fictional with shared known credentials; no email sending, attachment handling, SLA scheduling, user provisioning, SSO, password reset or notifications are included. ADMIN and AGENT share staff workflow permissions.
- The demo uses Hibernate schema update for simplicity. A real deployment needs versioned migrations (e.g., Flyway), backup/recovery, secret rotation, proper tenant/user management, long-term audit retention, rate limiting, resource quotas, maintenance and vulnerability scanning/updates. Dependency versions should be reviewed and updated before use with real data.
- Dashboard and UI test coverage is representative, not exhaustive cross-browser/accessibility or load testing. No claim of an independent production project or genuine previous commits; the repository's commit history records actual new build phases.

### Recorded execution evidence (December 24, 2026)

The real PostgreSQL runtime passed **46/46 HTTP checks** across **14 distinct `/api` method/path combinations** plus authentication and health. The Spring integration suite passed **17/17 test methods**. See [API test execution report](docs/API-TEST-REPORT.md) and [machine-readable evidence](docs/api-smoke-results.csv).

The full browser workflow passed **16/16 checks** in Chromium 140, including the 390 px mobile layout. See [browser verification evidence](docs/screenshots/ui-smoke.json) and sample screens: [sign-in](docs/screenshots/01-sign-in.png), [dashboard](docs/screenshots/02-dashboard.png), [ticket detail](docs/screenshots/03-ticket-detail.png), [mobile](docs/screenshots/04-mobile-overview.png), [signup](docs/screenshots/05-signup.png), [new requester dashboard](docs/screenshots/06-new-requester.png).

### Signup scope
Public signup creates a REQUESTER account only. Passwords must have 8–72 characters (maximum 72 UTF-8 bytes), at least one letter and one digit. Usernames are case-insensitive and unique. Sign-in follows signup; agents/admins are provisioned separately. Use fictional names and unique demo passwords, not real credentials. Email verification, password reset and anti-abuse/rate-limiting controls are not implemented, so this is a demo rather than an internet production identity system.
