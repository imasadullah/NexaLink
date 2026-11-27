# 04 — System Architecture Document

| Field | Value |
|---|---|
| Document ID | DOC-04 |
| Version | 0.1 (Draft) |
| Date | 2026-11-17 |
| Related | DOC-03 SRS, DOC-05 Deployment, DOC-06 Users & Roles, DOC-07 Database, DOC-08 Backup |
| Note | Documentation only. Library names are candidates, not code. |

---

## 1. Architecture Assessment

### 1.1 Verdict
A single-laptop, multi-user (one active user at a time) application with a local Spring Boot backend and local MySQL **is appropriate** for a small ISP, under the conditions in DOC-01 §7. The design below meets those conditions.

### 1.2 Alternatives considered
| Option | Decision |
|---|---|
| Desktop shell (Electron/Tauri) around the web app | Not needed. Browser or installed PWA window gives the same result with fewer moving parts |
| Embedded database (SQLite/H2) | Simpler to run, but brief requires MySQL, which also eases future server migration. MySQL's extra operational weight is accepted and managed by the installer |
| Microservices | Rejected. One laptop, one team. A modular monolith is simpler and safer |
| JWT stateless auth | Rejected. Local, single-user, needs revocation. Server-side sessions fit better (D-003) |
| Browser-side offline database for business data | Rejected. Backend is local. It adds sync and conflict risk for no benefit (C-1) |

### 1.3 Quality drivers (in priority order)
1. Financial correctness and data integrity.
2. Data recoverability (backup/restore).
3. Security on a shared laptop.
4. Simplicity of operation for non-technical staff.
5. Maintainability by a small team using AI assistance.
6. Performance at 10,000 customers.
7. Future migration option (not built now).

## 2. System Context

```mermaid
flowchart LR
  Staff[Staff users, one at a time] --> Browser[Chrome or Edge on the laptop]
  Browser -->|HTTP localhost| App[Spring Boot application service]
  App --> DB[(Local MySQL)]
  App --> Files[(Local attachment and backup folders)]
  App -->|HTTPS when online| WA[WhatsApp Business Cloud API]
  App -->|HTTPS when online| Lic[Vendor licensing service]
  App --> USB[(External backup drive)]
```

Everything inside the laptop works without internet. WhatsApp and licensing are the only external dependencies.

## 3. Logical Architecture

### 3.1 Runtime view (one laptop)

| Component | Role |
|---|---|
| Angular 21 application | Compiled static files served by the Spring Boot application at one local URL |
| Spring Boot application | REST API, business logic, security, scheduler, outbox worker, backup engine, license client |
| MySQL service | Authoritative data |
| File store | Attachments, backups, receipts, logs, configuration |
| OS services | Run MySQL and the application at boot (DOC-05) |

Serving Angular from the backend gives one origin: no cross-origin configuration, simpler cookies and CSRF, one port to manage.

### 3.2 Backend: modular monolith

One deployable application, divided into modules with clear boundaries. A module exposes services to others. It never reaches into another module's tables directly.

| Module | Responsibility |
|---|---|
| `identity` | Users, roles, permissions, sessions, lockout, provisioning, password policy |
| `audit` | Append-only audit and login history |
| `settings` | Business profile, system settings, branding, numbering |
| `customers` | Customers, addresses, connections, status history |
| `catalog` | Packages, prices, additional services, charge types and rates, taxes |
| `employees` | Employee records |
| `installations` | Installation workflow, assignments, equipment used |
| `billing` | Billing runs, invoices, lines, credit notes, charges, numbering |
| `payments` | Payments, allocations, refunds, receipts, ledger, balances |
| `attachments` | Upload, validation, storage, thumbnails, access control, integrity |
| `complaints` | Tickets and history |
| `network` | Zones, incidents, affected connections |
| `inventory` | Items, stock transactions, serials, customer equipment |
| `communication` | Templates, rules, consent, outbox, WhatsApp client, delivery log |
| `reports` | Queries, filters, Excel/PDF export |
| `backup` | Backup engine, retention, verification, restore |
| `licensing` | Activation, entitlement verification, grace period, read-only mode |
| `scheduler` | Persistent job runner, catch-up, heartbeat |
| `system` | Health, maintenance mode, disk monitoring, configuration |

