# 13 — Backend Implementation Guide

| Field | Value |
|---|---|
| Document ID | DOC-13 |
| Version | 0.1 (Draft) |
| Date | 2026-11-18 |
| Covers original deliverables | #12 Backend Architecture, #13 Authentication and Authorization Architecture (implementation level), #15 Integration Architecture (backend side) |
| Related | DOC-04 (architecture), DOC-09 (rules), DOC-10 (tables), DOC-11 (API), DOC-12 (permissions) |
| Use | How to structure the Spring Boot code and the exact algorithms for money, billing, messaging, sessions and files. Free AI models must follow the algorithms here instead of inventing their own. |

---

## 1. Project Structure

```
backend/
  src/main/java/<base>/isp/
    common/        base types, error model, time (Clock), money helpers, ids, paging, validation
    security/      session filter, CSRF, permission evaluation, password policy, headers
    identity/      users, roles, permissions, sessions, provisioning, recovery
    audit/         audit and login history
    settings/      business and system settings, numbering, branding
    customers/     customers, addresses, connections, history, import
    catalog/       packages, prices, services, charge types, rates, taxes, zones
    employees/
    installations/
    billing/       invoices, billing runs, credit notes, customer charges
    payments/      payments, allocations, receipts, refunds, ledger, balances, approvals
    attachments/
    complaints/
    network/       incidents
    inventory/
    communication/ templates, rules, outbox, consent, WhatsApp adapter
    reports/       report definitions, exports
    backup/        engine, crypto, retention, restore
    licensing/     client, verifier, state
    scheduler/     job runner
    system/        health, maintenance, disk, info
  src/main/resources/
    application.yml (+ profiles dev, test, prod)
    db/migration/  V001__..., V002__...
    static/        built Angular app (copied at build)
  src/test/java/   mirrors main
```

Each module has sub-packages: `api` (controllers and request/response DTOs), `application` (services/use cases), `domain` (entities, enums, rules), `repository`, `integration` (adapters, if any).

## 2. Layer Rules

| Layer | Allowed | Forbidden |
|---|---|---|
| Controller | HTTP mapping, DTO validation, permission declaration, calling one application service method | Business rules, repository calls, entities in responses, transactions |
| Application service | Use case orchestration, `@Transactional`, authorization and scope checks, audit, calls to other modules' services | HTTP types, direct access to another module's repositories |
| Domain | Entities, enums, value objects (`Money`), pure rules (state transitions, calculations) | Spring web/security types |
| Repository | Spring Data interfaces, explicit queries (JPQL/native for reports), paging | Business rules |
| Integration adapters | WhatsApp client, license client, filesystem store, dump process runner | Business decisions (they return results, services decide) |

Rules:
1. Public IDs: APIs use `publicId`. Services convert to internal IDs once at the boundary.
2. DTOs are separate classes per use case. Mapping is explicit (hand-written mappers). No entity is ever serialized.
3. Entities use optimistic locking (`version`). Append-only tables have no update methods.
4. `Money` value type wraps exact decimal with scale 2 and half-up rounding. No `double`/`float` anywhere in money paths.
5. Time comes from an injectable `Clock` (UTC) and a `BusinessTime` helper (business zone for dates). Tests set the clock. Never call "now" directly.
6. Enums map to string columns. Status transitions live in the domain (a transition table per aggregate).
7. Native SQL is only for reports and locking queries. Always parameterized.
8. Logging uses placeholders. Never log passwords, tokens, CNIC numbers, full request bodies, or file contents.

## 3. Cross-Cutting Implementation

### 3.1 Request pipeline (order)
1. Correlation ID filter (generate UUID, set response header and log context).
2. Maintenance-mode filter (503 `SYSTEM_MAINTENANCE` except allowed paths).
3. Security headers filter.
4. CSRF check for state-changing methods (cookie/header double-submit pattern).
5. Session authentication filter: read cookie → hash token → find active session → check idle/absolute expiry → load permission set (cached by user + `role_version`) → set security context → update `last_activity_at` (at most once per 30 seconds; not for `/auth/session`).
6. License read-only filter: for write methods on business endpoints when state is `*_READONLY` → 403 `LICENSE_READ_ONLY` (allow list: auth, backup, restore, license, system).
7. Forced-password-change filter: until changed, only `/auth/change-password`, `/auth/logout`, `/auth/me` allowed.
8. Method-level permission check (annotation on controller or service methods), data scope applied in services.

