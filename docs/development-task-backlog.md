# 18 — Development Task Backlog

| Field | Value |
|---|---|
| Document ID | DOC-18 |
| Version | 0.1 (Draft) |
| Date | 2026-11-18 |
| Covers original deliverables | #61 Project Roadmap, #62 Feature Prioritization, task breakdown for AI-assisted development |
| Related | AI_DEVELOPMENT_PLAYBOOK.md, DOC-01 §8, DOC-17 |
| Use | This is the source of tasks. A prompt only needs the task ID. The model reads the brief, the state file, this task's row and the sections it lists. |

---

## 1. How to Give a Task to the AI (short prompt)

Paste this and change only the task ID:

```
Develop task T-005.
Before starting, read in this order: AI_PROJECT_BRIEF.md, AI_STATE.md, then docs/18-development-task-backlog.md (only section 4 for T-005 and section 2 rules) and ONLY the documents and sections listed in the "Read" column of that task. Follow the working rules in AI_DEVELOPMENT_PLAYBOOK.md Prompt A (checkpoint in AI_STATE.md after each sub-step, no new dependencies, no scope creep, run the tests, update AI_STATE.md at the end). If anything is unclear or conflicts with a hard rule, stop and ask.
```

For a new model after a limit: use Prompt B from the playbook first.

## 2. Rules for Every Task

1. **Done means:** acceptance items below are true, the build and tests pass **when you run them**, new endpoints have permission declarations and role tests, `AI_STATE.md` is updated, work is committed with `T-xxx:` message.
2. A task is small: if it grows beyond about 5–8 files or one sitting, stop and split it, recording the split in `AI_STATE.md`.
3. Backend tasks follow DOC-13 §5 and Definition of Done §6. Frontend tasks follow DOC-14 §11.
4. If the task needs a table, column, status or rule that is missing, record it under Open questions; do not invent. Docs 09–13 are the authority for details. Errata in DOC-19 override older statements.
5. Tests: use fake data only. Financial/permission/backup logic gets tests first.
6. Do not start the next task in the same chat.

## 3. Phase Map

| Phase | Tasks | Goal |
|---|---|---|
| P0 Foundation | T-001 – T-012 | Running skeleton, login, roles, audit, shell, settings |
| P1 Core business | T-013 – T-031 | Customers, billing, payments, receipts, attachments, reports |
| P2 Safety | T-032 – T-038 | Backup/restore, license client, installer (**go-live gate**) |
| P3 Operations | T-039 – T-046 | Installations, complaints, incidents, inventory, technician views |
| P4 Communication | T-047 – T-049 | WhatsApp templates, outbox, reminders, outage messages |
| P5 Release | T-050 – T-054 | Remaining reports/dashboards, performance, security pass, UAT |

Backup/restore (P2) must be finished before real data is entered into any production installation. P3 and P4 may be reordered with the client's priorities.

## 4. Task List

Column "Read" lists what to open besides the brief and state file.

### Phase 0 — Foundation

