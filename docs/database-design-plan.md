# 07 — Database Design Plan

| Field | Value |
|---|---|
| Document ID | DOC-07 |
| Version | 0.1 (Draft) |
| Date | 2026-11-17 |
| Related | DOC-03 SRS, DOC-04 Architecture, DOC-06 Users & Roles, DOC-08 Backup, CR-001 |
| Purpose | Plan of tables, relationships and integrity rules. This is not the final schema. The ERD, Data Dictionary, Indexing Strategy and Financial Integrity Rules (docs 19–25) refine it. No SQL here. |

---

## 1. Principles

1. One MySQL schema holds all business data for all users of the laptop. No per-user or per-role databases.
2. Financial and historical records are never hard-deleted.
3. Transaction-time prices are stored on the transaction.
4. Database enforces what it can (keys, unique rules, not-null, check rules), the application enforces the rest.
5. Every schema change is a versioned migration. No manual edits.
6. Design for 10,000 customers, 20,000 connections, about 1.2 million invoices, 100,000 attachments.
7. Reports read through explicit, indexed, paginated queries.

## 2. Conventions

| Topic | Decision |
|---|---|
| Engine and charset | InnoDB. utf8mb4 with a collation suitable for Urdu and English text |
| Table names | Singular, snake_case, as in the master brief list |
| Primary keys | Internal `BIGINT` auto-increment (compact, fast joins) |
| Public identifiers | Externally exposed entities also have a `public_id` UUID used in APIs and URLs, so internal IDs and counts are not exposed (D-005) |
| Business numbers | Human-readable numbers (customer code, connection code, invoice, receipt, installation, complaint, incident) in separate columns, generated from controlled sequences |
| Money | Exact decimal (for example precision 14, scale 2). Currency stored at business level (PKR) and on transactions |
| Timestamps | UTC date-time with fractional seconds. Business dates (due date, billing period) stored as dates in the business time zone |
| Common columns | `created_at`, `created_by`, `updated_at`, `updated_by`, `version` (optimistic locking) on mutable tables |
| Status fields | Lookup-backed or constrained values. Documented transitions |
| Soft state | `status`/`archived_at`/`voided_at` instead of delete |
| Foreign keys | Enforced. Restrict by default. Cascade only for pure child rows with no history value |
| Boolean/flags | Explicit not-null with defaults |
| Text search | Indexed prefix search and exact lookups first. Full-text only if proven necessary |
| Encryption | No application-level encrypted columns by default. Secrets (WhatsApp token) stored encrypted. Sensitive fields policy in doc 37 |

## 3. Table Catalogue (planned)

Marked **P2** = optional/later phase. "Key" lists main columns conceptually.

### 3.1 Business and configuration
| Table | Purpose | Key columns / notes |
|---|---|---|
| business | The single ISP business of this installation | name, contact, time zone, currency, business_id (for licensing), initialized flag |
| business_address | Business addresses | business, type, address lines, city |
| business_setting | Business-level settings | key, value, type (billing day, due offset, proration, session policy, limits) |
| system_setting | Technical settings | key, value (ports, retention defaults) |
| application_configuration | Non-secret runtime configuration records | key, value, changed_by |
| number_sequence | Controlled sequences for business numbers | sequence name, prefix, next value, padding, reset policy. Row-locked when allocating |

### 3.2 Identity and security
| Table | Purpose | Key columns / notes |
|---|---|---|
| app_user (brief: user) | Login accounts | username (unique, case-insensitive), password hash, status, must_change_password, failed_attempts, locked_until, employee (optional unique), role_version |
| employee | Employee master | code, name, contact, CNIC, address, designation, department, joining date, salary (optional), status |
| role | Roles | name unique, is_system, active |
| permission | Seeded permission catalogue | code unique, area, description |
| role_permission | Role to permission | role, permission, data_scope (ALL / ASSIGNED / OWN_CREATED) |
| user_role | User to role | user, role |
| user_session | Active/past sessions | user, token hash (unique), created, last_activity, expires, end reason (logout, timeout, superseded, forced, deactivated) |
| credential_reset | Recovery/reset records (replaces password_reset_token) | user, type (recovery code, vendor token, owner reset), hash, expires, used_at |
| password_history | Last password hashes | user, hash, changed_at |
| login_history | Login attempts | username attempted, user (if known), result, reason, time |
| activity_log / audit_log | Append-only audit | user, time, action, entity type, entity id, summary, correlation id, result. Application account has insert/select only |
| approval_request | Maker-checker requests (if enabled) | type, target, requested_by, status, decided_by, reason |

