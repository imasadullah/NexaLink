# 17 — Test Strategy, Test Case Catalogue, Acceptance Criteria and Performance Testing

| Field | Value |
|---|---|
| Document ID | DOC-17 |
| Version | 0.1 (Draft) |
| Date | 2026-11-18 |
| Covers original deliverables | #55 Test Strategy, #56 Test Case Catalogue, #57 Acceptance Criteria, #58 Performance Testing Strategy, #59 Security Testing Strategy (pointer to DOC-15 §7), #60 Deployment Checklist (test part) |
| Related | DOC-03 (requirements), DOC-06 §14–15, DOC-08 §16, DOC-12 §5, DOC-13 §3.7, DOC-15 §7 |

---

## 1. Test Strategy

### 1.1 Levels
| Level | Scope | Who/when |
|---|---|---|
| Unit | Domain rules, calculations (proration, rounding, allocation, status transitions), validators | Written with each task. No Spring context |
| Service/integration | Application services against a **real MySQL test database**: locking, uniqueness, idempotency, migrations, scheduler, outbox | Each task touching data |
| API | Controllers with the security chain: permissions per role, validation, error format, headers, CSRF | Each endpoint |
| Frontend unit | Services, guards, directive, form validators, key components | Each frontend task |
| End-to-end (manual script first, automated later) | Business workflows through the UI | End of each phase |
| Non-functional | Performance, security, backup/restore, offline/restart | Phase 5 and before each release |
| User acceptance (UAT) | Real staff roles on a pilot installation with test data | Before go-live |

### 1.2 Principles
1. Financial rules, permissions and backup/restore have the highest test priority.
2. Tests use fake data only. Never real customer data.
3. The Clock is injectable. Tests simulate dates (billing days, due dates, grace periods, session timeouts).
4. Each defect gets a regression test.
5. Test data builders create customers, packages, invoices, payments quickly and consistently.
6. A task is not done until its tests pass **when run** (not just written).
7. Release gate: all Must test cases pass, no open High/Critical defects.

### 1.3 Environments
Developer machine (unit, service, API with local MySQL); clean Windows test laptop or VM (installer, services, restart/power-loss tests, restore on a "replacement" laptop); pilot laptop (UAT with sample data).

### 1.4 Execution sheet
Each case below is tracked in a sheet with columns: **Test Case ID, Scenario, Preconditions, Test Steps, Expected Result, Actual Result, Pass/Fail Status, Tester, Date, Defect ID**. The catalogue lists the first five; execution fills the rest.

### 1.5 Defect severity
Critical (data loss, financial error, security breach, cannot start); High (core workflow blocked); Medium (workaround exists); Low (cosmetic).

## 2. Test Case Catalogue

Priority: M = must pass for release, S = should. IDs: `TC-<area>-nnn`.