| ID | Title | Depends | Read | Scope | Done when |
|---|---|---|---|---|---|
| T-001 | Project skeleton and local serving | — | DOC-04 §3.1, §12; DOC-05 §5; DOC-13 §1, §3.5 | Spring Boot project (module package layout empty), Angular 21 project with Bootstrap 5 CSS and Bootstrap Icons bundled locally, build copies Angular output into the backend static resources, app listens on 127.0.0.1:8080 (configurable), `/api/v1/system/ping` and a home page, profiles dev/test/prod, `.gitignore`. Record pinned versions and all commands in `AI_STATE.md` §1–2 | Backend and frontend build; `http://localhost:8080` shows the Angular page; ping returns OK; server not reachable from another host (bind check); commands recorded |
| T-002 | Database, Flyway baseline, base tables | T-001 | DOC-07 §2; DOC-10 §1, §3; DOC-13 §3.6, §4.1 | MySQL connection (local, env-based credentials), Flyway, migration V001 with business, business_setting, system_setting, application_configuration, number_sequence, idempotency_key; MySQL test harness; number allocation service with tests | Migration applies on empty DB; tests for number allocation (gapless on rollback, concurrency) pass |
| T-003 | Backend common foundation | T-002 | DOC-13 §2, §3.1, §3.3; DOC-11 §1–2 | Money type, Clock/BusinessTime, standard error model and handler, correlation ID filter, security headers filter, Host check, paging helpers, validation helpers (phone, CNIC normalization from DOC-09), optimistic-lock base | Unit tests for Money rounding, phone/CNIC normalization; error format matches DOC-11; headers present |
| T-004 | Identity schema and seed | T-002 | DOC-10 §4; DOC-12 §1; DOC-09 §7.1; DOC-06 §4–5 | Migration V002: employee, app_user, role, permission, role_permission, user_role, user_session, credential_reset, password_history, login_history, audit_log, approval_request. Seed permissions and default role mappings from DOC-12 | Migration passes; seed counts match DOC-12; test verifies Owner has all permissions, cashier mapping spot checks |
| T-005 | Login, sessions, CSRF, lockout, password rules | T-003, T-004 | DOC-06 §6–7; DOC-11 §3; DOC-13 §3.1, §4.17; DOC-15 §4.1; DOC-17 §2.1 | Auth endpoints (login, logout, me, session, change-password, reauthenticate, csrf), session filter, cookie flags, idle/absolute timeout, supersede, lockout, forced change, password policy and history, bcrypt, login history | TC-AUTH-001 to 007 and 009 automated and passing; no password/token in logs |
| T-006 | Authorization framework | T-005 | DOC-06 §10; DOC-12 §4; DOC-13 §3.2; DOC-11 §6 | Permission annotation, startup scan failing on undeclared endpoints, CurrentUser helper with scopes, role-version permission cache, re-auth annotation, protected-owner and dependency rules (service-level helpers) | Test fails if an endpoint lacks a permission; scope helper tests; TC-USR-005 passes; TC-AUTH-010 (re-auth enforcement) passes |
| T-007 | Audit and login history services | T-004 | DOC-06 §12; DOC-13 §3.4; DOC-03 §3.23 | AuditService writing in caller transaction, wire audit events for login success/failure/lockout, logout, and password change into the auth service, DB account privileges for append-only (documented), audit and login-history query APIs with filters | Audit written inside transactions and rolled back with them; queries paginated; `audit.view` enforced |
| T-008 | bootstrap-admin command and recovery code | T-005, T-007 | DOC-06 §3, §9; DOC-13 §4.18; DOC-03 §3.2 | Command mode, one-time initialization, Owner creation, hidden prompt or generated password, recovery code (hash only), seed number sequences and defaults for existing tables, audit | Bootstrap creates business, Owner, recovery code, number sequences and default settings; second run refuses; starts in command mode |
| T-009 | Frontend shell and core services | T-001, T-005 | DOC-14 §1–3, §6–8; DOC-11 §3 | Layout (sidebar, topbar), login page, forced password change page, interceptors (CSRF, errors, 401/403/503), route guards, permission directive and service, session manager with timeout warning, ClearStateService, toast and confirm, base shared components (FormField, DataTable, Pagination, StatusBadge, EmptyState, LoadingState, Modal, Tabs, Dropdown) | Login works against the real backend; logout clears state and Back shows login; timeout dialog works; TC-AUTH-008 (logout clears state, Back shows login); no Bootstrap JS used; check in a real browser with the console open: no CSP errors. Manual results not provided for TC-AUTH-008 logout/Back/refresh, cookie HttpOnly/SameSite/Secure flags, storage, CSRF header on POST, weak-password message, timeout warning/continue/expiry, or `/auth/session` 403 |
| T-010 | User and role management API | T-006, T-007 | DOC-06 §4–5, §8; DOC-11 §4.1; DOC-12 §4 | Endpoints for users, roles, permissions, sessions, approvals stub, activate/deactivate/unlock/reset-password, last-owner and escalation rules, role-version bump; Owner unlock clears `failed_attempts`, `locked_until`, and `consecutive_lockouts` | TC-USR-001 – 005 pass; DOC-12 matrix test for these endpoints |
| T-011 | User and role management UI and profile | T-009, T-010 | DOC-14 §4.8; DOC-06 §13 | Users list/form, temporary password dialog, roles list with permission picker (scopes, dependencies), profile page, change password, recovery code regeneration, audit and login history screens | Owner can create a cashier with limited role end to end; UI hides items per permission |
| T-012 | Settings and system health basics | T-009, T-010 | DOC-09 §5; DOC-11 §4.2, §4.14; DOC-05 §9.3; DOC-14 §4.8–4.9 | Settings storage/API/UI (business, session, security, billing defaults), numbering settings, health endpoint and page (database, disk, scheduler heartbeat placeholder), system info | Settings persist and validate against DOC-09 ranges; session settings take effect; health page shows checks |