Dependency rule: `payments` depends on `billing`, `customers`, `attachments`; `communication` depends on `billing`, `network`, `customers`; nothing depends on `reports`; `identity` and `audit` are foundation modules used by all.

### 3.3 Layering inside each module

| Layer | Responsibility | Rules |
|---|---|---|
| Controller (REST) | HTTP mapping, DTO validation, permission annotation | No business logic. No entity exposure |
| Application service | Use cases, transactions, authorization checks, audit | One transaction per use case |
| Domain | Entities, value objects, business rules | Money and status rules live here |
| Repository | Data access via Spring Data JPA | No business rules. Explicit queries for reports. Pagination |
| Integration adapters | WhatsApp, licensing, file system, mysqldump, USB | Behind interfaces so they can be replaced or faked in tests |

DTOs separate API from persistence. Entities are never returned to the browser.

### 3.4 Cross-cutting concerns

| Concern | Approach |
|---|---|
| Authentication | Server-side session in DB (DOC-06) |
| Authorization | Method-level permission checks plus data-scope filters in services (not only in controllers). Default deny |
| Validation | Bean validation on DTOs plus domain rules in services |
| Errors | One standard error format (type, title, status, detail, field errors, correlation ID). No stack traces to the browser |
| Transactions | Service-level. Financial operations use pessimistic or optimistic locking as specified in DOC-07 §8 |
| Idempotency | Idempotency key on payment, refund and reversal creation |
| Audit | Application-level audit for sensitive actions, written in the same transaction |
| Time | All timestamps UTC in storage. Business time zone setting for display and for "billing day" calculation |
| Configuration | Layered: defaults in application, environment file in data folder, business settings in DB |
| Logging | Structured logs with correlation ID. Sensitive data masked |
| Localization | Message resources prepared for English now, Urdu later. Unicode everywhere |
| API versioning | `/api/v1`. Backward-compatible changes within a version |
| Pagination/sort/filter | Standard parameters. Page size cap. Default sort stable |

## 4. Frontend Architecture (summary, full doc 11 later)

| Topic | Decision |
|---|---|
| Structure | Standalone components, feature areas lazy-loaded by route, shared UI library |
| State | Signals and RxJS services. No global store unless needed. State cleared on logout |
| Forms | Angular Reactive Forms with shared validators and error display |
| Styling | Bootstrap 5 CSS and custom CSS. Own components for modal, toast, dropdown, tabs, pagination (no Bootstrap JavaScript, to avoid DOM conflicts) (D-020) |
| Icons | Bootstrap Icons |
| Routing and access | Route guards and a permission directive hide unavailable items. Cosmetic only. Backend decides |
| HTTP | Interceptors for credentials/CSRF, error normalization, session-expired handling, loading state |
| Session safety | On logout or timeout: clear in-memory state, caches, blob URLs and any browser storage keyed to the user. No passwords or tokens in browser storage |
| Offline/PWA | Service worker caches app shell only. API data is not cached. IndexedDB only for non-sensitive preferences (for example table column choices). No financial or file queue (D-014) |
| Charts | One lightweight library for dashboards (candidate: Chart.js) |
| Role-based UI | Navigation, dashboards and actions come from the permissions returned after login |

## 5. Authentication and Authorization Architecture (summary, DOC-06 has detail)

- Login creates a random opaque session token. Only its hash is stored in `user_session`.
- Token travels in an HttpOnly, SameSite=Strict cookie. State-changing requests carry a CSRF token.
- One active interactive session: a new login ends the previous one and logs the event.
- Idle and absolute timeouts are enforced by the backend.
- Permissions and roles are checked on each request using a cached permission set invalidated by a role-version counter, so changes take effect immediately.
- Sensitive operations require recent password re-entry.

## 6. Key Runtime Flows

