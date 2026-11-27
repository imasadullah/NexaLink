# 03 — Software Requirements Specification (SRS)

| Field | Value |
|---|---|
| Document ID | DOC-03 |
| Version | 0.1 (Draft) |
| Date | 2026-11-17 |
| Related | DOC-02 BRD (business rules), DOC-04 Architecture, DOC-06 Users & Roles, DOC-07 Database Plan |
| Priority key | **M** = Must (release-blocking), **S** = Should, **C** = Could (later). Phase = P0…P5 per DOC-01 §8 |
| ID format | `FR-<MODULE>-nnn`, `NFR-<AREA>-nnn` |

All permissions in this document are enforced by the backend. Permission codes are defined in DOC-06 §8.

---

## 1. Introduction

### 1.1 Purpose
Defines the functional and non-functional requirements of the ISP Operations & Management System for implementation, testing and acceptance.

### 1.2 Product scope
A locally installed web application (Angular frontend served by a Spring Boot backend with a local MySQL database) used on one client laptop by several staff, one active user at a time.

### 1.3 Definitions
See DOC-01 §14.

## 2. Overall Description

### 2.1 Operating environment
Windows 10/11 64-bit [DEFAULT]; current Chrome or Edge; backend and MySQL as OS services; internet needed only for WhatsApp and license activation/validation. Details: DOC-05.

### 2.2 User classes
ISP Owner, Manager, Installation Technician, Network Technician, Customer Support, Cashier/Accountant, plus custom roles. Vendor Platform Admin works on a separate licensing service (not part of this laptop application).

### 2.3 Design constraints
Angular 21, Bootstrap 5, no Angular Material; Spring Boot, Spring Security, JPA; MySQL; REST/JSON; WhatsApp Business Cloud API; DTO-based APIs; repository/service layering.

### 2.4 Assumptions
One active interactive user at a time; one business per installation; localhost access only; PKR currency; business time zone Asia/Karachi.

### 2.5 Capacity assumptions (proposed targets)
2,000 customers now; design for 10,000 customers, 20,000 connections, 5 years of history (about 1.2 million invoices), 100,000 attachments.

---

## 3. Functional Requirements

### 3.1 Authentication and Session (AUTH) — see DOC-06

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-AUTH-001 | Users log in with username and password | M | P0 |
| FR-AUTH-002 | Passwords stored only as salted strong hashes. Plain text never stored or logged | M | P0 |
| FR-AUTH-003 | Server-side session with HttpOnly, SameSite=Strict cookie and CSRF protection | M | P0 |
| FR-AUTH-004 | Idle timeout (default 10 min, configurable) and absolute timeout (default 12 h) | M | P0 |
| FR-AUTH-005 | Logout invalidates the session and the frontend clears all user-specific state | M | P0 |
| FR-AUTH-006 | A new login supersedes any existing session (single active interactive user). The event is logged | M | P0 |
| FR-AUTH-007 | User switching requires logging out and authenticating again | M | P0 |
| FR-AUTH-008 | Failed-login lockout (default 5 attempts, temporary lock, owner can unlock) | M | P0 |
| FR-AUTH-009 | First login after provisioning or reset forces a password change | M | P0 |
| FR-AUTH-010 | Login and logout history recorded (user, time, result, reason) | M | P0 |
| FR-AUTH-011 | Idle lock screen requiring the same user's password before session expiry | S | P5 |
| FR-AUTH-012 | Re-authentication (password re-entry) before sensitive actions: restore, user/role changes, payment reversal, refund, license change | M | P1 |
| FR-AUTH-013 | Password policy (minimum length 8, common-password blocklist, no reuse of last 3) configurable | M | P0 |
| FR-AUTH-014 | Forgotten owner password recovery via recovery code or vendor-signed reset token (DOC-06 §9) | M | P2 |

