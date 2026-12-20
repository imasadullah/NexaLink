# 19 — Decision Log, Errata, Open Questions, Risk Register and Traceability

| Field | Value |
|---|---|
| Document ID | DOC-19 |
| Version | 0.7 (Draft) |
| Date | 2026-12-20 |
| Covers original deliverables | #63 Risk Register, #64 Open Questions and Decision Log, #65 Requirements Traceability Matrix (summary) |
| Authority | **This document overrides older statements in DOC-01 – DOC-08 and CR-001 where they conflict** (see §2). Keep updating it whenever a decision changes. |

---

## 1. Document Index

| ID | File | Subject |
|---|---|---|
| DOC-01 | 01-project-charter.md | Vision, scope, decisions, defaults |
| DOC-02 | 02-business-requirements-document.md | Business rules |
| DOC-03 | 03-software-requirements-specification.md | Functional and non-functional requirements |
| DOC-04 | 04-system-architecture-document.md | Architecture |
| DOC-05 | 05-single-laptop-deployment-architecture.md | Deployment |
| DOC-06 | 06-user-and-role-management-specification.md | Users, roles, sessions |
| DOC-07 | 07-database-design-plan.md | Database plan |
| DOC-08 | 08-backup-and-restore-architecture.md | Backup and restore |
| CR-001 | CR-001_Attachments_and_Payment_Receipts.md | Attachments, proof, receipts |
| DOC-09 | 09-reference-data-validation-and-status-models.md | Validation, enums, defaults, seeds |
| DOC-10 | 10-data-dictionary-and-erd.md | Tables and columns |
| DOC-11 | 11-api-specification.md | API |
| DOC-12 | 12-role-permission-matrix.md | Permissions |
| DOC-13 | 13-backend-implementation-guide.md | Backend structure and algorithms |
| DOC-14 | 14-frontend-and-ux-specification.md | Frontend and UX |
| DOC-15 | 15-security-and-data-protection.md | Security, data protection |
| DOC-16 | 16-licensing-and-integration-specification.md | Licensing, WhatsApp, integrations |
| DOC-17 | 17-test-strategy-and-test-catalogue.md | Tests and acceptance |
| DOC-18 | 18-development-task-backlog.md | Tasks |
| DOC-19 | this file | Errata, decisions, risks |

**Precedence when documents disagree:** DOC-19 errata > DOC-09/10/11/12/13 (newest detail) > DOC-01–08 > CR-001 > playbook text. When in doubt, the AI must stop and ask.

## 2. Errata and Amendments to Earlier Documents