### Phase 1 — Core business

| ID | Title | Depends | Read | Scope | Done when |
|---|---|---|---|---|---|
| T-013 | Catalogue backend | T-006 | DOC-10 §6; DOC-09 §2.3, §7.2–7.3; DOC-11 §4.2, §4.4; DOC-02 §6.2; DOC-12 §1.2 | Network zones, tax rates, packages with effective-dated prices, additional services, charge types with rates, charge calculation endpoint, payment methods; Flyway seeds for payment methods and charge types | TC-PKG-001/002, TC-CHG-001/002 pass; overlap rule enforced |
| T-014 | Catalogue UI | T-009, T-013 | DOC-14 §4.5 | Screens for packages (price history), charges, taxes, services, zones, payment methods | Owner can create packages and change a price with a date |
| T-015 | Employees API and UI | T-013 | DOC-10 §4; DOC-11 §4.4; DOC-12 §1.2; DOC-14 §4.5 | Employee CRUD, salary hidden without permission, link user to employee | Salary absent for users without permission (API and UI) |
| T-016 | Customers API | T-013 | DOC-10 §5; DOC-09 §2.1, §3.1, §4; DOC-11 §4.3; DOC-02 §6.1 | Customer CRUD, addresses, duplicate warnings, archive rules, notification preference, search/filter, masking | TC-CUS-001 – 006 pass |
| T-017 | Customers UI | T-009, T-016 | DOC-14 §4.3 | List, form, profile shell with tabs (placeholders for later tabs) | Register and find a customer; warnings shown inline |
| T-018 | Connections API | T-016 | DOC-10 §5; DOC-09 §3.2; DOC-11 §4.3 | Connections, status transitions with reasons, history, package change, additional services, price snapshot | TC-CON-001 – 003 pass |
| T-019 | Connections UI and customer profile tabs | T-017, T-018 | DOC-14 §4.3 | Connection screens, history, actions dialogs, profile tabs wired where data exists | Add, suspend, change package from the UI |
| T-020 | Attachments backend | T-006, T-016 | CR-001 §5–10; DOC-10 §13; DOC-09 §2.6, §7.5; DOC-13 §4.16; DOC-11 §4.8; DOC-15 §3 T8 | Storage layout, upload pipeline (type detection, size, checksum, EXIF), categories and Flyway category seeds, links, thumbnails, authenticated serving, void/delete rules, access log, purge job, disk guard, integrity check | TC-ATT-001 – 007, 010 pass |
| T-021 | Attachments UI | T-009, T-020 | DOC-14 §2.2, §4 | FileUploader (drag-drop, paste, camera), AttachmentGallery with viewer, void/delete actions, sensitive file prompts | Upload via paste works; viewer zoom; void with reason |
| T-022 | Billing core: ledger, balances, invoices, charges | T-013, T-018 | DOC-10 §8; DOC-13 §4.1, §4.7–4.9; DOC-09 §3.4, §6; DOC-11 §4.6 | Ledger and balance services, invoice entities and queries, customer charges, manual one-time invoice, credit notes, cancel invoice, status derivation, reconciliation helpers | TC-BIL-008 – 012 pass; ledger sum equals balance in tests |
| T-023 | Scheduler foundation and billing run | T-022, T-012 | DOC-13 §4.10, §4.15; DOC-09 §5; DOC-11 §4.6 | Scheduler tick, job table, claim/catch-up logic, heartbeat, billing evaluation, sweep, manual run and preview, billing_run records | TC-BIL-001 – 007 pass with simulated clock; heartbeat on health page |
| T-024 | Payments API | T-022, T-020 | DOC-13 §4.2–4.3; DOC-09 §2.4, §7.2; DOC-11 §4.7, §5.1; CR-001 §5; DOC-12 §1.4 | Record payment (idempotency, proof rules, allocation, ledger, receipt number), unallocated credit and auto-apply, preview allocation, proofs endpoints, payment list/detail | TC-PAY-001 – 014 pass |
| T-025 | Receipts and printing | T-024 | DOC-13 §4.12; DOC-14 §9; DOC-10 §8 | Receipt snapshot rendering, PDF (A4, thermal), print log, reprint marking, void rendering, branding logo | TC-RCP-001 – 005 pass |
| T-026 | Reversals, refunds, approvals | T-024, T-010 | DOC-13 §4.4–4.5; DOC-06 §8.5; DOC-12 §4; DOC-11 §4.1, §4.7 | Reverse payment, refunds, credit-note linking, approval requests (.request permissions, maker-checker setting), re-auth enforcement | TC-PAY-015 – 018 pass |
| T-027 | Reconciliation job and health integration | T-023, T-024 | DOC-13 §4.11, §4.20; DOC-10 §16 | Daily reconciliation, repair-cache action (Owner), health warnings | TC-PAY-019 passes |
| T-028 | Billing and payment UI | T-009, T-024, T-025, T-026 | DOC-14 §4.4, §5.1 | Invoices, invoice detail, billing runs (preview/run), Record payment (≤ 5 steps), payments list/detail, receipts register, refunds/credit notes, approvals | Cashier completes payment with proof and prints receipt; reversal dialog with re-auth |
| T-029 | Ledger, statement, customer import | T-022, T-017 | DOC-11 §4.3; DOC-09 §2.1; DOC-14 §4.3 | Customer ledger and statement (JSON/PDF), customer summary, CSV/XLSX import with validation report | TC-CUS-007 passes; statement totals match ledger |
| T-030 | Reports foundation and first reports | T-022, T-024 | DOC-11 §4.13; DOC-12 §2; DOC-14 §4.7; DOC-03 §3.18 | Report framework (parameters, paging, totals, permission per code), Excel/PDF export with background jobs, reports: customer-list, daily/monthly-collections, outstanding-payments, overdue-customers, payments-without-proof, receipt-register | Reports run within targets on test data; permission per code enforced |
| T-031 | Dashboards (Owner, Cashier) | T-030 | DOC-12 §3; DOC-14 §4.2 | Dashboard API with permission-filtered widgets, Owner and Cashier dashboards | Cashier sees only cashier widgets; Owner sees alerts strip (placeholders for backup/license until later) |