### 3.2 Initial Provisioning (PROV)

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-PROV-001 | A `bootstrap-admin` command initializes the database (migrations), creates the business record and the first ISP Owner | M | P0 |
| FR-PROV-002 | Generates a random initial password (or accepts one via secure prompt), shows it once on the console, never writes it to logs | M | P0 |
| FR-PROV-003 | Forces password change on first login | M | P0 |
| FR-PROV-004 | Prevents duplicate provisioning (refuses if already initialized) | M | P0 |
| FR-PROV-005 | No universal or hardcoded administrator password anywhere | M | P0 |
| FR-PROV-006 | Alternative first-run path: "Restore existing business from backup" on a fresh installation | M | P2 |

### 3.3 Users, Roles and Permissions (USR)

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-USR-001 | Owner can create, edit, activate/deactivate users and reset passwords | M | P0 |
| FR-USR-002 | Owner can change own username, password and profile | M | P0 |
| FR-USR-003 | Six default roles exist. Custom roles can be created and edited | M | P0 |
| FR-USR-004 | Roles hold permissions (and data scope for specific permissions) | M | P0 |
| FR-USR-005 | A user can be linked to an employee record (optional) | M | P0 |
| FR-USR-006 | The system always keeps at least one active ISP Owner | M | P0 |
| FR-USR-007 | Backend authorizes every API call by permission and data scope | M | P0 |
| FR-USR-008 | Role or permission changes apply to existing sessions immediately (no re-login needed) | M | P0 |
| FR-USR-009 | Deactivating a user terminates their session | M | P0 |
| FR-USR-010 | Maker-checker (approval by second user) for reversals/refunds, configurable | S | P1 |
| FR-USR-011 | Owner can view and end active session | S | P1 |

### 3.4 Customers (CUS)

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-CUS-001 | Create/edit customers with the fields in the master brief (name, father/husband, CNIC, contacts, WhatsApp, email, address, type, status, remarks) | M | P1 |
| FR-CUS-002 | Validate CNIC format, mobile format and required fields | M | P1 |
| FR-CUS-003 | Search and filter by name, ID, phone, CNIC, area, zone, status, type | M | P1 |
| FR-CUS-004 | Duplicate warning on CNIC or phone | S | P1 |
| FR-CUS-005 | Customer profile tabs: Overview, Connections, Charges, Invoices, Payments, Complaints, Installations, Messages, Activity History | M | P1 |
| FR-CUS-006 | Archive/deactivate customer; hard delete blocked if any history exists | M | P1 |
| FR-CUS-007 | Customer documents (CNIC copy, signed form) as sensitive attachments | S | P1 |
| FR-CUS-008 | Bulk import customers from CSV/Excel with validation report | S | P1 |
| FR-CUS-009 | Customer statement (ledger view) printable/PDF | M | P1 |

### 3.5 Connections (CON)

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-CON-001 | A customer can have multiple connections | M | P1 |
| FR-CON-002 | Connection has installation address, package, monthly price, activation date, status, network zone | M | P1 |
| FR-CON-003 | Statuses: Pending, Active, Suspended, Disconnected, Terminated. Each change logged with reason | M | P1 |
| FR-CON-004 | Package change (upgrade/downgrade) with effective date and history | M | P1 |
| FR-CON-005 | Suspension and reactivation actions (status change only, no router control) | M | P1 |
| FR-CON-006 | Connection billing history and installation history shown on the connection | M | P1 |
| FR-CON-007 | Per-connection price override with reason (optional) | C | P1 |

### 3.6 Employees (EMP)

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-EMP-001 | Manage employee records independent of user accounts | M | P1 |
| FR-EMP-002 | Fields per brief (name, contact, CNIC, address, designation, department, joining date, salary optional, status, remarks) | M | P1 |
| FR-EMP-003 | Salary visible only with `employee.salary.view` | M | P1 |
| FR-EMP-004 | Employee documents as sensitive attachments | S | P1 |
| FR-EMP-005 | Attendance and salary records | C | later |

### 3.7 Packages (PKG)

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-PKG-001 | Create and manage packages (name, speed, price, description, billing cycle, tax, effective date, active flag) | M | P1 |
| FR-PKG-002 | Price changes are effective-dated with history. Existing invoices unchanged | M | P1 |
| FR-PKG-003 | Deactivate instead of delete when in use | M | P1 |
| FR-PKG-004 | Recurring additional services (for example static IP) attachable to a connection | S | P1 |

