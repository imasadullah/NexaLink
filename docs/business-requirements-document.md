# 02 — Business Requirements Document (BRD)

| Field | Value |
|---|---|
| Document ID | DOC-02 |
| Version | 0.1 (Draft) |
| Date | 2026-11-17 |
| Related | DOC-01 Charter, DOC-03 SRS |
| Convention | Business rules use IDs `BR-<AREA>-nn`. Defaults marked **[DEFAULT]** await confirmation (see DOC-01 §11). |

---

## 1. Purpose

This document states what the business needs, in business language: who does what, which rules apply, and which outcomes matter. DOC-03 (SRS) turns these needs into system requirements.

## 2. Business Context

- Local ISP in Pakistan serving residential and commercial customers.
- Currency: Pakistani Rupee (PKR). Time zone: Asia/Karachi.
- Typical contact data: 13-digit CNIC (optional), mobile numbers in Pakistani format, WhatsApp as the main customer channel.
- Payments are mostly cash, bank transfer and mobile wallets (for example JazzCash, Easypaisa).
- Staff are non-technical. The system must be simple and tolerant of mistakes.
- Estimated scale: about 2,000 customers now, design headroom for 10,000 customers and 20,000 connections [DEFAULT].

## 3. Stakeholders and Their Needs

| Role | Primary needs |
|---|---|
| ISP Owner | Whole-business view, control of users and money, safe backups, license |
| Manager | Approve installations, assign work, monitor collections and complaints |
| Cashier / Accountant | Record payments quickly, attach proof, issue receipts, see balances |
| Installation Technician | See assigned jobs, record cable used and equipment, photos |
| Network Technician | Handle outages and faults, update incidents |
| Customer Support | Register customers, log complaints, send messages |
| Customer (indirect) | Correct invoices, receipts, timely notifications |
| Vendor | Controlled licensing, supportable installations |

## 4. Current State vs. Target State

| Area | Current (as-is) | Target (to-be) |
|---|---|---|
| Customers | Registers/spreadsheets | Central records, multiple connections per customer |
| Billing | Manual monthly | Automatic monthly invoices with due dates |
| Payments | Paper/notes, partial amounts unclear | Full/partial/advance payments, allocation, receipts, proof |
| Evidence | Screenshots in phone chats | Proof attached to the payment record |
| Installations | Verbal/WhatsApp | Workflow with charges, assignment, equipment, photos |
| Complaints | WhatsApp calls | Tickets with assignment and history |
| Outages | Manual broadcast | Incident-driven WhatsApp notices to affected customers |
| Inventory | Memory | Stock, serial numbers, customer equipment history |
| Backup | None/irregular | Automatic encrypted backup to external drive, tested restore |

## 5. Business Processes

### BP-01 Customer onboarding and installation
1. Customer asks for a connection. Staff register the customer (or select an existing one).
2. Manager reviews the request and approves it.
3. Installation charges are prepared from the charge catalogue (installation, cable per meter, router, etc.).
4. Installer and (if needed) configuration technician are assigned.
5. Actual cable length, equipment, serial numbers, photos and remarks are recorded.
6. Router/modem configuration is verified. The connection is activated.
7. Installation invoice is generated. Payment is collected and a receipt issued.

### BP-02 Monthly billing cycle
1. On the configured billing day the system generates invoices for all active connections.
2. Each invoice shows package fee, recurring services, applicable tax, previous balance information and due date.
3. Reminders are queued for WhatsApp (3 days before due, on due date, 3 days after) if the customer consented.
4. Overdue customers appear in reports and dashboards.

### BP-03 Payment collection
1. Cashier selects customer, enters amount and method.
2. For non-cash methods the cashier enters the transaction reference and attaches proof.
3. System allocates the payment to invoices (oldest first by default, or manually). Surplus becomes customer credit.
4. System issues a numbered receipt. Customer balance updates immediately.
5. Mistakes are corrected only by reversal with a reason, never by editing or deleting.

### BP-04 Complaint handling
Customer complains → ticket created → assigned → work done → resolved with remarks → closed. History is kept.

### BP-05 Network outage
Authorized user creates an incident for zones/areas/connections → affected customers are identified automatically → outage message is queued → technician assigned → on restoration the incident is resolved and a restoration message is queued.

### BP-06 Inventory
Stock-in with supplier bill, stock-out to installations, equipment assigned to customers with serial numbers, returns and damaged items recorded, low-stock alerts shown.

### BP-07 Users on a shared laptop
Each staff member logs in with their own credentials, sees only what their role allows, and logs out. The next person logs in.

### BP-08 Backup and recovery
Automatic daily encrypted backup, copied to an external drive. Owner can run manual backups. After laptop failure, the business is restored on a new laptop from a backup.

## 6. Business Rules