### 3.2 Permission declaration
- Every controller method has a permission annotation naming one or more permission codes (any-of / all-of). A startup test scans all endpoints and fails if one has none (except an explicit public allow-list).
- Services call a `CurrentUser` helper: `has(code)`, `scopeOf(code)` returns ALL / ASSIGNED / OWN_CREATED, `employeeId()`.
- Data scope in queries: for ASSIGNED add a condition on assignments of the user's employee; for OWN_CREATED filter on `created_by`. Records outside scope behave as not found.
- Re-authentication: annotation `requiresRecentAuth` checks the session's `reauth_at` within the window, else 403 `AUTH_REAUTH_REQUIRED`.

### 3.3 Error mapping
| Exception (domain) | HTTP / errorCode |
|---|---|
| ValidationException (field errors) | 400 `VALIDATION_FAILED` |
| NotFoundException | 404 `NOT_FOUND` |
| PermissionDeniedException | 403 `PERMISSION_DENIED` |
| BusinessRuleException(code) | 422 with that code |
| StateTransitionException | 409 `INVALID_STATE_TRANSITION` |
| OptimisticLockException | 409 `CONFLICT_VERSION` |
| DuplicateException | 409 `DUPLICATE_VALUE` |
| IdempotencyConflictException | 409 `IDEMPOTENCY_CONFLICT` |
| Any other | 500 `INTERNAL_ERROR` (log with stack trace and correlation ID, generic message to client) |

### 3.4 Audit
`AuditService.record(action, entityType, entityId, summary, details)` writes into `audit_log` **inside the caller's transaction**. Actions are constants (for example `PAYMENT_CREATED`, `PAYMENT_REVERSED`, `USER_ROLE_CHANGED`). Details contain old/new values for changes (no passwords, no full CNIC; mask to last 4 digits).

The runtime MySQL account must have `SELECT, INSERT` on `audit_log` and `login_history`, with no `UPDATE` or `DELETE` on either table. Do not grant blanket schema-level write privileges, because MySQL's additive grants would bypass table-level restrictions; provision required writes on application tables individually. Keep schema-owner/migration credentials separate from the runtime account. The same `audit.view` permission protects both paginated query endpoints.

### 3.5 Configuration
- `application.yml` defaults. Environment file in the data folder overrides (ports, data root, database URL).
- Secrets (database password, app encryption key) read from protected files, never from the repository.
- Server binds to `127.0.0.1`. The port is configurable (default 8080).
- Profiles: `dev` (sample data, relaxed password rules allowed only here), `test`, `prod` (default).

### 3.6 Database access
- Flyway runs at startup. Failure to migrate = application does not start and reports a clear error.
- Connection pool small (for example 10). Isolation default repeatable-read. Locking queries use `SELECT … FOR UPDATE` in a fixed order (customer_balance → payments → invoices by ascending id) to avoid deadlocks.
- Time zone of the JDBC session is UTC.

### 3.7 Testing structure
Unit tests for domain rules and calculations (no Spring). Service tests with a real MySQL test instance (not an in-memory substitute) for locking, uniqueness and migration behavior. API tests (MockMvc) for permissions, validation and error formats. A shared test-data builder creates customers, packages, invoices. Fixed clock in tests. Tests must exist for every algorithm in §4.

## 4. Algorithms

### 4.1 Number allocation
1. Inside the business transaction, `SELECT … FOR UPDATE` the `number_sequence` row for the key.
2. Value = `next_value`; set `next_value = next_value + 1`; apply yearly reset if configured.
3. Format with prefix and zero padding (DOC-09 §4).
4. A rollback releases the lock and the increment, so issued numbers stay gapless.

### 4.2 Record payment (POST /payments)
1. **Idempotency:** insert (or look up) the `idempotency_key` row. Same key + same request hash → return the stored result. Same key + different hash → 409.
2. **Authorize:** `payment.create`; if `overrideProof` then `payment.proof.override`. Customer exists, not archived.
3. **Validate** (DOC-09): amount > 0; method active; `receivedAt` not in the future (+5 min) and within `payments.max_backdate_days`; reference format and presence if the method requires it.
4. **Duplicate warning:** if a non-reversed payment exists with the same normalized reference, return `DUPLICATE_REFERENCE_WARNING` unless `acknowledgeWarnings`. Same for duplicate proof file (checksum).
5. **Proof rule:** if method requires proof: at least one active proof attachment (by `proofAttachmentIds`) else, if `overrideProof` with reason, accept and store override fields, else `PROOF_REQUIRED`.
6. **Lock:** `customer_balance` row (create if missing), then candidate invoices ascending by id.
7. **Allocate:** manual allocations are validated (each ≤ invoice outstanding, sum ≤ amount, invoices belong to the customer and are ISSUED/PARTIALLY_PAID). Automatic: invoices with outstanding > 0 ordered by due date then number, take `min(remaining, outstanding)` until the amount is used or invoices run out.
8. **Write:** insert payment (CONFIRMED), allocations (ACTIVE), update each invoice's `paid_amount` and status (§4.9), insert one ledger credit entry for the full amount (type PAYMENT), decrease `customer_balance.net_balance` by the amount.
9. **Receipt:** allocate receipt number (§4.1), compute `balance_after`, build `snapshot_json`, insert receipt.
10. **Link proofs:** create `attachment_link` rows to the payment.
11. **Audit** `PAYMENT_CREATED` (and `PAYMENT_PROOF_OVERRIDE` when used). Commit.
12. Return payment, allocations, `unallocatedAmount`, receipt, balance after.
Everything in one transaction. Any failure rolls back everything, including the idempotency row.