### 2.1 Authentication, sessions, users (DOC-06)
| ID | Scenario | Preconditions | Steps | Expected | Pri |
|---|---|---|---|---|---|
| TC-AUTH-001 | Valid login | Active user | Login with correct credentials | Session created, profile and permissions returned, history row SUCCESS | M |
| TC-AUTH-002 | Wrong password / unknown user | — | Login with wrong password; login with unknown username | Same generic error and similar response time, FAILED recorded | M |
| TC-AUTH-003 | Lockout | Lockout 5/15 | 5 wrong passwords then correct one | Account locked, correct password refused until lock expires or Owner unlocks | M |
| TC-AUTH-004 | Forced password change | New user | Login with temporary password; call another API | Only change-password/logout/me allowed until changed | M |
| TC-AUTH-005 | Password policy | — | Change to short, common, username-containing, recently used password | Each rejected with clear message | M |
| TC-AUTH-006 | Idle timeout | Idle timeout 10 min | Advance clock 11 min, call API | 401 `AUTH_SESSION_EXPIRED`, session ended TIMEOUT | M |
| TC-AUTH-007 | Single active session | User A logged in | User B logs in; A calls API | A gets `AUTH_SUPERSEDED`, history SUPERSEDED | M |
| TC-AUTH-008 | Logout clears state | Logged in with pages open | Logout; press Back; open direct URL | Login shown, no data visible, no cached API data | M |
| TC-AUTH-009 | CSRF | Logged in | POST without CSRF token | 403 `CSRF_INVALID` | M |
| TC-AUTH-010 | Re-authentication | Logged in | Reverse payment without re-auth; then reauthenticate and retry within window | First 403 `AUTH_REAUTH_REQUIRED`, then success; after window expiry required again | M |
| TC-AUTH-011 | Recovery code | Owner with code | Reset password with code; reuse code | Works once; second use fails; audited | M |
| TC-AUTH-012 | Vendor reset token | Valid signed token | Use token for the right deployment; use wrong deployment/expired/reused | Only the valid use succeeds; others rejected | M |
| TC-USR-001 | Create user | Owner | Create cashier | Temporary password shown once, status PENDING_FIRST_LOGIN | M |
| TC-USR-002 | Deactivate user | User logged in | Owner deactivates | User session ended; login refused | M |
| TC-USR-003 | Last Owner protection | One Owner | Deactivate or demote that Owner | Blocked `LAST_OWNER_PROTECTED` | M |
| TC-USR-004 | Permission escalation | Manager with `user.manage` granted | Manager assigns Owner role or permissions they lack | Blocked `PERMISSION_ESCALATION` | M |
| TC-USR-005 | Role change applies immediately | Cashier logged in | Owner removes `payment.create` | Next cashier request denied without re-login | M |
| TC-USR-006 | Provisioning once | Fresh DB | Run bootstrap-admin twice | First creates Owner and prints one-time password; second refuses; no plain password in logs/DB | M |
| TC-USR-007 | Role matrix | All roles | Automated call of every endpoint per role | Matches DOC-12 exactly | M |
| TC-USR-008 | Data scope | Technician with assigned and unassigned jobs | List and get by ID (UI and API) | Only assigned visible; others 404 | M |

### 2.2 Customers, connections, catalogue
| ID | Scenario | Preconditions | Steps | Expected | Pri |
|---|---|---|---|---|---|
| TC-CUS-001 | Register customer | Cashier lacks permission, Support has | Create with required fields | Created with code CUS-000001, audit written | M |
| TC-CUS-002 | Validation | — | Bad CNIC, phone formats, empty name | Field errors per DOC-09 | M |
| TC-CUS-003 | Phone normalization | — | Enter `0300-1234567` | Stored `+923001234567` | M |
| TC-CUS-004 | Duplicate warning | Existing CNIC | Create another with same CNIC | 422 warning, succeeds after acknowledge | S |
| TC-CUS-005 | Archive rules | Customer with balance | Archive | Refused until zero balance/confirmation; with history never hard-deleted | M |
| TC-CUS-006 | Sensitive field masking | User without permission | Open customer | CNIC masked/omitted | M |
| TC-CUS-007 | Import | CSV with errors | Validate then commit | Error report; only valid rows committed after confirmation | S |
| TC-CON-001 | Multiple connections | Customer | Add 2 connections | Both listed; billing per connection | M |
| TC-CON-002 | Status transitions | — | Try illegal transition (TERMINATED → ACTIVE) | 409 `INVALID_STATE_TRANSITION` | M |
| TC-CON-003 | Package change | Connection with invoices | Change package effective next month | History row; old invoices unchanged; next invoice new price | M |
| TC-CON-004 | Suspend/reactivate | Active connection | Suspend, run billing, reactivate mid-month, run sweep | Not billed while suspended; prorated invoice after reactivation | M |
| TC-PKG-001 | Price change | Package with invoices | Add new price effective date | Existing invoices unchanged; overlap rejected | M |
| TC-PKG-002 | In-use package | Package assigned | Delete | Blocked; deactivate allowed | M |
| TC-CHG-001 | Per-meter charge | Rate 20/meter | 100 meters | Unit price 20, quantity 100, total 2000 stored on transaction | M |
| TC-CHG-002 | Rate change | Past charge exists | Change rate | Past charge unchanged | M |