### 3.8 Charges (CHG)

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-CHG-001 | Charge catalogue with types and pricing methods: fixed, per meter, per piece, per visit, custom | M | P1 |
| FR-CHG-002 | Effective-dated rates | M | P1 |
| FR-CHG-003 | Applying a charge stores actual unit price, quantity and total on the transaction | M | P1 |
| FR-CHG-004 | One-time charges can be added to a customer/connection and are invoiced | M | P1 |

### 3.9 Installation (INS)

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-INS-001 | Create installation request for a customer | M | P3 |
| FR-INS-002 | Workflow: Requested → Under Review → Approved → Assigned → In Progress → Completed (or Cancelled) | M | P3 |
| FR-INS-003 | Manager reviews/approves. Charges prepared from catalogue | M | P3 |
| FR-INS-004 | Assign installer and configuration technician. History kept | M | P3 |
| FR-INS-005 | Record actual cable length, equipment used (with serials), remarks, dates | M | P3 |
| FR-INS-006 | Attach photos and signed forms | S | P3 |
| FR-INS-007 | Completion verifies configuration, activates the connection and generates the installation invoice | M | P3 |
| FR-INS-008 | Technician sees only assigned installations | M | P3 |

### 3.10 Billing (BIL)

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-BIL-001 | Automatic monthly invoice generation by the backend scheduler, no browser needed | M | P1 |
| FR-BIL-002 | Configurable billing day, due-date offset, billing cycle | M | P1 |
| FR-BIL-003 | Generation is idempotent: one recurring invoice per connection per period (database-enforced) | M | P1 |
| FR-BIL-004 | Catch-up: missed periods generated on next start | M | P1 |
| FR-BIL-005 | Manual "run billing now" with preview and result report | M | P1 |
| FR-BIL-006 | Invoice lines: package, recurring services, one-time charges, tax, prorated lines | M | P1 |
| FR-BIL-007 | Gapless sequential invoice numbers per business | M | P1 |
| FR-BIL-008 | Issued invoices are immutable. Corrections via credit note or reversal with reason | M | P1 |
| FR-BIL-009 | Invoice states: Issued, Partially Paid, Paid, Overdue (derived), Cancelled/Reversed | M | P1 |
| FR-BIL-010 | Late payment charges (optional) | C | P1 |
| FR-BIL-011 | Printable/PDF invoice with business branding | M | P1 |
| FR-BIL-012 | Credit notes and invoice reversal | M | P1 |
| FR-BIL-013 | Proration of first invoice and package change (configurable) | S | P1 |

### 3.11 Payments (PAY) — includes CR-001

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-PAY-001 | Record full, partial and advance payments | M | P1 |
| FR-PAY-002 | Configurable payment methods with flags: requires reference, requires proof | M | P1 |
| FR-PAY-003 | Allocation: default oldest-first. Manual allocation with permission | M | P1 |
| FR-PAY-004 | Unallocated amount becomes customer credit applied to future invoices | M | P1 |
| FR-PAY-005 | Duplicate-submission protection (idempotency key) | M | P1 |
| FR-PAY-006 | Payment is atomic: payment, allocations, ledger and balance update in one transaction | M | P1 |
| FR-PAY-007 | Confirmed payments cannot be edited or deleted. Reversal needs permission, reason (and approval if enabled) | M | P1 |
| FR-PAY-008 | Refunds as separate linked transactions | M | P1 |
| FR-PAY-009 | Non-cash payments capture reference, date-time, sender (partial) | M | P1 |
| FR-PAY-010 | Warn on duplicate reference or duplicate proof file | S | P1 |
| FR-PAY-011 | Optional verification status (Pending/Verified/Rejected) | C | later |
| FR-PAY-012 | Outstanding balance, credit balance, ledger and payment history per customer | M | P1 |