### 4.3 Unallocated credit and auto-apply
- Unallocated amount of a payment = amount − sum(ACTIVE allocations) − sum(COMPLETED refunds linked to this payment).
- Customer credit available = max(−net_balance, 0).
- **Auto-apply** (when `billing.auto_apply_credit` is true): after a new invoice is issued, take the customer's CONFIRMED payments with unallocated > 0, oldest first, and create allocations (allocated_by null = system) up to the invoice outstanding. Update the invoice and write no new ledger entry (the payment credit was already booked).

### 4.4 Reverse payment
1. Preconditions: payment CONFIRMED; no COMPLETED refund linked; reason 5–500 chars; recent re-authentication. If the user only holds `payment.reverse.request` (or maker-checker is enforced), create an `approval_request` and return 202 instead. The approver's decision triggers the steps below with the requester recorded.
2. Lock balance, payment, affected invoices.
3. Mark every ACTIVE allocation REVERSED. Recompute each invoice `paid_amount` and status.
4. Payment status REVERSED with reason, user, time.
5. Ledger: one debit entry PAYMENT_REVERSAL for the full amount (same `entry_group` as a descriptive link to the original). `net_balance += amount`.
6. Receipt status VOID with reason. Proof attachments stay (financial attachments are never deleted).
7. Audit `PAYMENT_REVERSED`. Commit.

### 4.5 Refund
1. Checks: amount > 0; not more than customer credit available; if a payment is linked, not more than that payment's unallocated amount.
2. Maker-checker routing as above (status PENDING_APPROVAL, nothing booked until approved).
3. On completion: refund COMPLETED, ledger debit REFUND, `net_balance += amount`, audit. Proof (REFUND_PROOF) is required for non-cash refunds (same method rules).

### 4.6 Credit note
Amount ≤ invoice outstanding (total − paid − credited). Insert credit note, `invoice.credited_amount += amount`, recompute status, ledger credit CREDIT_NOTE, `net_balance −= amount`, audit. (To give money back for a fully paid invoice: reverse the payment first, then cancel or credit the invoice.)

### 4.7 Cancel invoice
Allowed only if `paid_amount = 0` and `credited_amount = 0`. Status CANCELLED with reason. Ledger credit INVOICE_CANCELLATION for the total, `net_balance −= total`. `recurring_key` set to NULL (period may be re-billed). Pending one-time charges that were invoiced return to PENDING. Audit.

### 4.8 Customer charge and installation invoice
- One-time charges are created PENDING (`customer_charge`). A manual or installation-completion action turns selected pending charges into a ONE_TIME invoice (one line per charge, unit price/quantity stored). Charges become INVOICED and link to the invoice.
- Installation completion: for each `installation_charge` create a `customer_charge` (source INSTALLATION), then invoice them in the same transaction.

### 4.9 Invoice status and amounts
`outstanding = total − paid_amount − credited_amount`. Status: CANCELLED if cancelled; else PAID if outstanding ≤ 0; else PARTIALLY_PAID if paid + credited > 0; else ISSUED. OVERDUE is computed at read time. Cached `paid_amount`/`credited_amount` are updated only inside the payment/credit/cancel transactions above.

### 4.10 Billing evaluation and run
**Settings used:** billing day, due offset, proration, suspended policy, auto-apply, max catch-up periods.