### 2.3 Billing and payments (highest priority)
| ID | Scenario | Preconditions | Steps | Expected | Pri |
|---|---|---|---|---|---|
| TC-BIL-001 | Monthly run | 3 active connections | Run for current period | 3 invoices, sequential numbers, due date offset applied, ledger debits, balances updated | M |
| TC-BIL-002 | Idempotent run | Run completed | Run again / sweep | 0 new invoices, skipped counted, no errors | M |
| TC-BIL-003 | Concurrent runs | — | Two runs simultaneously | No duplicate invoices (unique key), no deadlock | M |
| TC-BIL-004 | Catch-up | Laptop off across 2 billing days | Start system | Missing periods billed in order, bounded by max periods | M |
| TC-BIL-005 | Proration first month | Activated on day 11 of 30-day month | Run/sweep | Line = round(price × 20/30, 2), typed PRORATION | M |
| TC-BIL-006 | Rounding and tax | Taxable package 16% | Generate invoice | Half-up per line, totals consistent | M |
| TC-BIL-007 | Suspended policy | NOT_BILLED | Run with suspended connection | Not invoiced | M |
| TC-BIL-008 | Credit note | Invoice 1000 unpaid | Credit 300 | Outstanding 700, ledger credit, status PARTIALLY_PAID | M |
| TC-BIL-009 | Cancel invoice | Unpaid invoice | Cancel with reason | Status CANCELLED, ledger credit, number retained, period re-billable | M |
| TC-BIL-010 | Cancel paid invoice | Invoice with allocation | Cancel | Blocked `INVOICE_HAS_ACTIVE_PAYMENTS` | M |
| TC-BIL-011 | Immutable invoice | Issued invoice | Try to edit lines/amounts via API | No such endpoint; DB update attempt not possible through app | M |
| TC-BIL-012 | Gapless numbers | Failure injected mid-transaction | Rollback | Next invoice number has no gap | M |
| TC-PAY-001 | Full payment | Invoice 1000 | Pay 1000 cash | Invoice PAID, receipt issued, balance 0, ledger credit | M |
| TC-PAY-002 | Partial payment | Invoice 1000 | Pay 400 | PARTIALLY_PAID, outstanding 600 | M |
| TC-PAY-003 | Advance payment | No open invoices | Pay 1500 | Unallocated 1500, balance −1500; next invoice auto-applied | M |
| TC-PAY-004 | Auto allocation order | Three invoices with different due dates | Pay amount covering two and a half | Oldest due first; remainder partial | M |
| TC-PAY-005 | Manual allocation limits | — | Allocate more than invoice outstanding or amount | `ALLOCATION_EXCEEDS_*` | M |
| TC-PAY-006 | Idempotency | — | Send same request twice with same key | One payment, second returns same result with replay header | M |
| TC-PAY-007 | Double submit different key | — | Click twice quickly | Second blocked by UI; if sent, duplicate-reference warning for non-cash | M |
| TC-PAY-008 | Proof required | Method requires proof | Pay without proof | `PROOF_REQUIRED` | M |
| TC-PAY-009 | Proof override | User with override | Pay without proof with reason | Accepted; override flag, reason, user stored; audited | M |
| TC-PAY-010 | Override denied | User without override | Same | 403 | M |
| TC-PAY-011 | Duplicate reference | Existing non-reversed payment ref ABC123 | Pay with ABC123 | Warning; proceeds only on acknowledge | S |
| TC-PAY-012 | Backdating | Max 7 days | Payment dated 10 days ago | `BACKDATE_NOT_ALLOWED` | M |
| TC-PAY-013 | Atomicity | Failure injected after allocation | Pay | Nothing persisted (no payment, ledger, receipt) | M |
| TC-PAY-014 | Concurrent payments same customer | — | Two payments in parallel | Balance correct, no lost update, no deadlock | M |
| TC-PAY-015 | Reverse payment | Paid invoice | Reverse with reason and re-auth | Allocations reversed, invoice outstanding restored, ledger debit, receipt VOID, proof retained | M |
| TC-PAY-016 | Reverse with refund | Payment with completed refund | Reverse | Blocked `HAS_DEPENDENCIES` | M |
| TC-PAY-017 | Maker-checker | Cashier with `.request` only | Request reversal; manager approves; cashier tries to approve own | Request created, executes on approval; self-approval refused | M |
| TC-PAY-018 | Refund limits | Credit available 500 | Refund 800 | `INSUFFICIENT_CREDIT` | M |
| TC-PAY-019 | Reconciliation | Tamper cache value in test DB | Run job | Mismatch reported, ledger value authoritative | M |
| TC-PAY-020 | Balance after restore sequence | After restore test | See TC-BKP | — | M |