### 3.12 Receipts and Payment Proof (RCP, ATT-PAY) — CR-001

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-RCP-001 | Numbered receipt for every confirmed payment (unique, sequential) | M | P1 |
| FR-RCP-002 | Receipt shows customer, connection, allocation to invoices, method, amount, balance after, received by | M | P1 |
| FR-RCP-003 | View, print, PDF (A4 and thermal layouts) | M | P1 |
| FR-RCP-004 | Reprints logged and marked "DUPLICATE COPY" | M | P1 |
| FR-RCP-005 | Reversed payment's receipt marked VOID, never deleted | M | P1 |
| FR-RCP-006 | Optional send of receipt via WhatsApp | C | P4 |
| FR-ATT-PAY-001 | Record Payment screen includes proof upload | M | P1 |
| FR-ATT-PAY-002 | Payment cannot be confirmed without proof when the method requires it, unless user has `payment.proof.override` and gives a reason | M | P1 |
| FR-ATT-PAY-003 | Proof can be added later by `payment.proof.upload` | M | P1 |
| FR-ATT-PAY-004 | Payment lists show proof indicator and filter "Proof missing" | M | P1 |
| FR-ATT-PAY-005 | Same proof model supports refunds and credit notes | S | P1 |

### 3.13 Attachments (ATT) — CR-001

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-ATT-001 | One reusable attachment capability for all modules | M | P1 |
| FR-ATT-002 | Allowed types: JPEG, PNG, WebP, PDF (verified by content, not name). Size/count limits configurable | M | P1 |
| FR-ATT-003 | Files stored on local file system, never as database blobs. Database stores metadata and relative path | M | P1 |
| FR-ATT-004 | Stored under generated names, outside any web-served folder. Access only through authenticated, permission-checked endpoints | M | P1 |
| FR-ATT-005 | Checksum, uploader, time, category, size recorded | M | P1 |
| FR-ATT-006 | Thumbnails, in-app image viewer (zoom/rotate), PDF viewer, download | M | P1 |
| FR-ATT-007 | Financial attachments: void only with reason. Non-financial: delete with permission, retention before purge | M | P1 |
| FR-ATT-008 | Sensitive categories viewing logged | M | P1 |
| FR-ATT-009 | Paste-from-clipboard and drag-and-drop upload | S | P1 |
| FR-ATT-010 | Disk-space guard refuses uploads when space is critically low | M | P1 |
| FR-ATT-011 | Integrity check finds missing, orphan and corrupt files | S | P2 |

Attachments are used by: payments, refunds, credit notes, customers, connections, installations, complaints, incidents, inventory stock-in, expenses (later), employees, branding (DOC-02 / CR-001 §4).

### 3.14 Complaints (CMP)

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-CMP-001 | Create tickets with category, priority, customer/connection, description | M | P3 |
| FR-CMP-002 | Statuses: Open, Assigned, In Progress, On Hold, Resolved, Closed, Cancelled | M | P3 |
| FR-CMP-003 | Assign/reassign technician with history | M | P3 |
| FR-CMP-004 | Resolution remarks required to resolve. Reopen with reason | M | P3 |
| FR-CMP-005 | Attach photos | S | P3 |
| FR-CMP-006 | Technician sees only assigned tickets | M | P3 |
| FR-CMP-007 | Configurable categories | S | P3 |

### 3.15 Communication Center (COM)

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-COM-001 | WhatsApp Business Cloud API integration (credentials stored encrypted, not in browser) | M | P4 |
| FR-COM-002 | Message templates with dynamic fields (customer name, invoice number, amount due, due date, package, payment instructions) | M | P4 |
| FR-COM-003 | Fee reminder rules: 3 days before, on due date, 3 days after (configurable) | M | P4 |
| FR-COM-004 | Outage and restoration notifications from incidents | M | P4 |
| FR-COM-005 | Individual, bulk and scheduled messages | S | P4 |
| FR-COM-006 | Database-backed outbox: queue, send, retry with backoff, failure reason, manual retry | M | P4 |
| FR-COM-007 | Messages queue offline and send when internet returns | M | P4 |
| FR-COM-008 | No duplicate reminder for same invoice and trigger | M | P4 |
| FR-COM-009 | Opt-in/opt-out per customer with date and source | M | P4 |
| FR-COM-010 | Communication history per customer and delivery report (accepted/failed; delivered/read only if a status channel is implemented, see DOC-01 C-3) | M | P4 |
| FR-COM-011 | Sending runs in backend without the browser open | M | P4 |
| FR-COM-012 | Rate limiting to respect API limits | S | P4 |