| ID | Document and section | Change |
|---|---|---|
| E-01 | DOC-07 §3.6 (`billing_run`), §5 (constraints) | `billing_run` has **no unique key on period**. Duplicate-invoice protection is the unique `recurring_key` on `invoice` (DOC-10 §8). Job-level uniqueness is in `scheduled_job_run` |
| E-02 | DOC-07 §3.6 (`customer_balance`) | Single column `net_balance` (positive = customer owes, negative = credit) instead of separate balance and credit columns |
| E-03 | DOC-06 §5.2 permission catalogue | Add `customer.import`, `approval.decide`, `payment.reverse.request`, `payment.refund.request`, `invoice.cancel.request` (see DOC-12) |
| E-04 | DOC-06 §5.3 / §8.5 | The cashier's "request only" for reversals/refunds is implemented with the `.request` permissions. Direct permissions execute immediately unless `payments.maker_checker_enabled` forces approval for everyone |
| E-05 | DOC-07 §3.6 (`receipt`) | Add `snapshot_json` and `balance_after`. Receipt reprints render from the snapshot only |
| E-06 | DOC-07 §3.1 | Add table `idempotency_key`. `number_sequence` columns per DOC-10 §3 |
| E-07 | CR-001 §10 / DOC-07 §3.11 | `attachment_category` uses `purge_delay_days` (default 35 days, must exceed the daily backup retention of 30 days) instead of a generic retention field. Allowed `entity_type` list per DOC-10 §13 **plus `PAYMENT_DRAFT`** (temporary link for proofs uploaded before the payment exists; replaced by `PAYMENT` on creation; unlinked drafts purged after 24 hours) |
| E-08 | DOC-03 FR-BIL-004 | Catch-up is bounded by `billing.max_catchup_periods` (default 3). Older gaps require a manual run |
| E-09 | DOC-04 §6.1 | The final duplicate guard is the unique `recurring_key`, not a literal (connection, period) unique pair. A daily SWEEP job covers connections activated after the main run |
| E-10 | DOC-11 | `/auth/session` does not extend the idle timer |
| E-11 | DOC-08 §5 step 4 and CR-001 | Voided/deleted attachments stay on disk for at least the attachment purge delay, which must be longer than the daily backup retention so that every retained backup is consistent with its files |
| E-12 | DOC-03 FR-RCP-006 | Receipt via WhatsApp is optional/later (Could). Delivery/read status is not available in v1 (no webhook) |
| E-13 | DOC-01 §11 Q-02 | Default billing model is accepted: one invoice per connection, calendar-month period, billing day 1, due 9 days later |
| E-14 | DOC-05 / DOC-16 | Provisional license period before activation: 14 days [DEFAULT, Q-L1] |
| E-15 | DOC-18 T-005–T-009 acceptance and dependency rows | Resequence auth acceptance: T-005 requires TC-AUTH-001–007 and TC-AUTH-009; TC-AUTH-008 (logout state clearing and Back navigation) belongs to T-009; TC-AUTH-010 (reauth enforcement) belongs to T-006. T-007 wires audit events for login success/failure/lockout, logout, and password change into AuthService. T-010 Owner unlock clears `failed_attempts`, `locked_until`, and `consecutive_lockouts`. |
| E-16 | DOC-09 §7.2–7.5; DOC-18 T-008, T-013, T-020, T-041 | T-013 owns Flyway migrations/seeds for `payment_method` (§7.2) and charge types (§7.3); T-020 owns the `attachment_category` table/seeds (§7.5); T-041 owns the `complaint_category` table/seeds (§7.4). Units PIECE, METER, VISIT and item categories are fixed code enums. Reference seeds use Flyway, not bootstrap, so replacement-laptop restores retain them. T-008 seeds only existing tables: all number sequences (§4), all default settings (§5) in their existing settings tables, business timezone/currency/deployment ID/initialized time, and business, Owner, recovery code and audit. Seeds are idempotent and never overwrite existing rows. |
| E-17 | DOC-18 T-008; bootstrap command startup | Acceptance tested the bootstrap service but not command-mode application startup, so web-only beans requiring `RequestMappingHandlerMapping` prevented the no-web command context from starting. Load web controllers, filters, interceptors, exception advice, security headers, loopback Host validation and endpoint declaration scan only in servlet web applications. Preserve the endpoint scan's startup failure for undeclared endpoints in web mode; T-008 acceptance includes starting in command mode without a web server or scheduled jobs. |
| E-18 | DOC-15 §4.3; DOC-18 T-009 | Add the CSP policy in D-043 to allow Angular runtime styles. T-009 acceptance includes checking a real browser with the console open and seeing no CSP errors. Any CSP change must be checked in a browser. |
| E-20 | DOC-18 T-010; DOC-16 | Recovery-code password reset is NOT part of T-010; it becomes task T-010b. Vendor token and local reset command move to the licensing phase. |
| E-21 | DOC-12 §1.1; V002 seeded role permissions | DOC-12 matrix omitted `connection.package_change` for ISP Owner and Manager; seeded data (V002) is correct; DOC-12 corrected. |
| Deferred-fix note | AI_STATE.md §10 | E-18/E-19 are reserved for the auth fixes in AI_STATE section 10 and are not done yet. |

## 3. Decision Log (additions to DOC-01 §10 and DOC-04 §11)