### Phase 2 — Safety (go-live gate)

| ID | Title | Depends | Read | Scope | Done when |
|---|---|---|---|---|---|
| T-032 | Backup engine | T-020, T-023 | DOC-08 §2–5; DOC-10 §14, §17 | Consistent dump, attachment copy, manifest, checksums, archive packaging, history, disk checks, low priority | TC-BKP-001, 005, 007 (plain stage) pass |
| T-033 | Backup crypto and Recovery Kit | T-032 | DOC-08 §6; DOC-15 §4.5 | Key pair generation, kit export (file + printable sheet), AES-GCM streaming encryption with RSA key wrapping, kit confirmation, decryption for verify/restore | TC-BKP-006 passes; private key not stored on laptop |
| T-034 | Destinations, retention, verification, schedule | T-033 | DOC-08 §4, §7–8, §12 | External drive copy and pending logic, retention rules, L1/L2 verify, scheduled and catch-up backups, failure notifications | TC-BKP-002 – 005 pass |
| T-035 | Restore orchestrator | T-034 | DOC-08 §9–11; DOC-13 §4.19; DOC-11 §4.14 | Maintenance mode, staging schema/folder restore, validation, financial reconciliation, switch, rollback, post-restore protections, first-run restore path | TC-BKP-008 – 016 pass |
| T-036 | Backup & Restore UI | T-009, T-035 | DOC-14 §4.9, §5.3 | Status, history, schedule, destinations, Recovery Kit setup, restore wizard, rollback, maintenance page | Owner completes backup, verify, restore on same laptop from UI |
| T-037 | License client | T-023 | DOC-16 Part A; DOC-09 §3.13; DOC-13 §4.19 | Activation/validation client against a fake vendor service, signature verification, state machine, read-only filter, clock checks, License screen | TC-LIC-001 – 005 pass |
| T-038 | Installer and service setup | T-001 – T-037 | DOC-05 whole | Scripted installation (services, folders, permissions, MySQL setup, hardened config, power plan guidance), health checks, upgrade/rollback scripts | Clean Windows laptop installs, boots, survives restart; TC-SYS-001/002/003 pass |

### Phase 3 — Operations