### 3.16 Network Operations (NET)

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-NET-001 | Manage network zones/areas | M | P3 |
| FR-NET-002 | Each connection has a zone | M | P3 |
| FR-NET-003 | Create incidents with number, title, description, zone(s), start, expected restoration, technician | M | P3 |
| FR-NET-004 | Affected connections computed automatically and recorded; manual add/remove | M | P3 |
| FR-NET-005 | Incident statuses and history; actual restoration time and remarks | M | P3 |
| FR-NET-006 | Offer outage message and restoration message to affected customers | M | P4 |
| FR-NET-007 | Incident photos | S | P3 |

### 3.17 Inventory (INV)

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-INV-001 | Item catalogue (routers, modems, cable, connectors, adapters, switches, other) | M | P3 |
| FR-INV-002 | Transactions: stock in, stock out, adjustment, assignment, return, damaged | M | P3 |
| FR-INV-003 | Serial number tracking, one holder at a time | M | P3 |
| FR-INV-004 | Customer equipment and assignment history | M | P3 |
| FR-INV-005 | Low-stock alerts | M | P3 |
| FR-INV-006 | Supplier bill attached to stock-in | S | P3 |
| FR-INV-007 | Stock cannot go negative unless setting allows | M | P3 |

### 3.18 Reports (RPT)

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-RPT-001 | Reports listed in master brief §14 (customer list, active/suspended connections, installations, billing, collections, outstanding, overdue, ledger, package-wise, area-wise, complaints, technician performance, incidents, inventory, equipment history, WhatsApp delivery, employees) | M | P1–P5 |
| FR-RPT-002 | Additional: Payments Without Proof, Receipt Register, Attachment Storage Usage, Sensitive Document Access Log, Backup History | M | P1–P2 |
| FR-RPT-003 | Filters, server-side pagination, print-friendly view | M | P1 |
| FR-RPT-004 | Export to Excel and PDF | M | P1 |
| FR-RPT-005 | Report visibility follows permissions and data scope | M | P1 |

### 3.19 Dashboards (DSH)

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-DSH-001 | Role-specific dashboards: Owner, Manager, Technician, Support, Cashier | M | P1–P5 |
| FR-DSH-002 | Widgets only for permitted data. Owner sees backup status, license state, disk space | M | P2 |
| FR-DSH-003 | Cashier widget: today's collections, payments missing proof | M | P1 |

### 3.20 Settings (SET)

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-SET-001 | Business profile, branding (logo), receipt/invoice header and footer | M | P1 |
| FR-SET-002 | Billing settings, payment methods, numbering formats | M | P1 |
| FR-SET-003 | Attachment limits and categories | M | P1 |
| FR-SET-004 | Session and password policy | M | P0 |
| FR-SET-005 | Backup settings (Backup & Restore section) | M | P2 |
| FR-SET-006 | WhatsApp settings and templates | M | P4 |
| FR-SET-007 | Settings changes audited | M | P0 |

### 3.21 Backup and Restore (BKP) — see DOC-08

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-BKP-001 | Automatic scheduled backups from the backend service (daily/weekly/monthly) with catch-up | M | P2 |
| FR-BKP-002 | Manual backup | M | P2 |
| FR-BKP-003 | Backup includes database, attachments, manifest and checksums | M | P2 |
| FR-BKP-004 | Encrypted backups. Key model in DOC-08 | M | P2 |
| FR-BKP-005 | Copy to external drive. Warning if all backups are on the same disk or external copy is stale | M | P2 |
| FR-BKP-006 | Verification after creation and on demand | M | P2 |
| FR-BKP-007 | Retention (default daily 30, weekly 4, monthly 12) never removes the last verified backups | M | P2 |
| FR-BKP-008 | Backup history and failure notification | M | P2 |
| FR-BKP-009 | Pre-upgrade backup automatically before updates | M | P2 |
| FR-BKP-010 | Restore workflow with safety backup, maintenance mode, validation, staging restore, verification, history | M | P2 |
| FR-BKP-011 | Restore on a replacement laptop (first-run path) | M | P2 |
| FR-BKP-012 | Download/export of an encrypted backup file | S | P2 |
| FR-BKP-013 | Post-restore protections: hold stale queued messages, sequence safety check, session reset | M | P2 |
| FR-BKP-014 | Restore drill (test restore into scratch area) | S | P2 |
| FR-BKP-015 | Access only with `backup.*` permissions | M | P2 |