### 6.1 Monthly billing (scheduler)
1. Scheduler wakes, finds due "billing run" for the period (including missed periods).
2. Claims the run in `scheduled_job_run` (unique key per period). If already claimed or complete, stops.
3. For each Active connection without an invoice for the period, creates invoice and lines in a transaction, takes the next gapless number, writes ledger entry.
4. Unique constraint (connection, period) is the final guard against duplicates.
5. Marks run complete with counts. Failures are recorded per connection and retried.
6. Reminder rules create outbox entries (communication module) in the same run or on the next tick.

### 6.2 Payment recording
1. UI submits payment with idempotency key, allocations (or "auto"), method, reference, proof file references.
2. Backend validates permission, customer state, method rules (reference/proof required), amounts, duplicate reference.
3. One transaction: insert payment, allocations, ledger entries, update cached balance, issue receipt number, audit entry.
4. Response returns payment and receipt identifiers. UI offers print/PDF.
5. If the same idempotency key arrives again, the original result is returned and nothing is duplicated.

### 6.3 Message outbox
1. Event (reminder rule, incident, manual send) writes a message to the outbox with a unique business key (prevents duplicates).
2. A worker takes pending messages whose next-attempt time is due, only if internet and credentials exist.
3. Sends via WhatsApp adapter. Records accepted/failed with reason. Failed messages retry with backoff up to a limit, then wait for manual retry.
4. Worker never blocks business transactions.

### 6.4 Backup (DOC-08)
Scheduler triggers backup service → consistent database dump → attachment copy → archive and encrypt → checksum → copy to external destination → verify → record history → apply retention.

### 6.5 License check (DOC-17 later)
At start and periodically: verify stored signed entitlement locally. If online, refresh from vendor. Offline: honor grace period. State drives normal / warning / read-only.

### 6.6 Attachment upload and view
Upload to temporary area → validate size and real content type → generate stored name → checksum → move to permanent folder → insert metadata and link in one transaction → thumbnail. Viewing goes through a permission-checked endpoint that streams the file. Files are never served statically.

## 7. Scheduler Architecture

| Aspect | Design |
|---|---|
| Engine | Spring scheduling with a persistent job table. No external scheduler |
| Jobs | Billing run, reminder evaluation, outbox processing, backup, retention cleanup, license validation, integrity checks, session cleanup, disk check |
| Persistence | Each run recorded with job name, scheduled period, status, started/finished, result |
| Catch-up | On startup and on wake, jobs compare "last completed period" with "expected" and run what was missed (bounded) |
| Idempotency | Job key plus database unique constraints |
| Instance control | One running instance. A startup lock prevents two application processes from using the same data |
| Heartbeat | Updated regularly. Health page shows staleness |
| Pause | Maintenance mode pauses jobs |

## 8. Offline Architecture Summary

| Situation | Behavior |
|---|---|
| No internet | All core functions work. WhatsApp messages queue. License uses grace period |
| Browser refreshed/closed | Session persists until timeout. No data loss (data is on the server) |
| Laptop restarted | Services start at boot. Jobs catch up |
| Backend/DB down | UI shows a clear "service unavailable" state and retries. It does not store financial entries in the browser |

## 9. Integration Architecture

| Integration | Pattern |
|---|---|
| WhatsApp Business Cloud API | Outbound only. Adapter plus outbox. Credentials encrypted and managed by backend. Approved templates for business-initiated messages. Opt-in required. Delivery/read status needs a public callback and is **not** available on a closed laptop (decision C-3) |
| Licensing service | Outbound HTTPS. Signed entitlements verified with embedded public key. Activation requires internet |
| External drive | File copy with verification. Detect and warn if missing |
| Excel/PDF | Generated by backend |
| Future: LAN/mobile/cloud | Not built. Keep bind address and database URL externalized. No code assumes "localhost" beyond configuration |

## 10. Security Architecture Summary (detail in doc 16, 37, 38)