### 6.1 Customers and connections
| ID | Rule |
|---|---|
| BR-CUS-01 | A customer can have many connections. Customer and connection are separate records |
| BR-CUS-02 | Customer ID and connection ID are system-generated, unique and human-readable (format configurable) |
| BR-CUS-03 | CNIC, email, father/husband name are optional. Name and at least one contact number are required |
| BR-CUS-04 | A WhatsApp number is separate from the contact number. Messaging uses the WhatsApp number |
| BR-CUS-05 | A customer with financial history is never hard-deleted. They are archived/deactivated |
| BR-CUS-06 | Connection statuses: Pending, Active, Suspended, Disconnected, Terminated (final) |
| BR-CUS-07 | Every connection status or package change is recorded with date, user and reason |
| BR-CUS-08 | Duplicate warning on matching CNIC or contact number (warn, not block) |

### 6.2 Packages and charges
| ID | Rule |
|---|---|
| BR-PKG-01 | Package prices are data, never hardcoded |
| BR-PKG-02 | A price change creates a new effective-dated price. It never alters existing invoices |
| BR-PKG-03 | Upgrades/downgrades take effect on a stated date. Billing for the change month follows the proration setting |
| BR-PKG-04 | A package in use cannot be deleted. It can be deactivated |
| BR-CHG-01 | Charge types: fixed, per meter, per piece, per visit, custom amount |
| BR-CHG-02 | The transaction stores the actual unit price, quantity and total at that time |
| BR-CHG-03 | Changing a charge rate never changes past charges |

### 6.3 Installation
| ID | Rule |
|---|---|
| BR-INS-01 | Workflow states: Requested, Under Review, Approved, Assigned, In Progress, Completed, Cancelled |
| BR-INS-02 | Connection can be activated only after installation is Completed and configuration verified |
| BR-INS-03 | Actual cable length and equipment used are recorded before completion |
| BR-INS-04 | Equipment with serial numbers is assigned to the customer and cannot be assigned to two customers at once |
| BR-INS-05 | Assignment history is preserved when reassigning |
| BR-INS-06 | Installation invoice is generated from the recorded charges at completion |

### 6.4 Billing
| ID | Rule |
|---|---|
| BR-BIL-01 | Invoices are generated automatically on the configured billing day for each Active connection [DEFAULT: one invoice per connection per calendar month] |
| BR-BIL-02 | Only one recurring invoice may exist per connection per billing period |
| BR-BIL-03 | Invoice numbers are unique and sequential per business. Number gaps must be explainable (cancelled invoices keep their number) |
| BR-BIL-04 | A new connection's first invoice is prorated by days in the month [DEFAULT, configurable] |
| BR-BIL-05 | An issued invoice is never edited. Corrections use credit notes or reversal |
| BR-BIL-06 | Due date = invoice date + configurable days [DEFAULT 9 days, so due on day 10] |
| BR-BIL-07 | Late fees are optional, configurable, and off by default |
| BR-BIL-08 | Suspended connections are billed according to a configurable policy [DEFAULT: not billed from the suspension date] |
| BR-BIL-09 | Tax is optional per package/charge and shown separately [DEFAULT: off] |
| BR-BIL-10 | Billing the same period twice must not create duplicates (running billing again is safe) |

### 6.5 Payments, receipts and proof
| ID | Rule |
|---|---|
| BR-PAY-01 | Payment methods are configurable: Cash, Bank Transfer, Mobile Wallet, Other |
| BR-PAY-02 | Full, partial and advance payments are allowed |
| BR-PAY-03 | Default allocation: oldest unpaid invoice first. Manual allocation allowed with permission |
| BR-PAY-04 | Amount not allocated is customer credit and is applied to future invoices |
| BR-PAY-05 | Confirmed payments are never edited or deleted. Mistakes are fixed by reversal with reason (and approval if maker-checker is on) |
| BR-PAY-06 | Refunds are recorded as separate transactions linked to the original payment/credit |
| BR-PAY-07 | Every confirmed payment gets a unique, sequential receipt number. Reprints are marked as duplicate |
| BR-PAY-08 | Payment methods can require a transaction reference and proof. Required by default for non-cash methods |
| BR-PAY-09 | Proof is evidence only. It never changes balances by itself |
| BR-PAY-10 | Duplicate transaction reference or duplicate proof file raises a warning |
| BR-PAY-11 | Bypassing a required proof needs special permission and a recorded reason |
| BR-PAY-12 | Customer balance = sum of ledger entries. It is never typed in by hand |

### 6.6 Complaints
| ID | Rule |
|---|---|
| BR-CMP-01 | Statuses: Open, Assigned, In Progress, On Hold, Resolved, Closed, Cancelled |
| BR-CMP-02 | Resolution remarks are required to resolve. Reassignments keep history |
| BR-CMP-03 | Complaints can be raised against a customer connection |
| BR-CMP-04 | A closed complaint can be reopened only with permission and a reason |