### 2.4 Receipts and attachments (CR-001)
| ID | Scenario | Preconditions | Steps | Expected | Pri |
|---|---|---|---|---|---|
| TC-RCP-001 | Receipt content | Payment with allocations | View/print | Number, customer, allocations, balance after from snapshot | M |
| TC-RCP-002 | Reprint | Receipt printed once | Print again | DUPLICATE COPY mark, print log row | M |
| TC-RCP-003 | Snapshot stability | Change customer name after payment | Reprint | Receipt shows original snapshot | M |
| TC-RCP-004 | Void on reversal | Payment reversed | Open receipt | VOID / REVERSED, number retained | M |
| TC-RCP-005 | Receipt formats | — | A4, 80 mm, 58 mm PDF | Layouts render, Urdu text displays | S |
| TC-ATT-001 | Valid proof upload | Cashier | Upload JPEG 300 KB | Stored with checksum, linked, thumbnail | M |
| TC-ATT-002 | Fake image | Executable renamed .jpg | Upload | Rejected by content check | M |
| TC-ATT-003 | Size and type limits | — | 6 MB proof; SVG/ZIP | 413 / 415 from backend | M |
| TC-ATT-004 | Path traversal name | — | Filename `../../x.jpg` | Sanitized, stored under generated name | M |
| TC-ATT-005 | Direct access | Logged out or unauthorized | GET content URL | 401 / 404 | M |
| TC-ATT-006 | Financial attachment delete | Confirmed payment | Delete proof | Not available; void with reason works; file retained | M |
| TC-ATT-007 | Sensitive access log | Identity doc | View as permitted user | Access log row; unpermitted user denied | M |
| TC-ATT-008 | Duplicate file warning | Same file on another payment | Upload | Warning returned | S |
| TC-ATT-009 | EXIF stripping | Photo with GPS | Upload customer-related photo | GPS removed (setting on) | S |
| TC-ATT-010 | Disk guard | Free space below critical | Upload | Refused with message | M |
| TC-ATT-011 | Purge delay | Non-financial deleted | Wait/clock advance beyond purge delay | File removed only after delay | S |
| TC-ATT-012 | Integrity check | Delete file from disk, corrupt another | Run check | Missing and mismatched files reported | S |

### 2.5 Operations: installation, complaints, network, inventory
| ID | Scenario | Steps | Expected | Pri |
|---|---|---|---|---|
| TC-INS-001 | Full workflow | Request → review → approve → assign → start → work record → complete | Statuses valid, history kept, connection ACTIVE, installation invoice created with stored unit prices | M |
| TC-INS-002 | Completion checks | Complete without config verified / cable length | Refused | M |
| TC-INS-003 | Reassignment | Reassign installer | Old assignment ended, history kept | M |
| TC-INS-004 | Technician scope | Technician lists installations | Only assigned | M |
| TC-CMP-001 | Complaint lifecycle | Create → assign → in progress → resolve (remarks) → close | History complete | M |
| TC-CMP-002 | Resolve without remarks | — | Validation error | M |
| TC-CMP-003 | Reopen rules | Close then reopen | Needs permission and reason | S |
| TC-NET-001 | Incident affected set | Create ZONE incident | Active connections of the zone recorded; counts shown | M |
| TC-NET-002 | Outage notification | Notify | One outbox row per opted-in customer with number; skipped reasons for others | M |
| TC-NET-003 | Restoration | Resolve with notify | Restoration messages queued, no duplicates | M |
| TC-INV-001 | Stock in/out | Stock in 10, out 3 | On hand 7, transactions append-only | M |
| TC-INV-002 | Negative stock | Stock out 20 | `STOCK_INSUFFICIENT` | M |
| TC-INV-003 | Serial uniqueness and holder | Assign same serial to two customers | Second refused | M |
| TC-INV-004 | Low stock | Below threshold | Alert on dashboard | S |
| TC-INV-005 | Equipment history | Assign, return | History rows correct | S |