### 3.22 Licensing client (LIC) — see later documents 17, 34–36

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-LIC-001 | Online activation binds installation (deployment ID) to a registered business | M | P2 |
| FR-LIC-002 | Signed entitlement stored locally, verified by the backend with an embedded public key | M | P2 |
| FR-LIC-003 | Periodic online validation. Configurable offline grace period | M | P2 |
| FR-LIC-004 | Expired/revoked: read-only mode. Backup, export and restore remain possible. No data deleted | M | P2 |
| FR-LIC-005 | Owner cannot create a second business under one license | M | P2 |
| FR-LIC-006 | Deployment transfer to a replacement laptop (vendor-approved) | M | P2 |
| FR-LIC-007 | License state displayed to the Owner. Private keys never in Angular or client | M | P2 |

### 3.23 Audit, Health and Operations (AUD, SYS)

| ID | Requirement | Pri | Ph |
|---|---|---|---|
| FR-AUD-001 | Audit log of sensitive operations: logins, user/role changes, payments, reversals, refunds, invoice cancellations, settings, backups/restores, license, sensitive file views | M | P0 |
| FR-AUD-002 | Audit entries are append-only and viewable with `audit.view` | M | P0 |
| FR-AUD-003 | Each audit entry has user, time, action, record, before/after summary | M | P0 |
| FR-SYS-001 | System Health page: database, disk space, last backup, external backup age, scheduler heartbeat, message queue depth, license state | M | P2 |
| FR-SYS-002 | Maintenance mode blocks normal operations during restore/upgrade | M | P2 |
| FR-SYS-003 | Graceful startup and shutdown, crash recovery without data loss | M | P0 |
| FR-SYS-004 | Log files with rotation. Logs never contain passwords, tokens, or full personal documents | M | P0 |

---

## 4. External Interface Requirements

| Interface | Requirement |
|---|---|
| Browser | Current Chrome/Edge via `http://localhost:<port>`. Responsive layout (laptop first, tablet acceptable) |
| Backend REST API | JSON over HTTP on loopback, versioned (`/api/v1`), DTO-based, uniform error format (DOC-26..30 later) |
| MySQL | Local only, dedicated least-privilege application account, localhost binding |
| File system | Attachment and backup folders with restricted permissions |
| WhatsApp Business Cloud API | Outbound HTTPS. Credentials encrypted at rest. Template-based messaging |
| Licensing service | Outbound HTTPS to vendor. Signed responses verified locally |
| USB/external drive | Detected path. Copy and verify backups |
| Printers | Browser print for A4 and thermal receipts |

## 5. Non-Functional Requirements

### 5.1 Performance (proposed targets at capacity in §2.5, on recommended hardware, DOC-05)
| ID | Requirement |
|---|---|
| NFR-PERF-001 | List/search pages respond in ≤ 1 s (95th percentile), server-side pagination everywhere |
| NFR-PERF-002 | Recording a payment completes in ≤ 2 s |
| NFR-PERF-003 | Monthly billing run for 10,000 connections completes in ≤ 5 min |
| NFR-PERF-004 | Standard reports ≤ 10 s. Large exports run in background with progress |
| NFR-PERF-005 | Application ready ≤ 90 s after laptop boot |
| NFR-PERF-006 | Backup of 5 GB data ≤ 15 min. Restore ≤ 30 min |
| NFR-PERF-007 | Attachment image preview ≤ 1 s using thumbnails |

