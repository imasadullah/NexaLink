# 01 — Project Charter and Vision

| Field | Value |
|---|---|
| Document ID | DOC-01 |
| Project | ISP Operations & Management System (ISP ERP) |
| Version | 0.1 (Draft for approval) |
| Date | 2026-11-17 |
| Status | Draft. Items marked **[DEFAULT]** are assumed until you confirm or change them. |
| Related | 02 BRD, 03 SRS, 04 Architecture, 05 Deployment, 06 User & Roles, 07 Database Plan, 08 Backup & Restore, CR-001 Attachments |
| Rule | Documentation only. No application code until explicitly authorized. |

---

## 1. Vision

A professional, easy-to-use ISP management system that a small or medium Internet Service Provider can run entirely on **one laptop**, without a server, cloud database or monthly hosting cost. It replaces registers, spreadsheets and WhatsApp-only workflows with one reliable system for customers, packages, installations, billing, payments, receipts, complaints, outages, inventory, WhatsApp notifications, backup and reporting.

The first client is a local ISP in a village/town in Pakistan. The product is built so the vendor (you) can sell it to other ISPs under controlled licensing.

## 2. Problem Statement

| Today | Consequence |
|---|---|
| Customer data in registers/spreadsheets | Duplicates, errors, lost records |
| Manual monthly billing | Late, inconsistent invoices |
| Payments noted on paper or in chats | Unclear balances, disputes, no proof trail |
| Outage news sent by hand | Slow communication, customer complaints |
| Equipment tracked from memory | Lost stock, no equipment history |
| No reliable backup | One laptop failure can end the business records |

## 3. Business Objectives

| ID | Objective | Success measure (proposed) |
|---|---|---|
| OBJ-01 | Central customer, connection and employee records | 100% of active customers in system at go-live |
| OBJ-02 | Automatic monthly invoicing | Invoices generated with no manual work; zero duplicate invoices |
| OBJ-03 | Accurate balances, partial/advance payments, receipts | Customer balance always equals ledger; every payment has a receipt |
| OBJ-04 | Payment evidence | Non-cash payments carry attached proof (screenshot/slip) |
| OBJ-05 | Complaint and installation tracking | Every job assigned, timed and closed in system |
| OBJ-06 | Outage and fee-reminder messaging via WhatsApp | Messages queued automatically; failures visible and retryable |
| OBJ-07 | Inventory and equipment history | Serial-tracked equipment, low-stock alerts |
| OBJ-08 | Role-based access on a shared laptop | Each person has own login; backend enforces permissions |
| OBJ-09 | Works without internet for core operations | Billing, payments, complaints, reports work offline |
| OBJ-10 | Safe, recoverable data | Encrypted automatic backups; tested restore on a replacement laptop |
| OBJ-11 | Vendor-controlled licensing | One license = one registered business |

## 4. Scope

### 4.1 In scope (current release)
Customers and connections; employees; packages and charges; installation workflow; billing (one-time and recurring); payments, receipts and payment proof; refunds and reversals; complaints; communication center (WhatsApp Business Cloud API); network zones and incidents; inventory and equipment; attachments; reports and dashboards; users, roles and permissions; audit log; backup and restore; license client (activation/validation); local installation, operations and recovery documentation.

### 4.2 Out of scope (current release)
Multi-computer or LAN access; dedicated server; cloud hosting or cloud database; remote staff access; customer self-service portal or mobile app; online payment gateways; automatic router/RADIUS/PPPoE control (suspension of service is a status change only) **[DEFAULT]**; tax-authority integration; full accounting/general ledger; payroll processing (salary/attendance are optional later); receiving customer messages via WhatsApp (needs a public endpoint).

Architecture stays clean enough that out-of-scope items can be added later through change requests. Nothing for them is built now.

## 5. Key Constraints

1. One client laptop hosts everything: Angular frontend, Spring Boot backend, MySQL, files, backups.
2. MySQL is the permanent source of truth. IndexedDB is supplementary and never holds authoritative business data.
3. Angular 21, Bootstrap 5, custom CSS. **No Angular Material.** Avoid heavy UI frameworks and unnecessary dependencies.
4. Spring Boot, Spring Security, Spring Data JPA, REST.
5. Official WhatsApp Business Cloud API only. No unofficial automation.
6. Backend must run scheduled work (billing, reminders, backups) without the browser open.
7. Licensing must never delete or withhold the client's business data.

## 6. Stakeholders

| Stakeholder | Interest |
|---|---|
| Vendor (you) | Sells, licenses, supports the product |
| ISP Owner | Controls business, users, backups |
| Manager | Daily operations, approvals |
| Cashier / Accountant | Billing, payments, receipts |
| Installation / Network Technicians | Jobs, equipment, site records |
| Customer Support | Complaints, customer communication |
| Customers | Receive invoices, receipts, notifications |

## 7. Architecture Verdict (summary of DOC-04)

**The single-laptop, multi-user architecture is appropriate**, provided these conditions are accepted:

| # | Condition | Why |
|---|---|---|
| 1 | Backend and MySQL run as **operating-system services**, not manual programs | Scheduled work and restarts must not depend on a person |
| 2 | Services bind to **localhost only** | Prevent accidental exposure on the network |
| 3 | **Backups must reach an external drive**, with an offline recovery kit | The laptop is a single point of failure |
| 4 | **Laptop power/sleep settings** are configured | A sleeping laptop runs no billing, reminders or backups |
| 5 | Jobs run with **catch-up logic** after the laptop was off | Missed runs must not skip billing |
| 6 | Accept **limited availability** (no failover) | Realistic for one laptop |
| 7 | Accept that **OS administrators can read local data** | Application security cannot replace laptop security |

Challenges to the original brief, with recommendations, are in Section 9.

## 8. Release Strategy (high level, detailed in Roadmap doc 61)

| Phase | Content |
|---|---|
| P0 Foundation | Project skeleton, schema migrations, identity, sessions, RBAC, bootstrap-admin, audit, settings, health |
| P1 Core Business | Customers, connections, employees, packages, charges, billing, payments, receipts, attachments (payment proof), basic reports |
| P2 Safety | **Backup & restore (go-live gate)**, license client, installer and service setup |
| P3 Operations | Installations, complaints, network zones/incidents, inventory |
| P4 Communication | WhatsApp templates, reminders, outage/restoration messages, queue and retry |
| P5 Polish | Dashboards, full reports, PWA shell, performance, hardening, UAT, pilot |

**Go-live rule:** no real business data is entered in production until backup and tested restore work (P2).

## 9. Missing Decisions, Conflicts and Risks Found in the Original Brief

### 9.1 Conflicts and clarifications

| # | Finding | Resolution proposed |
|---|---|---|
| C-1 | "Offline" and PWA/IndexedDB imply browser-side offline work, but the backend is local, so the app already works without internet | "Offline" means **no internet**, not no backend. No browser-side queue of financial entries. PWA limited to app shell. Sensitive files never stored in IndexedDB |
| C-2 | JWT is cloud-oriented | Use **server-side sessions** (HttpOnly cookie, CSRF protection, DB-backed, revocable) |
| C-3 | WhatsApp delivery/read status needs a **public webhook**, impossible on a closed laptop | Track API acceptance and failures locally. Delivery/read status needs a relay or tunnel (future decision). See Q-06 |
| C-4 | Customer sends payment screenshot via WhatsApp | Staff upload proof manually. Inbound WhatsApp is out of scope |
| C-5 | "Prevent sharing" vs "restore on another laptop" | Backup tied to business ID. Vendor approves **deployment transfer** for the new laptop. Restore is never blocked by license state |
| C-6 | Technicians in the field cannot reach a localhost-only system | Office user enters job results and photos for now. LAN/mobile access is a future change request |
| C-7 | Scheduled jobs on a laptop that may be off or asleep | Persistent job table with catch-up on startup |
| C-8 | One active user, but "session timeout" and "quick switch" | Single active interactive session. New login supersedes the old one. Switching requires re-authentication |

### 9.2 Missing requirements added

Invoice numbering and gapless sequences; payment idempotency (double-click protection); proration rules; invoice immutability with credit-note corrections; restore-time duplicate numbering and duplicate message risk; health monitoring page; disk-space guard; forgotten-owner-password recovery; data-scope rules for technicians; payment proof and receipt model (CR-001); maker-checker option for reversals and refunds; time-zone and currency handling (PKR, Asia/Karachi, stored in UTC); installer legal check for bundling MySQL.

### 9.3 Top risks (full register in doc 63)

| ID | Risk | Mitigation |
|---|---|---|
| R-01 | Laptop failure loses all data | Encrypted backups to external drive, offline recovery kit, restore drills |
| R-02 | Lost backup recovery key makes backups unreadable | Recovery kit printed and stored by owner. Optional vendor escrow |
| R-03 | Financial errors (duplicate invoice, wrong balance) | Append-only ledger, DB constraints, idempotent jobs, reconciliation checks |
| R-04 | Shared laptop exposes data between staff | Individual logins, session clearing, permissions on backend, audit |
| R-05 | Local license bypass | Signed entitlements and commercial agreement. No claim of impossibility |
| R-06 | WhatsApp policy/cost/template approval | Official API, approved templates, opt-in, queue and retry |
| R-07 | Disk full from attachments/backups | Compression, limits, free-space guard, alerts |
| R-08 | Support burden of installs on varied laptops | Standard installer, health checks, supported OS list |
| R-09 | AI-assisted development produces inconsistent code | Small increments, these documents as source of truth, decision log, tests |
| R-10 | MySQL redistribution licensing | Legal review, or installer downloads official MySQL (Q-11) |

## 10. Decision Log (initial)

Status "Proposed" means recommended and used by the documents until you decide otherwise.