| ID | Decision | Status |
|---|---|---|
| D-026 | `recurring_key` unique column guards duplicate recurring invoices; nulled when cancelled | Proposed |
| D-027 | Single signed `net_balance` per customer, ledger is authoritative, cache reconciled daily | Proposed |
| D-028 | Billing uses monthly main run plus daily sweep for current-period stragglers; proration only on first activation/reactivation within a period | Proposed |
| D-029 | Maker-checker via `.request` permissions and `approval.decide` | Proposed |
| D-030 | Receipts render from an immutable snapshot | Proposed |
| D-031 | `PAYMENT_DRAFT` temporary attachment link for proofs uploaded before payment confirmation | Proposed |
| D-032 | License provisional period 14 days; read-only mode definition per DOC-16 §6 | Proposed |
| D-033 | After restore: hold queued messages, prompt sequence adjustment, pause billing catch-up until confirmed | Proposed |
| D-034 | No inbound webhooks. WhatsApp status limited to ACCEPTED/FAILED in v1 | Proposed |
| D-035 | Frontend never uses Bootstrap JavaScript. Own components for modal, dropdown, tabs, toast | Proposed (extends D-020) |
| D-036 | Tests run against a real MySQL instance, not an in-memory substitute | Proposed |
| D-037 | Backup v1 is a full encrypted archive. Incremental attachment repository planned when size demands (D-019) | Proposed |
| D-038 | Reminders are sent per invoice (not consolidated per customer) in v1 | Proposed |
| D-039 | Messaging after the app was offline: reminders still sent late, once, never duplicated | Proposed |
| D-040 | Platform: Windows 10/11 primary; Linux later | Proposed (D-015) |
| D-041 | Pin runtime, build-tool, framework, and direct dependency versions using exact manifests and committed lockfiles/wrapper configuration. Select versions from official sources at task start; upgrade pins as an explicit reviewed change and rerun builds/tests. Do not use floating `latest` versions in project configuration. | Accepted (T-001) |
| D-042 | Lockout uses `security.lockout_max_attempts` (default 5) and `security.lockout_minutes` (default 15) from DOC-09 §5. The first lock lasts the configured base duration; each further consecutive lockout doubles it, capped at 240 minutes. Consecutive lockouts reset after successful login or Owner unlock. Owner unlock also clears failed attempts and the active lock timestamp. | Accepted (T-005) |
| D-043 | Use `default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob:; font-src 'self' data:; object-src 'none'; base-uri 'self'; frame-ancestors 'none'; form-action 'self'`. The style allowance permits Angular-generated component `<style>` elements and style attributes; script execution remains self-only with no `unsafe-inline` or `unsafe-eval`. Keep all app resources local and check every CSP change in a real browser with the console open. | Accepted (T-009) |
| D-044 | The locked-account response is distinguishable from a wrong password; accepted risk for v1 (single-laptop, localhost only). | Accepted |
| D-045 | Lockout can be used as denial of service against a user and can reach 240 minutes; accepted risk, recorded for review. | Accepted |
| D-046 | Production uses two MySQL accounts, provisioned by installer T-038: (1) a migration account with DDL rights, used only by Flyway at startup and upgrade; (2) a runtime application account with SELECT/INSERT/UPDATE/DELETE only on mutable tables, and only SELECT/INSERT on `audit_log` and `login_history`. No schema-wide write grants (DOC-13 §3.4). A versioned repository file lists grants in one section per migration; an installer test reads and checks effective privileges. Any audit purge uses a separate maintenance account. Development and tests keep one account, and test audit-row deletes remain until T-038. | Accepted |
| D-047 | Anyone at the login page can lock out the only Owner for up to 240 minutes. The recovery-code reset in T-010b clears the lock. | Accepted |
| D-048 | The locked-account response reveals that the account is locked. | Accepted |

## 4. Open Questions (status)