### 3.3 Customers and connections
| Table | Purpose | Key columns / notes |
|---|---|---|
| customer | Customer master | code (unique), name, father/husband name, CNIC (optional), phones, WhatsApp number, email, type, registration date, status, remarks |
| customer_address | Customer addresses | customer, type, country, city, area, street |
| customer_connection | One internet service | code (unique), customer, installation address, package, monthly price, activation date, status, network zone |
| customer_connection_history | Status/package/zone changes | connection, change type, old/new values, effective date, reason, user |
| network_zone | Areas/zones | name unique, description, active (also in 3.9) |

### 3.4 Packages and charges
| Table | Purpose | Key columns / notes |
|---|---|---|
| internet_package | Package master | name, speed, billing cycle, tax applicability, active |
| package_history (price history) | Effective-dated price | package, price, valid_from, valid_to, changed_by |
| additional_service | Recurring/optional services | name, price, recurring flag, active |
| connection_service | Services attached to a connection | connection, service, price, start/end |
| charge_type | Charge catalogue | name, pricing method (fixed, per meter, per piece, per visit, custom), taxable, active |
| charge_rate | Effective-dated rates | charge_type, rate, valid_from, valid_to |
| tax_rate | Tax definitions | name, percentage, valid_from, valid_to, active |

### 3.5 Installation
| Table | Purpose | Key columns / notes |
|---|---|---|
| installation | Installation request/job | code, customer, connection, status, requested/approved/completed dates, cable length actual, remarks, zone |
| installation_charge | Charges for the job | installation, charge_type, unit price, quantity, total (transaction-time values), invoiced flag |
| installation_assignment | Assignment history | installation, employee, role (installer/configurator), assigned_at, ended_at, assigned_by |
| installation_equipment | Equipment used | installation, item, equipment unit (serial), quantity |
| installation_history | Status log | installation, from/to status, time, user, remarks |

### 3.6 Billing, payments, receipts
| Table | Purpose | Key columns / notes |
|---|---|---|
| billing_run | One run per period | period start/end, status, started/finished, counts, unique per period |
| invoice | Invoice header | number (unique), customer, connection (nullable for one-time), type (recurring/one-time/mixed), period start/end, issue date, due date, subtotal, tax, total, paid amount (cached), status, reversal reference |
| invoice_detail (invoice_line) | Invoice lines | invoice, description, source (package/service/charge/proration/late fee), unit price, quantity, tax, line total |
| customer_charge | Pending one-time charges before invoicing | customer, connection, charge_type, unit price, quantity, total, status (pending/invoiced/cancelled) |
| payment_method | Configurable methods | name, requires_reference, requires_proof, active |
| payment | Payment header | public_id, customer, method, amount, received_at, transaction reference, sender, status (confirmed/reversed), idempotency key (unique), proof_required evaluated flag, override flag/reason/user, received_by. P2: verification status/by/at |
| payment_allocation | Payment to invoice | payment, invoice, amount. Sum(allocations) + credit ≤ payment amount |
| receipt | Issued receipt | number (unique), payment, issued_at, issued_by, status (issued/void), format/language |
| receipt_print_log | Print/reprint log | receipt, user, time, copy type (original/duplicate) |
| customer_ledger | Append-only financial entries | customer, connection (nullable), entry type (invoice, payment, credit note, refund, reversal, adjustment, late fee, write-off), reference type/id, debit, credit, posted_at, posted_by, description |
| customer_balance | Cached balance | customer, balance, credit balance, last ledger entry id. Updated in the same transaction, reconciled by a check job |
| refund | Refund records | payment/credit reference, amount, method, reference, reason, status, approved_by |
| credit_note | Corrections | invoice, amount, reason, number, status, created_by |