### 5.2 Reliability and availability
| ID | Requirement |
|---|---|
| NFR-REL-001 | Services auto-restart on crash |
| NFR-REL-002 | No committed financial transaction lost on unexpected shutdown (durable commits) |
| NFR-REL-003 | Scheduled jobs are persistent, idempotent and have catch-up |
| NFR-REL-004 | Target RPO ≤ 24 h by default (configurable to shorter). Target RTO ≤ 1 h on prepared hardware |
| NFR-REL-005 | No failover. Availability depends on the laptop (documented) |

### 5.3 Security (summary, details in docs 16, 37, 38)
| ID | Requirement |
|---|---|
| NFR-SEC-001 | Backend authorization on every endpoint, default deny |
| NFR-SEC-002 | Services bind to localhost only |
| NFR-SEC-003 | Input validation, parameterized queries only, output encoding |
| NFR-SEC-004 | CSRF protection, secure cookie attributes, security headers (CSP, frame denial) |
| NFR-SEC-005 | Secrets (database password, WhatsApp token, keys) never in browser, never in logs, protected by OS permissions |
| NFR-SEC-006 | Encrypted backups and protected key material |
| NFR-SEC-007 | File upload hardening (CR-001 §8) |
| NFR-SEC-008 | No private signing keys on the client laptop or in Angular |
| NFR-SEC-009 | Documented limitation: OS administrator access exposes local data |

### 5.4 Usability
| ID | Requirement |
|---|---|
| NFR-USA-001 | Common tasks (register customer, record payment, create complaint) in ≤ 5 steps |
| NFR-USA-002 | Plain-language validation and error messages |
| NFR-USA-003 | Confirmation for destructive/irreversible actions. Toasts for results |
| NFR-USA-004 | Consistent reusable components (DOC-41 later) |
| NFR-USA-005 | English UI. Urdu text supported (Unicode) in templates, receipts, customer names |

### 5.5 Maintainability and portability
| ID | Requirement |
|---|---|
| NFR-MNT-001 | Layered architecture, DTOs, repository pattern, externalized configuration |
| NFR-MNT-002 | Versioned database migrations only. No manual schema edits |
| NFR-MNT-003 | Automated tests for financial, security and permission logic |
| NFR-MNT-004 | Limited, listed dependencies |
| NFR-PRT-001 | Data directory relocatable (relative paths in database) |
| NFR-PRT-002 | Database access externalized so a future server database is feasible |

### 5.6 Data integrity and auditability
| ID | Requirement |
|---|---|
| NFR-DAT-001 | Exact decimal money. No floating point |
| NFR-DAT-002 | Financial records never hard-deleted. Corrections by compensating entries |
| NFR-DAT-003 | Transaction-time prices stored on transactions |
| NFR-DAT-004 | Foreign keys, unique constraints and transactions protect integrity |
| NFR-DAT-005 | Timestamps UTC. Display in business time zone |

### 5.7 Installability and operations
| ID | Requirement |
|---|---|
| NFR-OPS-001 | Guided installation by vendor. No manual database commands for the client |
| NFR-OPS-002 | Upgrade with automatic pre-upgrade backup and rollback procedure |
| NFR-OPS-003 | Health, disk-space and log monitoring visible to the Owner |

## 6. Data Requirements (summary)
Entities and rules are in DOC-07. Retention: financial and audit data kept indefinitely (archival later). Attachments retained per category policy. Logs rotated.

## 7. Offline Requirements
All functions except WhatsApp and license validation work without internet. Browser-side storage is limited to app shell and non-sensitive preferences. No browser-side queue for financial entries or files (D-014). Outgoing WhatsApp messages queue in the database.

## 8. Acceptance Linkage
Each FR maps to test cases in the Test Case Catalogue (doc 56) through the Requirements Traceability Matrix (doc 65). Release acceptance criteria are in doc 57.

## 9. Requirement Count by Priority
Counts are tracked in doc 65. This draft is reviewed for completeness in DOC-01 §9.