### 6.7 Network operations and communication
| ID | Rule |
|---|---|
| BR-NET-01 | Every connection belongs to one network zone |
| BR-NET-02 | An incident targets all customers, areas, zones or selected connections. Affected customers are computed automatically and recorded |
| BR-NET-03 | Resolving an incident offers a restoration message to the same affected customers |
| BR-COM-01 | Messages go only to customers who have not opted out |
| BR-COM-02 | Business-initiated messages use approved templates (WhatsApp policy). Free-text is only for allowed conversation windows |
| BR-COM-03 | The same reminder for the same invoice is never sent twice |
| BR-COM-04 | Messages queue when internet is unavailable and are retried later with limits |
| BR-COM-05 | Every message has a status and history. Failed messages stay visible |
| BR-COM-06 | Opt-in/opt-out is recorded with date, source and user |

### 6.8 Inventory
| ID | Rule |
|---|---|
| BR-INV-01 | Stock changes only through transactions: stock in, stock out, adjustment, assignment, return, damage |
| BR-INV-02 | Stock cannot go negative unless explicitly allowed by setting |
| BR-INV-03 | Serialized items are tracked individually with a unique serial number |
| BR-INV-04 | Adjustments need a reason and permission |
| BR-INV-05 | Low-stock threshold per item triggers alerts |

### 6.9 Users and access
| ID | Rule |
|---|---|
| BR-USR-01 | Every person has their own login. Shared accounts are prohibited by policy |
| BR-USR-02 | Permissions are enforced by the backend. UI hiding is only convenience |
| BR-USR-03 | There must always be at least one active ISP Owner |
| BR-USR-04 | Technicians see only work assigned to them unless granted more |
| BR-USR-05 | Users cannot grant permissions they do not hold themselves (except the Owner) |
| BR-USR-06 | An employee does not need a login. A user may link to an employee |
| BR-USR-07 | Users are deactivated, not deleted, when they leave |

### 6.10 Attachments (CR-001)
| ID | Rule |
|---|---|
| BR-ATT-01 | Attachments on confirmed financial records cannot be deleted. They can be voided with a reason |
| BR-ATT-02 | Replacing proof = upload new, void old |
| BR-ATT-03 | Non-financial attachments can be deleted by permission and are logged |
| BR-ATT-04 | Sensitive attachments (identity documents, employee documents) need extra permission and viewing is logged |
| BR-ATT-05 | Allowed types are images and PDF only, with size limits |
| BR-ATT-06 | An attachment always belongs to a record |

### 6.11 Backup, license and data
| ID | Rule |
|---|---|
| BR-BKP-01 | Backups are automatic, encrypted, verified and copied to a destination other than the main disk |
| BR-BKP-02 | Restore is allowed only to authorized users, always creates a safety backup first, and requires the recovery kit |
| BR-BKP-03 | A backup can only be restored into the same business (business identity match) |
| BR-LIC-01 | One license belongs to one registered business |
| BR-LIC-02 | Temporary internet loss never immediately disables the system (grace period) |
| BR-LIC-03 | License expiry or revocation never deletes or corrupts data. The system becomes read-only with backup/export still available [DEFAULT] |
| BR-LIC-04 | A different business requires separate vendor authorization |
| BR-DAT-01 | All primary business data stays on the client laptop |
| BR-DAT-02 | Financial and history records are never hard-deleted |

## 7. Assumptions

1. The client owns or will buy a suitable laptop and an external USB drive.
2. The client has or can create a WhatsApp Business account and accepts WhatsApp's costs and policies.
3. Staff will log out after use.
4. The vendor supports installation and activation.
5. Initial data migration from registers/spreadsheets is by import or manual entry (an import tool is Should-have, see SRS).

## 8. Constraints

Single laptop; no cloud; no Angular Material; official WhatsApp API only; Windows primary OS [DEFAULT]; local MySQL; budget-friendly (free development tools); documentation first.

## 9. Dependencies

WhatsApp Business Cloud API (internet, Meta account, approved templates); vendor licensing service (internet for activation/validation); client hardware and external drive; MySQL and Java runtime; browser (current Chrome or Edge).

## 10. Success Criteria

| ID | Criterion |
|---|---|
| SC-01 | All active customers migrated and billed by the system for 3 consecutive months with zero unexplained balance differences |
| SC-02 | 100% of non-cash payments have reference and proof (except authorized overrides) |
| SC-03 | Restore to a different laptop completed and verified within the target time |
| SC-04 | Role tests pass: cashier and technician cannot reach restricted data by UI or direct API |
| SC-05 | Billing and reminders run correctly after the laptop was off for a day |
| SC-06 | Owner can operate daily tasks without vendor help after training |

## 11. Business-Level Risks

Staff resistance to change; data-entry quality during migration; laptop theft or damage; confusion between receipt (issued) and proof (uploaded); owner loses recovery kit; customers dispute reminders (consent); regulatory or tax obligations not covered (to be reviewed locally; this package gives no legal advice).

## 12. Out of Scope (restated)

Multi-computer access, cloud hosting, customer portal/app, payment gateways, router automation, accounting ledger, payroll processing, inbound WhatsApp handling.