| Area | Design |
|---|---|
| Network | App and MySQL listen on 127.0.0.1 only. No inbound firewall rule |
| Process isolation | Services run under a dedicated low-privilege account. Data folder not readable by ordinary Windows users |
| Database access | Dedicated MySQL account with minimum rights on one schema. No remote root. Audit table protected from update/delete at database level |
| Secrets | Generated at install, stored with restrictive permissions (and OS-protected where available). Never in logs, never in browser |
| Web security | CSRF protection, secure cookie attributes, CSP, frame denial, no reflected errors |
| Uploads | Allow-list, content verification, random names, outside web root, authenticated serving |
| Backups | Hybrid encryption. Private key held offline in the recovery kit |
| Licensing | Asymmetric signatures. No private keys on client |
| Limitation | OS administrator or physical disk access can read local data. Mitigate with laptop security (Windows account passwords, disk encryption such as BitLocker recommended) |

## 11. Architecture Decisions Summary

See Decision Log D-001 … D-020 in DOC-01 §10. Additional architectural decisions:

| ID | Decision |
|---|---|
| D-021 | Application server port configurable (default proposed 8080). Port conflict detected at install |
| D-022 | Health endpoint available on loopback for the service wrapper and the System Health page |
| D-023 | Reports use read-optimized explicit queries, never entity graphs |
| D-024 | Excel and PDF generation done server-side to keep the browser light and consistent |
| D-025 | Optimistic locking (version column) on editable master data. Pessimistic locks only on number sequences and balances |

## 12. Candidate Technology and Dependency List

Dependencies must stay minimal. Anything not listed needs a decision record.

| Area | Candidate |
|---|---|
| Runtime | Java LTS (current LTS at start of development, bundled with installer) |
| Backend framework | Spring Boot (latest stable at start, then pinned), Spring Web, Security, Data JPA, Validation, Actuator (restricted) |
| Database | MySQL 8.4 LTS or then-current LTS, official JDBC driver |
| Migrations | Flyway |
| Excel | Apache POI (streaming mode) |
| PDF | One of OpenPDF or an HTML-to-PDF library, chosen in doc 27/50 |
| Image handling | Java built-in image I/O. Optional small library for WebP/HEIC |
| Content type detection | File signature checks for the allowed types. Heavy detection libraries avoided |
| Password hashing | bcrypt from Spring Security. Argon2id optional with one extra library |
| Cryptography | Standard JDK providers (AES-GCM, RSA-OAEP) for backups |
| Testing | JUnit, Spring test support, a MySQL test instance (container or local) |
| Frontend | Angular 21, RxJS, Bootstrap 5 CSS, Bootstrap Icons, one chart library |
| Service wrapper (Windows) | A small open-source service wrapper chosen in DOC-05 |
| Not used | Angular Material, PrimeNG, JWT libraries, ORM alternatives, message brokers, Redis, Elasticsearch |

## 12.1 Source Repository Layout (conceptual)

```
/docs                 documentation package
/backend              Spring Boot application (module packages as in §3.2)
/frontend             Angular application
/installer            installer and service scripts (later)
/tools                provisioning and support tools (later)
```

## 13. Risks and Mitigations (architecture level)

| Risk | Mitigation |
|---|---|
| Laptop sleeps, lid closed | Installer sets power plan. Health page warns. Jobs catch up |
| Double billing or double payment | Database constraints, idempotency keys, tests |
| Backup unreadable | Verification, restore drills, recovery kit procedure |
| Schema change breaks data | Flyway migrations, pre-upgrade backup, rollback by restore |
| Heavy report slows daily work | Read-optimized queries, indexes, background export |
| Dependency sprawl | Approved list above |
| AI-generated code drifts from design | Documents as source of truth, small increments, review checklist (DOC-01 §13) |

## 14. Open Architecture Items

| ID | Item | Where resolved |
|---|---|---|
| A-01 | Windows service wrapper choice | DOC-05 / doc 49 |
| A-02 | PDF library choice | doc 27 |
| A-03 | Delivery/read status for WhatsApp (relay/tunnel) | Q-06 |
| A-04 | Point-in-time recovery with MySQL binary logs | Optional, DOC-08 §14 |
| A-05 | Encryption at rest for sensitive attachments | doc 37 Data Protection Policy |