| ID | Decision | Status |
|---|---|---|
| D-001 | Modular monolith, single deployable Spring Boot application | Proposed |
| D-002 | Spring Boot serves the Angular build from one local URL, bound to localhost | Proposed |
| D-003 | Server-side sessions instead of JWT | Proposed |
| D-004 | MySQL is the only authoritative store | Accepted (brief) |
| D-005 | Internal BIGINT keys plus public UUID for API exposure | Proposed |
| D-006 | Money in exact decimal; timestamps in UTC; business time zone setting | Proposed |
| D-007 | Versioned schema migrations (Flyway) | Proposed |
| D-008 | Append-only ledger; corrections via compensating entries | Proposed |
| D-009 | Outbox pattern for WhatsApp; persistent scheduler with catch-up | Proposed |
| D-010 | Hybrid-encrypted backups, private key held offline as recovery kit | Proposed |
| D-011 | Restore into a staging schema first, then switch | Proposed |
| D-012 | License expiry never deletes data. It moves the app to read-only with backup/export still allowed | Proposed |
| D-013 | One central attachment module (CR-001, D-ATT-01) | Proposed |
| D-014 | No browser-side file queue (CR-001, D-ATT-02) | Proposed |
| D-015 | Windows 10/11 64-bit is primary target OS; Linux secondary | Proposed [DEFAULT] |
| D-016 | Backend and MySQL run as OS services | Proposed |
| D-017 | Password hashing with bcrypt (cost ≥ 12). Argon2id optional if the extra dependency is accepted | Proposed |
| D-018 | Maker-checker (second approval) optional for reversals/refunds, configurable | Proposed |
| D-019 | Backup v1 = full encrypted archive (database + attachments). Incremental attachment repository planned as evolution (DOC-08) | Proposed |
| D-020 | Custom Angular components on Bootstrap CSS. Bootstrap JS not used | Proposed |

## 11. Open Questions (most important only)

Development can start with the [DEFAULT] answers. Tell me where you disagree.

| ID | Question | [DEFAULT] |
|---|---|---|
| Q-01 | Client laptop OS? | Windows 10/11 64-bit |
| Q-02 | Billing model: invoice per connection or per customer? Cycle: calendar month, anniversary, or per-customer day? Prorate first month? | One invoice per connection, calendar-month cycle, generated on day 1, due day 10, first invoice prorated by days (all configurable) |
| Q-03 | Which payment methods require proof? | All non-cash methods |
| Q-04 | Payment verification workflow (Pending → Verified)? | No in v1 (fields reserved) |
| Q-05 | Service suspension: only a status change, no router control? | Yes |
| Q-06 | Does the ISP have a WhatsApp Business account? Is delivered/read status needed (requires public webhook)? | Track accepted/failed only |
| Q-07 | Language: English UI with Urdu-capable messages/receipts? Full Urdu RTL UI later? | English UI. Unicode Urdu in templates and receipts |
| Q-08 | Will the client own an external USB drive for backups? Backup time? | Yes, required. Daily 21:00 plus catch-up |
| Q-09 | Number of customers expected? | 2,000 now, design for 10,000 |
| Q-10 | Is the licensing server a separate vendor-side sub-project? | Yes, specified later, built last. Client has a license-check abstraction early |
| Q-11 | Bundle MySQL in the installer (needs legal review) or have the installer fetch it? | Installer fetches official MySQL |
| Q-12 | Sales/withholding tax on bills? | Optional tax rate per package, off by default |
| Q-13 | Receipt format: A4 or thermal (58/80 mm)? | A4 plus 80 mm thermal |
| Q-14 | Late fees? | Optional, off by default |
| Q-15 | Who enters technician job data (laptop in office)? | Office user |

CR-001 questions Q-ATT-01 … Q-ATT-08 remain valid and use the defaults stated there.

## 12. Governance and Change Control

- Every document has a version and date. Changes use a numbered Change Request (CR-nnn), as CR-001 did.
- IDs are stable: OBJ, BR, FR, NFR, D, Q, R, TC. Never renumber. Retire IDs instead.
- The Decision Log and Open Questions are updated whenever a document changes a decision.
- CR-001 is incorporated into DOC-02, 03, 06, 07 and 08. The CR file stays as history.

## 13. Using This Package With an AI Coding Assistant

1. Keep all documents in a `docs/` folder in the repository.
2. Build in the phase order of Section 8. One module per session.
3. For each task give the assistant: the relevant SRS module section, DOC-07 tables, DOC-06 permissions, and the Decision Log. State "do not add dependencies not listed in DOC-04 §12".
4. Ask for tests with every feature. Check financial rules (DOC-07 §8) with tests first.
5. Reject output that violates a decision (for example JWT, Angular Material, frontend-only permission checks, hard-deleting financial records).
6. If code and documents disagree, fix the document through a CR, not silently in code.

## 14. Glossary

| Term | Meaning |
|---|---|
| Connection | One internet service at an installation address, belonging to a customer |
| Zone | Network area grouping connections |
| Ledger | Append-only list of financial entries per customer |
| Proof | Customer-supplied evidence of payment, uploaded as an attachment |
| Receipt | System-issued numbered document confirming a payment |
| Outbox | Database queue of messages to send |
| Recovery kit | Offline key material needed to decrypt backups |
| Maintenance mode | State in which only restore/administration operations are allowed |
| Deployment ID | Unique identifier of one installation, used by licensing |