| ID | Question | Status / default in use |
|---|---|---|
| Q-01 | Client laptop OS | Default Windows 10/11 |
| Q-02 | Billing model and cycle | Default applied (E-13). Needs client confirmation |
| Q-03 | Methods requiring proof | Default: all non-cash |
| Q-04 | Verification workflow | Not in v1 (fields reserved) |
| Q-05 | Suspension is status only | Default yes |
| Q-06 | WhatsApp account and delivery status | Account needed from client; status limited to accepted/failed |
| Q-07 | Language | English UI, Unicode Urdu in messages/receipts |
| Q-08 | External USB drive and backup time | Default required, 21:00 |
| Q-09 | Customer count | Default 2,000 now, design for 10,000 |
| Q-10 | Licensing server is a separate project | Default yes |
| Q-11 | MySQL packaging and legal review | Default: installer fetches official MySQL |
| Q-12 | Tax | Optional rate, off by default |
| Q-13 | Receipt format | A4 + 80 mm thermal |
| Q-14 | Late fees | Off by default |
| Q-15 | Who enters technician data | Office user |
| Q-L1 | Provisional license period | 14 days |
| Q-ATT-01..08 | CR-001 questions | Defaults in CR-001 §17 apply |
| Q-16 | Do the Manager and Support roles see identity documents and the audit log? | Default: Manager sees identity documents, not audit; Support does not |
| Q-17 | Can the Cashier create refunds directly? | Default no, request only |
| Q-18 | Should reminders consolidate multiple invoices per customer? | Default no (per invoice) |

Answer these with the client before the related task starts. Change defaults here and in DOC-09 §5 if the answer differs.

## 5. Requirements Traceability (summary)

| Requirement group (DOC-03) | Detail docs | Tasks (DOC-18) | Tests (DOC-17) |
|---|---|---|---|
| AUTH, PROV, USR (§3.1–3.3) | DOC-06, DOC-11 §3–4.1, DOC-12, DOC-13 §3.1–3.2, §4.17–4.18, DOC-15 | T-004 – T-011 | TC-AUTH, TC-USR, TC-MU |
| CUS, CON (§3.4–3.5) | DOC-09 §2–3, DOC-10 §5, DOC-11 §4.3 | T-016 – T-019, T-029 | TC-CUS, TC-CON |
| EMP, PKG, CHG (§3.6–3.8) | DOC-10 §4, §6, DOC-11 §4.4 | T-013 – T-015 | TC-PKG, TC-CHG |
| INS (§3.9) | DOC-10 §7, DOC-13 §4.8 | T-039, T-040 | TC-INS |
| BIL (§3.10) | DOC-13 §4.7–4.11, DOC-10 §8 | T-022, T-023, T-027, T-028 | TC-BIL |
| PAY, RCP, ATT-PAY (§3.11–3.12) | DOC-13 §4.2–4.6, §4.12, CR-001 | T-024 – T-026, T-028 | TC-PAY, TC-RCP |
| ATT (§3.13) | CR-001, DOC-13 §4.16 | T-020, T-021 | TC-ATT |
| CMP (§3.14) | DOC-09 §3.9, DOC-10 §9 | T-041 | TC-CMP |
| COM (§3.15) | DOC-16 Part B, DOC-13 §4.12a–4.14 | T-047 – T-049 | TC-COM |
| NET (§3.16) | DOC-10 §11, DOC-13 §4.14 | T-042, T-043, T-049 | TC-NET |
| INV (§3.17) | DOC-10 §12 | T-044, T-045 | TC-INV |
| RPT, DSH (§3.18–3.19) | DOC-11 §4.13, DOC-12 §2–3 | T-030, T-031, T-046, T-050 | TC-PAY-019 and report cases in UAT |
| SET, AUD, SYS (§3.20, 3.23) | DOC-05 §9, DOC-13 §4.20 | T-007, T-012, T-027 | TC-SYS |
| BKP (§3.21) | DOC-08 | T-032 – T-036 | TC-BKP |
| LIC (§3.22) | DOC-16 Part A | T-037 | TC-LIC |
| NFR (§5) | DOC-17 §4, DOC-15 | T-051 – T-053 | Performance and security suites |

## 6. Risk Register

Likelihood and impact: 1 low – 3 high. Score = L × I. Owner = who watches the risk.