### 2.6 Communication (WhatsApp)
| ID | Scenario | Steps | Expected | Pri |
|---|---|---|---|---|
| TC-COM-001 | Reminder generation | Invoices due in 3 days / today / 3 days ago | Rows with unique business keys, correct parameters | M |
| TC-COM-002 | No duplicates | Run job twice | No second row for same invoice and rule | M |
| TC-COM-003 | Consent | Opted-out customer | No message created; manual send refused `NO_OPT_IN` | M |
| TC-COM-004 | Offline | Disable network | Messages stay PENDING, no attempts consumed; send after reconnect | M |
| TC-COM-005 | Retry/backoff | Fake adapter returns transient errors | Backoff list used, FAILED after max attempts | M |
| TC-COM-006 | Permanent error | Fake adapter returns invalid number | FAILED immediately with reason | M |
| TC-COM-007 | Stuck SENDING | Kill process mid-send | Row returns to PENDING after threshold | S |
| TC-COM-008 | Token secrecy | Read settings API and logs | Token never returned or logged | M |
| TC-COM-009 | Template status | Use non-approved template | Refused | M |

### 2.7 Backup, restore, license, system, offline
| ID | Scenario | Steps | Expected | Pri |
|---|---|---|---|---|
| TC-BKP-001 | Manual backup | Backup now | File created, encrypted, checksum, history, L1 verified, external copy if drive present | M |
| TC-BKP-002 | Scheduled backup and catch-up | Laptop off at schedule time | Backup runs after start | M |
| TC-BKP-003 | External drive missing | Remove drive | Marked pending, banner, retried when attached | M |
| TC-BKP-004 | Retention | Create many backups | Daily/weekly/monthly kept per policy, last verified and last external never deleted | M |
| TC-BKP-005 | Failure handling | Disk full / DB error | FAILED recorded, notification, previous backups preserved | M |
| TC-BKP-006 | Wrong passphrase / tampered file | Attempt L2 verify | Refused; tamper detected; nothing modified | M |
| TC-BKP-007 | No secrets inside | Decrypt test backup | No DB password, app key, WhatsApp token | M |
| TC-BKP-008 | Restore same laptop | Restore older backup | Safety backup, maintenance, staging, verification, switch, history | M |
| TC-BKP-009 | Restore failure before switch | Corrupt component | Live data untouched, maintenance exited | M |
| TC-BKP-010 | Rollback | After restore | Previous schema/folder restored within window | M |
| TC-BKP-011 | Replacement laptop | Fresh install, first-run restore | Business data and attachments present, license read-only until activation, secrets re-entered | M |
| TC-BKP-012 | Wrong business | Backup of another business | Refused | M |
| TC-BKP-013 | Post-restore protections | Restore older backup with queued messages | Pending messages HELD, sequences prompt, billing catch-up paused until confirmed | M |
| TC-BKP-014 | Reconciliation | Missing attachment after restore | Report lists it; restore completes | M |
| TC-BKP-015 | Financial verification | Restore | Ledger vs balances and invoice totals reconciled | M |
| TC-BKP-016 | Power loss during backup/restore | Kill process | Partial file discarded; maintenance mode on restart with instructions | M |
| TC-BKP-017 | Permission | Cashier calls backup endpoints | 403 | M |
| TC-LIC-001 | Activation | Valid key (fake vendor) | Entitlement stored, state ACTIVE, business ID bound | M |
| TC-LIC-002 | Grace | Offline beyond validation interval | GRACE warning; after grace days EXPIRED_READONLY | M |
| TC-LIC-003 | Read-only | Expire license | Writes blocked with 403; reads, backup, restore work | M |
| TC-LIC-004 | Tampered cache | Edit entitlement | Signature fails; treated as invalid | M |
| TC-LIC-005 | Clock rollback | Move clock back >24 h | Warning; grace not extended | S |
| TC-LIC-006 | Transfer | Retire old deployment | New deployment activates; old gets revoked | S |
| TC-SYS-001 | Health page | Break each check | Each shows warning/critical correctly | M |
| TC-SYS-002 | Service restart | Kill app and MySQL | Services restart; jobs catch up; no data loss | M |
| TC-SYS-003 | Unexpected shutdown | Power off during payment | Committed data intact; no partial records | M |
| TC-SYS-004 | Maintenance mode | Enable | Normal APIs return 503; restore status visible | M |
| TC-OFF-001 | No internet | Disconnect network | All core functions work; WhatsApp/license degrade as designed | M |
| TC-OFF-002 | Browser refresh / laptop restart | Refresh, restart | Session behavior per timeout; data intact | M |
| TC-OFF-003 | App shell offline | Backend stopped | Clear unavailable state, no data in cache or IndexedDB | S |