### 3.7 Complaints
| Table | Purpose |
|---|---|
| complaint | Ticket: code, customer, connection, category, priority, status, description, resolution remarks, dates |
| complaint_category | Configurable categories |
| complaint_assignment | Assignment history |
| complaint_history | Status/notes log |

### 3.8 Communication
| Table | Purpose | Key columns / notes |
|---|---|---|
| notification_template | Message templates | name, purpose, language, body with placeholders, provider template name/status, active |
| notification_rule | Reminder/automation rules | trigger (days before/on/after due), template, active |
| notification_queue (outbox) | Messages to send | recipient number, customer, template, parameters, status (pending, sending, accepted, failed, cancelled, held), attempts, next_attempt_at, error, **business key unique** (for example rule + invoice + trigger) |
| notification_log | Attempts/events | queue entry, event, time, provider message id, detail |
| customer_notification_preference | Consent | customer, channel, opted_in/out, date, source, recorded_by |
| message_batch | Bulk/scheduled sends | name, target definition, scheduled time, status, created_by |

### 3.9 Network operations
| Table | Purpose |
|---|---|
| network_zone | Zones/areas |
| network_incident | Incident: number, title, description, zone(s), start, expected/actual restoration, technician, status, resolution remarks |
| incident_customer | Affected connections snapshot (incident, connection, customer, notified flags) |
| incident_history | Status/notes log |

### 3.10 Inventory
| Table | Purpose | Key columns / notes |
|---|---|---|
| inventory_item | Item catalogue | code, name, category, unit, serialized flag, low-stock threshold, active |
| inventory_location | Stock locations | name (office store, technician stock, customer site) |
| equipment_unit | Serialized units | item, serial (unique per item), status (in stock, assigned, damaged, returned, retired), current holder |
| inventory_transaction | Append-only stock movements | item, location, type (stock in, out, adjustment, assignment, return, damaged), quantity, unit cost (optional), reference, reason, user. Stock on hand = derived (with optional cached summary) |
| customer_equipment | Equipment at customer | customer, connection, equipment unit, assigned_at, returned_at |
| equipment_assignment_history | History | unit, from/to holder, date, reason, user |

### 3.11 Attachments (CR-001)
| Table | Purpose |
|---|---|
| attachment | File metadata: public_id, category, original filename, stored name, relative path, detected content type, size, checksum, uploaded_by/at, sensitivity, status (active/voided/deleted_pending_purge), void user/time/reason, description |
| attachment_link | Link to record: attachment, entity type, entity id |
| attachment_category | Configurable categories: allowed types, size limit, sensitivity, financial flag (void-only), retention |
| attachment_access_log | Views/downloads of sensitive files |

### 3.12 Operations, backup, licensing
| Table | Purpose |
|---|---|
| scheduled_job_run | Persistent job runs: job name, period key (unique), status, times, result, error |
| backup_history | Backup type, start/end, size, status, verification, location(s), checksum, attachment count/size, app/schema version, error |
| restore_history | Restore event: backup used, requested_by, safety backup, result, reconciliation result, times |
| license_cache | Last signed entitlement, validation time, state, grace deadline |
| expense (P2) | Expense records with bill number, amount, category, receipt attachment |
| employee_attendance (P2) | Attendance |
| employee_salary (P2) | Salary payments |
| flyway schema history | Created by the migration tool |

## 4. Key Relationships (narrative)