| ID | Risk | L | I | Score | Mitigation | Owner |
|---|---|---|---|---|---|---|
| R-01 | Laptop failure loses data | 2 | 3 | 6 | Encrypted external backups, drills, DOC-08 | Owner/Vendor |
| R-02 | Lost Recovery Kit | 2 | 3 | 6 | Setup verification, two copies, optional escrow | Owner |
| R-03 | Financial calculation or balance errors | 2 | 3 | 6 | DOC-13 algorithms, tests first, reconciliation, ledger authority | Developer |
| R-04 | Shared-laptop data exposure | 3 | 2 | 6 | Individual logins, session clearing, permission tests | Developer |
| R-05 | License bypass | 3 | 2 | 6 | Layered strategy, contract | Vendor |
| R-06 | WhatsApp policy, cost or approval issues | 2 | 2 | 4 | Official API, templates, consent, queue | Vendor/Client |
| R-07 | Disk fills up | 2 | 2 | 4 | Limits, guards, alerts | Owner |
| R-08 | Support burden on varied laptops | 3 | 2 | 6 | Supported OS/hardware list, installer, health page | Vendor |
| R-09 | AI-generated code drifts from the design | 3 | 3 | 9 | Brief, state file, small tasks, tests, review prompt, human review | Developer |
| R-10 | MySQL redistribution licensing | 1 | 2 | 2 | Installer fetches official MySQL, legal check | Vendor |
| R-11 | Free model limits interrupt work and lose context | 3 | 2 | 6 | State file, checkpoints, handoff prompts, git commits | Developer |
| R-12 | Restore reuses receipt numbers or resends messages | 2 | 2 | 4 | DOC-08 §10 protections | Developer |
| R-13 | Scheduler misses runs because the laptop sleeps | 3 | 2 | 6 | Power plan, catch-up, health warning | Vendor/Owner |
| R-14 | Single maintainer (bus factor) and documentation drift | 2 | 2 | 4 | Docs as source of truth, DOC-19 maintenance | Vendor |
| R-15 | Scope creep (router integration, portal) | 3 | 2 | 6 | Change requests only, DOC-01 §4.2 | Vendor |
| R-16 | Data migration from paper/spreadsheets is poor quality | 3 | 2 | 6 | Import tool with validation, pilot period | Client |
| R-17 | Staff resist or misuse system (shared passwords) | 3 | 2 | 6 | Training, individual logins, audit, idle timeout | Owner |
| R-18 | Legal/tax record requirements unmet | 2 | 3 | 6 | Retention policy, local advice, change requests | Client |
| R-19 | Windows updates or restarts interrupt services | 2 | 1 | 2 | Active hours, auto-restart services, catch-up | Vendor |
| R-20 | Performance degrades with years of data | 2 | 2 | 4 | Indexes, paging, tests at 10k customers, archival option | Developer |
| R-21 | Until T-038, the application account can alter `audit_log` | 2 | 3 | 6 | T-038 provisions separate migration and runtime accounts; runtime audit privileges become SELECT/INSERT only, with effective-privilege installer test. Audit purge uses a separate maintenance account. | Developer |

## 7. Maintenance of This File
After each task or discussion: add decisions (D-xxx), record deviations as errata (E-xxx) once approved, update question statuses, and update `AI_STATE.md` §6–7. Never silently change an earlier document; add an erratum instead.

## 8. Change Log
| Version | Date | Change |
|---|---|---|
| 0.1 | 2026-11-18 | Documents 09–19 added. Errata E-01 – E-14 recorded |
| 0.2 | 2026-11-29 | Added auth acceptance resequencing E-15 and lockout escalation decision D-042 |
| 0.3 | 2026-11-29 | Added T-008 reference-data ownership erratum E-16 |
| 0.4 | 2026-11-30 | Added T-008 command-mode startup erratum E-17 |
| 0.5 | 2026-12-07 | Added E-21 for the DOC-12 `connection.package_change` matrix mapping |
| 0.6 | 2026-12-14 | Added proposed D-046 and audit alteration risk R-21 |
| 0.7 | 2026-12-20 | Accepted D-046; recorded Owner lockout and locked-account disclosure risks (D-047–D-048) |