| ID | Title | Depends | Read | Scope | Done when |
|---|---|---|---|---|---|
| T-039 | Installations backend | T-018, T-022 | DOC-10 §7; DOC-09 §3.3; DOC-11 §4.5; DOC-13 §4.8; DOC-12 §1.3 | Workflow, charges, assignments, work record, completion (activate connection, create invoice), scope | TC-INS-001 – 004 pass |
| T-040 | Installations UI and My Jobs | T-009, T-039 | DOC-14 §4.5 | Stepper screens, work record, photos, My Jobs for technicians | Full installation via UI |
| T-041 | Complaints API and UI | T-016, T-020 | DOC-10 §9; DOC-09 §3.9, §7.4; DOC-11 §4.9; DOC-14 §4.5 | Tickets, categories and Flyway category seeds, assignment, resolution, history, photos | TC-CMP-001 – 003 pass |
| T-042 | Incidents backend | T-018 | DOC-10 §11; DOC-09 §3.10; DOC-11 §4.10; DOC-13 §4.14 | Incident CRUD, affected computation, manual edits, history (notification wiring in T-049) | TC-NET-001 passes |
| T-043 | Incidents UI | T-009, T-042 | DOC-14 §4.5, §5.4 | Incident screens | Create/resolve incident from UI |
| T-044 | Inventory backend | T-020, T-018 | DOC-10 §12; DOC-09 §3.13; DOC-11 §4.11; DOC-02 §6.8 | Items, locations, transactions, serials, customer equipment, low stock, installation equipment link | TC-INV-001 – 005 pass |
| T-045 | Inventory UI | T-009, T-044 | DOC-14 §4.5 | Stock, transactions, units, equipment history | Stock in/out and serial assignment via UI |
| T-046 | Technician, Manager and Support dashboards | T-031, T-039, T-041 | DOC-12 §3; DOC-14 §4.2 | Remaining role dashboards | Each role's dashboard shows only its widgets |

### Phase 4 — Communication

| ID | Title | Depends | Read | Scope | Done when |
|---|---|---|---|---|---|
| T-047 | Communication backend | T-023, T-016 | DOC-10 §10; DOC-16 Part B; DOC-13 §4.12a, §4.13; DOC-09 §3.11; DOC-11 §4.12 | Templates, rules, consent, outbox, WhatsApp adapter (+ fake), connectivity check, reminder job, retry/backoff, held messages, settings (encrypted token) | TC-COM-001 – 009 pass using the fake adapter |
| T-048 | Communication UI | T-009, T-047 | DOC-14 §4.6 | Queue, templates/rules editor with preview, send message, WhatsApp settings and test | Owner configures and sends a test message (fake or real) |
| T-049 | Incident notifications integration | T-042, T-047 | DOC-13 §4.14 | Outage and restoration notifications from incidents with skipped-reason report | TC-NET-002/003 pass |

### Phase 5 — Release

| ID | Title | Depends | Read | Scope | Done when |
|---|---|---|---|---|---|
| T-050 | Remaining reports | T-030 and phase 3–4 | DOC-11 §4.13; DOC-12 §2 | All report codes with permissions and exports | Every code in DOC-11 runs and respects role access |
| T-051 | PWA shell and offline behavior | T-009 | DOC-14 §1.4 | Service worker app shell only, unavailable state, IndexedDB preferences | TC-OFF-001 – 003 pass |
| T-052 | Performance pass | all | DOC-17 §4 | Test dataset generator (test-only), measurements, indexes where justified | Targets in DOC-17 §4.2 met or documented exceptions |
| T-053 | Security pass | all | DOC-15 §7; DOC-17 | Run security test list, fix findings, dependency audit | No open High/Critical findings |
| T-054 | UAT and pilot package | all | DOC-17 §3 | Acceptance run, user manual, installation guide, admin manual, troubleshooting, DR plan (written from the finished system) | Acceptance criteria AC-01 – AC-10 signed off |

## 5. Suggested Working Order Inside a Task (for the AI)

1. Read the listed documents and restate the task in 5 lines.
2. Write or update migration/tests first for data and algorithms.
3. Implement domain → repository → service → controller.
4. Add permission declarations and role tests.
5. Run build and tests, fix.
6. Update `AI_STATE.md` (done, deviations, questions, commands, next).
7. Commit.

## 6. Feature Prioritization Summary

| Priority | Features |
|---|---|
| Must (release-blocking) | Identity and permissions, customers, connections, packages and charges, billing, payments, receipts, proof attachments, ledger and reconciliation, backup/restore, license client, installer, audit, health |
| Should | Installations, complaints, incidents, inventory, WhatsApp reminders and outage messages, reports and dashboards, import |
| Could / later | Late fees, payment verification workflow, expenses/attendance/salary, receipt via WhatsApp, delivery/read status, LAN/mobile access, router integration, Urdu RTL UI |
