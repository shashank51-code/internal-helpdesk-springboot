# API test execution report — DeskFlow

**Executed:** 2026-12-24T17:04:09.300411+00:00 (UTC), on a synthetic local demo database.  
**Environment:** Java 21, Spring Boot 3.4.1, Hibernate 6.6.4, PostgreSQL 16.16; packaged JAR on loopback HTTP port 18082.  
**Method:** `scripts/api_smoke.py` drove real HTTP requests using cookie sessions, CSRF protection and explicit response-body assertions. This is not a claim of a Postman execution. The integration suite separately ran with H2, Spring Boot and MockMvc. No external systems or customer data were accessed.

| Result | Count |
|---|---:|
| Distinct REST `/api` method/path combinations | 14 |
| Including login, logout, health | 17 |
| HTTP test cases executed / passed | 46 / 46 |
| HTTP failed / skipped | 0 / 0 |
| Spring integration methods passed | 17 / 17 |

Actual HTTP health returned `{"status":"UP"}`. The packaged server served the HTML dashboard shell successfully. A subsequent full interactive Chromium browser suite passed 16/16 checks, including a 390 px mobile viewport; see [browser evidence](screenshots/ui-smoke.json). The response evidence, actual timestamp and exact paths are retained in [api-smoke-results.csv](api-smoke-results.csv). CSRF token values are redacted.

## Executed cases

| ID | Method and URL | Expected behavior | Expected HTTP | Actual HTTP | Result |
|---|---|---|---:|---:|---|
| H01 | `GET /actuator/health` | Health status UP | 200 | 200 | PASS |
| H02 | `GET /api/csrf` | Session security token provided | 200 | 200 | PASS |
| H03 | `GET /api/tickets` | Unauthenticated queue rejected | 401 | 401 | PASS |
| H04 | `POST /login` | Agent signs in | 204 | 204 | PASS |
| H05 | `POST /login` | Requester signs in | 204 | 204 | PASS |
| H06 | `POST /login` | Another requester signs in | 204 | 204 | PASS |
| H07 | `GET /api/session` | Agent role and safe DTO | 200 | 200 | PASS |
| H08 | `GET /api/staff` | Assignable agents/admin | 200 | 200 | PASS |
| H09 | `GET /api/staff` | Requester cannot list staff | 403 | 403 | PASS |
| H10 | `GET /api/dashboard` | Dashboard counts reconcile | 200 | 200 | PASS |
| H11 | `GET /api/tickets?size=10` | Queue paginated | 200 | 200 | PASS |
| H12 | `POST /api/tickets` | Short title rejected | 400 | 400 | PASS |
| H13 | `POST /api/tickets` | Missing CSRF rejected | 403 | 403 | PASS |
| H14 | `POST /api/tickets` | Create valid ticket, state OPEN | 201 | 201 | PASS |
| H15 | `GET /api/tickets/13` | Requester reads own ticket | 200 | 200 | PASS |
| H16 | `GET /api/tickets/13` | Other requester cannot access ticket | 404 | 404 | PASS |
| H17 | `GET /api/tickets?q=HD-00013&status=OPEN&size=5` | Filter by ticket ID and OPEN | 200 | 200 | PASS |
| H18 | `PATCH /api/tickets/13/status` | Reject skip from OPEN to RESOLVED | 409 | 409 | PASS |
| H19 | `PATCH /api/tickets/13/status` | Assignment required before work | 409 | 409 | PASS |
| H20 | `PATCH /api/tickets/13/assignment` | Requester cannot assign | 403 | 403 | PASS |
| H21 | `PATCH /api/tickets/13/assignment` | Assign to agent | 200 | 200 | PASS |
| H22 | `PATCH /api/tickets/13/assignment` | Reassign to second agent | 200 | 200 | PASS |
| H23 | `PATCH /api/tickets/13/priority` | Escalate priority | 200 | 200 | PASS |
| H24 | `PATCH /api/tickets/13/status` | Start work | 200 | 200 | PASS |
| H25 | `POST /api/tickets/13/comments` | Post comment on own ticket | 201 | 201 | PASS |
| H26 | `GET /api/tickets/13/comments` | Comment persisted | 200 | 200 | PASS |
| H27 | `GET /api/tickets/13/comments` | Other requester cannot read comments | 404 | 404 | PASS |
| H28 | `PATCH /api/tickets/13/status` | Resolve ticket | 200 | 200 | PASS |
| H29 | `PATCH /api/tickets/13/status` | Close ticket | 200 | 200 | PASS |
| H30 | `POST /api/tickets/13/comments` | Closed ticket rejects new comments | 409 | 409 | PASS |
| H31 | `GET /api/tickets/13/history` | Audit history contains all lifecycle events | 200 | 200 | PASS |
| H32 | `POST /logout` | Agent signs out | 204 | 204 | PASS |
| H33 | `GET /api/session` | Session no longer authenticated | 401 | 401 | PASS |
| S01 | `POST /api/signup` | Invalid registration rejected | 400 | 400 | PASS |
| S02 | `POST /api/signup` | Privileged role injection rejected | 400 | 400 | PASS |
| S03 | `POST /api/signup` | Signup requires CSRF | 403 | 403 | PASS |
| S04 | `POST /api/signup` | New requester account created; password absent | 201 | 201 | PASS |
| S05 | `POST /api/signup` | Case-insensitive duplicate username rejected | 409 | 409 | PASS |
| S06 | `POST /login` | New account can sign in | 204 | 204 | PASS |
| S07 | `GET /api/session` | New session is requester only | 200 | 200 | PASS |
| S08 | `GET /api/dashboard` | Fresh requester dashboard has no tickets | 200 | 200 | PASS |
| S09 | `GET /api/tickets/13` | New requester cannot see another requester ticket | 404 | 404 | PASS |
| S10 | `GET /api/staff` | New requester cannot access staff | 403 | 403 | PASS |
| S11 | `POST /api/tickets` | New requester can create own request | 201 | 201 | PASS |
| S12 | `POST /logout` | New requester signs out | 204 | 204 | PASS |
| S13 | `GET /api/session` | New session invalidated after logout | 401 | 401 | PASS |

## Reproduce

1. Start the application with PostgreSQL and `APP_DEMO_SEED=true`, following the root README. Use a disposable test database only: the smoke flow creates and modifies a synthetic ticket.
2. Run `python3 scripts/api_smoke.py --url http://localhost:8080 --report docs/api-smoke-results.csv`.
3. Run `mvn -B verify` with a full JDK 21. Integration tests cover validation, authentication, access control and lifecycle; the PostgreSQL HTTP suite demonstrates the runtime persistence path independently.

## Conclusion and limits

All recorded cases passed. Signup tests additionally verify requester-only registration, duplicate case-insensitive usernames, malformed input, missing CSRF, role escalation, sign-in, isolated empty dashboard, own ticket creation, access denial, and logout. Positive workflows include ticket creation, assignment/reassignment, priority escalation, comments, state transitions and audit history. Negative cases include unauthenticated access, unauthorized access, invalid title, missing CSRF, invalid transition and comments after closing. This targeted smoke suite is not a security audit, load test, cross-browser certification, or guarantee of production readiness. The public demo must use fictional data only.
