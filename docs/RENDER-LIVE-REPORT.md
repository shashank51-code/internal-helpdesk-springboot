# DeskFlow — hosted Render verification

**Execution:** 24 December 2026, approximately 20:27–20:29 IST.  
**Live demo:** https://deskflow-helpdesk.onrender.com/  
**Tested build:** `ff0c5fe` (Java 21 / Spring Boot 3.4.1 / PostgreSQL 16.16 / Docker / Render Free).

## Verified deployment

- Render Docker build succeeded using the documented Google Cloud Maven Central mirror.
- Spring Boot started successfully. Hikari connected to PostgreSQL; the application uses a dedicated `helpdesk` schema in the shared instance.
- Render reported the service live; the public login and authenticated dashboard loaded.
- Only synthetic portfolio data is intended. Public demo users share the demo database; never enter real customer or personal information.

## Hosted browser checks — verified

| Check | Observed | Result |
|---|---|---|
| Public login screen | DeskFlow login and demo roles displayed | PASS |
| Support agent login | Avery Patel, Agent, authenticated dashboard | PASS |
| Dashboard totals | 5 seeded tickets: 2 open, 1 in progress, 1 resolved, 1 closed | PASS |
| Ticket search | VPN returned one matching ticket, HD-00001 | PASS |
| Ticket detail | VPN ticket loaded with High priority, assignment and activity timeline | PASS |

## Hosted direct HTTP checks — verified subset

| Method / route | Expected | Actual | Result |
|---|---:|---:|---|
| GET `/actuator/health` | 200 (UP) | 200 | PASS |
| GET `/api/csrf` | 200 and token | 200 | PASS |
| GET `/api/tickets` unauthenticated | 401 | 401 | PASS |

The full hosted lifecycle script could not complete: the execution environment blocked additional outbound requests to the hosted service after the confirmed checks. The remaining hosted cases are **not verified**; this is not evidence of application defects, and no full hosted test pass is claimed. Browser checks did not change existing tickets.

## Full local PostgreSQL evidence

The complete lifecycle already passed against an isolated local PostgreSQL instance: **33/33 HTTP checks**, **13/13 Spring integration tests**, **11/11 local browser checks including mobile**. Covers ticket creation, assignment/reassignment, priority, permitted transitions, comments, history, role isolation, CSRF, and logout. See [local API test report](API-TEST-REPORT.md), [HTTP evidence CSV](api-smoke-results.csv), and [browser screenshots](screenshots/).

No real production data, payments, security scan, load testing, or production certification. The free Render service may sleep and the free demo database expires January 23, 2027; migration or another free database is needed before then.

## December 24, 2026 — signup release retest

Render showed release 6586b0e deployed; hosted health UP. A fresh synthetic requester registration rejected mismatched passwords, accepted an exactly eight-character password with a letter and digit, and confirmed creation. The new account signed in to the Requester dashboard containing zero tickets, then signed out to the login screen. Latest isolated real-PostgreSQL suite: 46/46 HTTP checks across 14 routes, 17/17 integration tests, 16/16 Chromium UI checks. Signup never grants agent/admin role. The hosted retest covered the new signup flow, not every REST contract; production password recovery, email verification and rate limiting remain outside this portfolio demo.