1. **Which periods:** a period is a calendar month. Period P is *due* when today (business zone) ≥ the billing date of P (day `billing.day_of_month` of that month). Find due periods without a COMPLETED `BILLING` job run (key `YYYY-MM`), oldest first, up to `billing.max_catchup_periods`. Older gaps need a manual run (`POST /billing/runs`).
2. **Claim:** insert `scheduled_job_run(BILLING, YYYY-MM)`. If it already exists as COMPLETED/RUNNING by another worker, skip. Create a `billing_run` record.
3. **Eligible connections:** status ACTIVE (and SUSPENDED only when `billing.suspended_billing` = BILLED), activation date on or before period end, no non-cancelled RECURRING invoice for (connection, period).
4. **Billable-from date:** if proration is enabled and `last_activated_on` falls inside the period (first activation or reactivation after the billing date), billable-from = that date; otherwise the period start. `billable_days = period_end − billable_from + 1`; `days_in_period` is the month length.
5. **Lines:** package line at `connection.monthly_price`; each active `connection_service` price. Prorated lines use the formula in DOC-09 §6 and are typed PRORATION when `billable_days < days_in_period`. Tax per line from package/service tax settings (prices tax-exclusive by default).
6. **One transaction per invoice:** lock the customer's balance row → allocate invoice number → insert invoice (issue date = today, due date = today + offset, `recurring_key`) and lines → ledger debit INVOICE → `net_balance += total` → auto-apply credit (§4.3). On unique-key violation on `recurring_key`: count as skipped (not an error). Other errors are recorded per connection; the run continues.
7. **Finish:** update `billing_run` counts and the job run status (COMPLETED, or COMPLETED_WITH_ERRORS so it is retried on the next tick for failed connections only).
8. **Sweep:** a daily job repeats steps 3–6 for the **current** period only, so connections activated or reactivated after the main run get their (prorated) invoice. Key `BILLING_SWEEP` / date.
9. **Preview:** same selection and calculation without writing.
10. The same logic serves scheduled, catch-up and manual runs. Idempotency comes from the `recurring_key` constraint, not from the job table.

### 4.11 Balance reconciliation (daily job `RECONCILE`)
For each customer: recompute `SUM(debit) − SUM(credit)` and compare with `customer_balance.net_balance`; recompute each invoice's `paid_amount` from ACTIVE allocations and `credited_amount` from credit notes. Differences are written to the audit log and raise a Health warning. The ledger is the authority; an Owner-only "repair cache" action rewrites caches from the ledger (audited).

### 4.12 Receipt and printing
Receipt rendering uses only `snapshot_json` and the business branding. First print by a user records ORIGINAL. Any later print records DUPLICATE and renders "DUPLICATE COPY". A VOID receipt renders "VOID / REVERSED". PDF is generated server-side, A4 or thermal width from the requested format.

### 4.12a Messaging: reminder generation (job `REMINDER_EVAL`, daily at `communication.reminder_send_time`)
For each active rule with offset d: invoices with `due_date = today − d` (so d = −3 means due in 3 days), status not CANCELLED/PAID, outstanding > 0. For each, if the customer has an opt-in, a valid WhatsApp number and the template is APPROVED: insert an outbox row with business key `rule:<ruleId>:invoice:<invoiceId>` (unique). Existing key = skip. Parameters come from the invoice (customer name, invoice number, amount due, due date, package, payment instructions).

### 4.13 Outbox worker (job `OUTBOX`, every minute)
1. If WhatsApp credentials are missing or the internet check fails: do nothing (no attempts consumed).
2. Select up to N rows `PENDING` with `next_attempt_at ≤ now` (or null), scheduled time reached. Mark `SENDING` (status update with a condition, so only one worker claims each row).
3. Send through the adapter with a timeout. Success → `ACCEPTED`, store provider message ID, log. Transient error (timeout, 5xx, rate limit) → attempts + 1, `PENDING` with next attempt from the backoff list; after `retry_max_attempts` → `FAILED`. Permanent error (invalid number, template rejected, policy block) → `FAILED` with reason.
4. Rows stuck in `SENDING` longer than `communication.stuck_sending_minutes` return to `PENDING` on the next tick (small risk of a duplicate send is accepted and documented).
5. Never run inside a business transaction. Never block API requests.
6. Respect adapter rate limits (a few messages per second).

### 4.14 Incident notifications
Creating an incident computes affected connections (all active connections for ALL; by zone for ZONE/AREA; the given list for SELECTED) and stores them. `notify-outage` creates outbox rows for connections whose customer is opted in and has a valid WhatsApp number, with business key `incident:<id>:outage:<customerId>` (one message per customer even with several connections). Others are reported as skipped with reasons. Resolution with `notifyRestoration` does the same with key `...:restoration:...`.