- business 1 — N: settings; (one business per installation).
- customer 1 — N customer_connection; customer 1 — N invoice, payment, complaint, ledger entries.
- customer_connection N — 1 internet_package, N — 1 network_zone; 1 — N history, invoices, services, equipment.
- internet_package 1 — N package_history. charge_type 1 — N charge_rate.
- installation N — 1 customer and connection; 1 — N charges, assignments, equipment, history.
- invoice 1 — N invoice_detail; invoice N — N payment through payment_allocation.
- payment 1 — N allocations; 1 — 1 receipt (1 — N print logs); attachments via attachment_link.
- ledger entries reference invoice, payment, refund, credit note by (type, id).
- complaint N — 1 customer/connection; 1 — N assignment, history.
- network_incident 1 — N incident_customer (to connections).
- notification_queue N — 1 customer, template; optional link to invoice or incident.
- inventory_item 1 — N equipment_unit, inventory_transaction. equipment_unit 1 — N customer_equipment history.
- app_user N — N role (user_role); role N — N permission (role_permission). app_user 0..1 — 1 employee.
- attachment N — N record via attachment_link (service validates parent exists).

## 5. Planned Constraints (examples)

| Rule | Mechanism |
|---|---|
| One recurring invoice per connection per period | Unique (connection, period start, invoice type recurring) |
| Invoice number unique | Unique key |
| Receipt number unique | Unique key |
| One billing run per period | Unique key on period |
| One reminder per rule per invoice | Unique business key on outbox |
| Payment idempotency | Unique idempotency key |
| Serial unique per item | Unique (item, serial) |
| Equipment held by one customer at a time | Unique active assignment per unit (enforced by status plus unique rule or service lock) |
| Username unique case-insensitive | Unique key with case-insensitive collation |
| Last Owner protection | Application rule plus test (cannot be expressed purely in schema) |
| Allocation not exceeding payment or invoice balance | Service validation inside transaction, check constraints where feasible |
| Positive amounts | Check constraints |
| Single business | Application rule plus unique constraint |
| Audit immutability | Application DB account lacks update/delete on audit table |

## 6. Number Sequences

- Invoice, receipt, customer, connection, installation, complaint, incident and similar numbers come from `number_sequence`.
- Allocation locks the sequence row inside the business transaction, so numbers are gapless for issued documents. A rolled-back transaction does not consume a number.
- Formats are configurable (prefix, year, padding). Numbers never reused. Cancelled/voided items keep their number.
- **Restore risk:** after restoring an older backup, issued numbers may exist on paper that the database no longer knows. Restore workflow prompts to raise sequences (DOC-08 §10).

## 7. Financial Model Overview

| Concept | Rule |
|---|---|
| Customer ledger | Append-only. Every financial event adds entries. Balance = sum of entries |
| Invoice | Immutable after issue (header and lines). Status derives from allocations. Corrections via credit note or reversal entry |
| Payment | Confirmed payments never edited or deleted. Reversal creates compensating ledger entries and restores invoice balances, with reason and approval |
| Credit balance | Unallocated payment amount. Applied automatically to later invoices (configurable) |
| Refund | Separate record reducing credit/payment balance, linked to the original |
| Proof | Attachment linked to payment. Does not affect balances |
| Receipt | Derived from payment. Issued once. Reprints logged. Void on reversal |
| Cached balances | `customer_balance` and invoice paid amounts are caches updated transactionally. A scheduled reconciliation recomputes from ledger and reports differences. Ledger wins |

## 8. Financial Data Integrity Rules (seed for doc 24)

| ID | Rule |
|---|---|
| FIN-01 | All financial writes occur inside a single database transaction per business operation |
| FIN-02 | No UPDATE or DELETE on confirmed ledger, payment, receipt, invoice lines. Status fields change only through defined transitions |
| FIN-03 | Money is exact decimal. Rounding rule is defined once (for example round half up to 2 decimals on line level) |
| FIN-04 | Proration formula is deterministic and documented |
| FIN-05 | Duplicate submissions return the original result (idempotency key) |
| FIN-06 | Concurrent changes to the same customer balance are serialized (row lock on customer_balance or optimistic version with retry) |
| FIN-07 | Sum of allocations for a payment ≤ payment amount. Sum for an invoice ≤ invoice total |
| FIN-08 | Reversal requires reason, permission, re-authentication and (if enabled) approval, and is itself immutable |
| FIN-09 | Ledger total per customer must equal cached balance. Mismatch raises a health warning |
| FIN-10 | Price changes never alter issued documents. Transactions store unit price, quantity, tax and total at time of the event |
| FIN-11 | Billing run is idempotent. Re-running never duplicates invoices or ledger entries |
| FIN-12 | Backup and restore preserve all financial tables together as one consistent snapshot |
| FIN-13 | Attachments on financial records follow void-not-delete rule (BR-ATT-01) |
| FIN-14 | After restore, sequences are checked against known issued numbers (DOC-08 §10) |