### 2.8 Multi-user shared-laptop workflow (from the master brief)
| ID | Scenario | Expected |
|---|---|---|
| TC-MU-001 | Admin logs in → logs out → Cashier logs in → sees only permitted modules → direct URL to settings denied → logs out → Technician logs in → sees assigned work only → payment API denied | All steps as stated, no previous user data present in browser state | 

## 3. Acceptance Criteria (release)

| ID | Criterion |
|---|---|
| AC-01 | All Must test cases in §2 pass on a clean Windows test laptop installed with the real installer |
| AC-02 | Role tests pass: cashier and technician cannot reach restricted data by UI or API |
| AC-03 | Billing for 3 consecutive simulated months produces zero unexplained balance differences (reconciliation clean) |
| AC-04 | A full restore to a different laptop is completed and verified within the target time (RTO ≤ 1 h after hardware ready) |
| AC-05 | Billing, reminders and backups run correctly after the laptop was off for a day |
| AC-06 | No High/Critical security or data-integrity defects open |
| AC-07 | Performance targets in §4 met on the recommended hardware |
| AC-08 | Owner completes training tasks (create user, record payment with proof, print receipt, run backup, verify, read health page) without vendor help |
| AC-09 | Documentation delivered: installation guide, user manual, admin manual, recovery procedures |
| AC-10 | License activation, grace and read-only behaviors verified against the (fake or real) vendor service |

## 4. Performance Testing Strategy

### 4.1 Dataset (generated, fake)
10,000 customers; 20,000 connections; 5 years of monthly invoices (≈1.2 million); matching payments, allocations and ledger entries; 100,000 attachment records with small files; 200,000 audit rows; 100,000 outbox rows; 50,000 inventory transactions. A generator tool (outside the product, test-only) fills a copy of the schema.

### 4.2 Scenarios and targets (DOC-03 §5.1)
| Scenario | Target |
|---|---|
| Customer list search/filter, page 1 and deep page | ≤ 1 s (95th percentile) |
| Customer profile open (summary + first tab) | ≤ 1 s |
| Record payment | ≤ 2 s |
| Invoice list with filters | ≤ 1 s |
| Monthly billing run for 10,000 connections | ≤ 5 min |
| Standard report (monthly collections, outstanding) | ≤ 10 s |
| Large export (50,000 rows) | Completes in background, UI stays responsive |
| Application ready after boot | ≤ 90 s |
| Backup of 5 GB | ≤ 15 min; restore ≤ 30 min |
| Memory | App + MySQL fit comfortably in 8 GB machine without swapping during normal use |

### 4.3 Method
Run on the minimum and the recommended hardware. Measure with the query-plan tool and application timing logs. Test with one user plus background jobs (billing, backup, outbox) running together to find contention. Record results and compare releases. Add indexes only when a measured slow query justifies it (DOC-10 §15).

### 4.4 Endurance
Run the scheduler with a simulated clock across 12 months of billing, reminders and backups; verify no growth leaks (sessions, logs, temp files) and retention works.

## 5. Security Testing
See DOC-15 §7. Security cases are tracked in the same sheet with IDs `TC-SEC-nnn` created from that list.

## 6. Traceability Pointers
Each FR group in DOC-03 maps to test areas: AUTH/USR/PROV → TC-AUTH, TC-USR; CUS/CON/PKG/CHG → TC-CUS, TC-CON, TC-PKG, TC-CHG; BIL/PAY/RCP → TC-BIL, TC-PAY, TC-RCP; ATT → TC-ATT; INS/CMP/NET/INV → TC-INS, TC-CMP, TC-NET, TC-INV; COM → TC-COM; BKP → TC-BKP; LIC → TC-LIC; SYS/offline → TC-SYS, TC-OFF; role workflow → TC-MU. The full matrix is maintained in DOC-19 §5.