### 4.15 Scheduler
- A single tick (every minute) evaluates jobs: BILLING, BILLING_SWEEP, REMINDER_EVAL, OUTBOX, BACKUP, RETENTION, LICENSE_VALIDATE, RECONCILE, ATTACHMENT_PURGE, ATTACHMENT_INTEGRITY, SESSION_CLEANUP, DISK_CHECK, HEARTBEAT.
- Each execution is recorded in `scheduled_job_run` (unique per job + period key). A job claims its key before running; a second claimer does nothing.
- On application start: mark any job left RUNNING from a previous process as FAILED, then evaluate catch-up: for each periodic job compute expected keys since the last COMPLETED one (bounded) and run what is missing, in order, after a short startup delay.
- Maintenance mode pauses all jobs. Jobs use the injected Clock so tests can simulate time.
- A heartbeat record (updated every minute) feeds the Health page.

### 4.16 Attachment pipeline
Upload: check permission and parent → check size limit from category and request limit → stream to the temp folder → detect real type by signature (JPEG, PNG, WebP, PDF) and compare with allowed list → for images optionally re-encode/resize and strip GPS per setting → compute SHA-256 → duplicate check (warning) → generate stored name and relative path by category and year/month → move into place → insert attachment + link → create thumbnail (images) → audit → commit. A failure at any step removes temp and moved files. Serving: permission and scope check → stream with safe headers → write access log for sensitive categories. Delete (non-financial): mark `DELETED_PENDING_PURGE` with `purge_after = now + purge delay`; the purge job physically removes after that date. Void (financial): status VOIDED with reason, file kept.

### 4.17 Login and sessions
1. Normalize username (lower case). Look up user. If not found, run a dummy password hash to equalize timing, return `AUTH_INVALID_CREDENTIALS`.
2. If locked (`locked_until` in the future) → `AUTH_ACCOUNT_LOCKED`. If inactive → `AUTH_ACCOUNT_INACTIVE`.
3. Verify password. On failure: `failed_attempts + 1`; at the limit set `locked_until`; write login history; return generic error.
4. On success: reset counters; end all other sessions for the same laptop (reason SUPERSEDED); create session: random 256-bit token, store only its hash, set idle and absolute expiry; set cookie; write login history and audit; return profile and permissions.
5. Idle expiry slides on each authenticated request. Expired sessions are rejected (`AUTH_SESSION_EXPIRED`) and marked ended (TIMEOUT).
6. Logout, password change, deactivation, role change affecting the user, restore → end sessions appropriately.
7. Re-auth: valid password → set `reauth_at` on the session.
8. Role/permission change → increment `role_version` of affected users; the permission cache entry is keyed by (user, role_version).

### 4.18 Bootstrap-admin command
1. Start the application context in "command mode" (no web server, no scheduler).
2. If `business` already has a row → exit with a clear message (no changes).
3. Run migrations. Seed reference data (DOC-09 §7, DOC-12).
4. Create business (name from prompt), deployment ID (UUID), number sequences, default settings.
5. Create the first Owner (prompt for username and full name). Password: generate or read from a hidden prompt. Hash it; set `must_change_password`.
6. Print the one-time credentials to the console only. Never log them.
7. Generate and show the recovery code once (store only its hash).
8. Write audit `SYSTEM_PROVISIONED` with the OS user name. Exit with code 0.

### 4.19 Maintenance mode and license state
`application_configuration.maintenance_mode` (and an in-memory cache refreshed each minute and on change) drives the maintenance filter. License state comes from `license_cache` evaluated at start and hourly by the verifier (DOC-16); the read-only filter reads the cached state.

### 4.20 Health checks
Database ping and latency; free disk on data, attachment and backup volumes; last successful backup age; last external copy age; scheduler heartbeat age; outbox backlog and failure count; license state; reconciliation result. Results are computed on demand (cached 30 seconds) for `/system/health`.

## 5. Coding Rules for AI-Generated Code (checklist)

1. Follow layers (§2). A controller never touches a repository.
2. Money is `Money`/BigDecimal with scale 2. No floating point.
3. Every endpoint has a permission declaration. Add a test per role.
4. Every state change on financial data runs the §4 algorithm exactly (lock order, ledger entry, cache update, audit).
5. No update or delete statements on append-only tables.
6. Use the Clock. Do not call `now()` directly.
7. New table or column = new Flyway migration. Never edit an old one.
8. No new dependencies without approval (DOC-04 §12).
9. Validate input at the boundary with DOC-09 rules; return the error format in DOC-11.
10. Write tests first for algorithms in §4.2–4.10.

## 6. Definition of Done (backend task)

Code follows §2; endpoint(s) match DOC-11; permissions match DOC-12; tables match DOC-10; validations match DOC-09; algorithm matches §4; unit and service tests pass; permission/denial tests exist; audit entries written; no new warnings from the build; `AI_STATE.md` updated.