## 9. Concurrency

One active user normally, but the system also runs background jobs concurrently. Therefore:
- Optimistic locking (version column) on editable master data. Conflicts shown to the user.
- Row-level locking for number sequences and customer balances.
- Billing, outbox and backup jobs use claim-then-process with unique keys.
- Isolation: default repeatable-read behavior is acceptable with the above locks.

## 10. Indexing Strategy (seed for doc 23)

Indexes for: customer by code, name prefix, phone, WhatsApp number, CNIC, status, zone; connection by customer, status, zone, package; invoice by customer + status + due date, number, period; payment by customer + date, method + date, transaction reference; ledger by customer + posted_at; complaint by status + assignee; incident by status; outbox by status + next_attempt_at; attachment by (entity type, entity id), checksum; audit by user + time, entity; session by token hash; login_history by user + time; inventory transaction by item + date; equipment unit by serial. Each index is justified by a query in the reports or screens catalogue. Avoid over-indexing write-heavy tables.

## 11. Performance Practices

Pagination everywhere with page-size cap; explicit column lists in queries; reports use aggregate queries and indexes; large exports stream and run in background; derived/cached summary tables (balance, stock on hand) kept consistent transactionally; archival of old audit/log data is a later option; regular `ANALYZE`-style maintenance documented in admin manual.

## 12. Retention and Archival

| Data | Policy |
|---|---|
| Financial, ledger, invoices, receipts, payments | Keep indefinitely |
| Audit and login history | Keep (archival to files possible later) |
| Notification log | Keep configurable period (default 24 months) |
| Attachments | Per category. Voided/deleted financial attachments retained |
| Sessions | Purge ended sessions after 90 days |
| Temporary uploads | Purge after 24 hours |
| Backups | Retention policy in DOC-08 |

## 13. Migration and Seed Data

- Migrations are ordered, immutable once released, and tested on a copy of a realistic database.
- Seed reference data: roles, permissions, default role-permission mappings, payment methods, attachment categories, complaint categories, units, charge types (editable), sequences.
- Demo/test data is a separate dev-only migration or script, never shipped to clients.
- Migrations are forward-only. Rollback means restore from the pre-upgrade backup.

## 14. Database Security

- Dedicated application account with rights only on the application schema (no administration rights, no file access rights).
- Backup account (or procedure) with the minimum rights needed for consistent dumps.
- MySQL listens on loopback only. Root account locked down, password stored securely and not used by the application.
- Audit table: application account has no UPDATE/DELETE.
- Data files and backup folders protected by OS permissions.

## 15. Backup Data Structure (summary, doc 25 and DOC-08)

A backup contains: logical database dump of the application schema, attachment files, manifest (versions, business identity, counts, checksums, attachment list), and is encrypted. It excludes secrets (database password, integration tokens), thumbnails, logs and temporary files.

## 16. Future Cloud Readiness (design only)

Keep repositories behind interfaces, database URL and credentials externalized, schema in migrations, UUID public identifiers, UTC timestamps and relative file paths. Nothing cloud-specific is built.

## 17. Open Items

| ID | Item |
|---|---|
| DB-01 | Confirm one invoice per connection (Q-02). If per customer, `invoice` adds line-level connection reference |
| DB-02 | Confirm optional tables (expense, attendance, salary) phase |
| DB-03 | Decide cached vs derived stock on hand |
| DB-04 | Decide per-payment-method uniqueness scope for transaction references |
| DB-05 | Decide whether CNIC is stored plain, masked, or application-encrypted (doc 37) |
| DB-06 | Verification workflow columns for payment (Q-04): reserved, not built |
| DB-07 | Late fee model if enabled (Q-14) |
| DB-08 | Data-dictionary and ERD to be produced next (docs 20, 21) |
