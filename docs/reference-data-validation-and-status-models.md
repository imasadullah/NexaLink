# 09 — Reference Data, Validation Rules and Status Models

| Field | Value |
|---|---|
| Document ID | DOC-09 |
| Version | 0.1 (Draft) |
| Date | 2026-11-18 |
| Covers original deliverables | #6 Business Rules and Validation Rules (field-level part), seed/reference data, default settings |
| Related | DOC-02 (business rules), DOC-03 (requirements), DOC-10 (data dictionary), DOC-13 (algorithms) |
| Use | Single source for field validation, enum values, status transitions, number formats, default settings and seed data. Backend validation, database constraints, frontend validators and tests must all match it. |

Defaults marked **[DEFAULT]** are configurable unless stated otherwise.

---

## 1. Common Validation Rules

| Rule | Detail |
|---|---|
| Text input | Trimmed. Repeated inner spaces collapsed for names. Unicode allowed (Urdu and English). Control characters rejected. Maximum lengths as in DOC-10 |
| Required vs optional | As defined per field below. Empty optional strings are stored as null |
| Search input | Max 100 characters. Treated as data, never as query syntax |
| IDs in URLs | Public UUIDs only. Invalid format returns validation error, unknown ID returns not found |
| Dates | ISO 8601. Business dates (`DATE`) are in the business time zone. Timestamps are UTC |
| Pagination | `page` ≥ 0, `size` 1–100 (default 20) |
| Reason text | Required for reversal, cancellation, void, refund, override, reopen, suspend, terminate: 5–500 characters |
| Idempotency key | UUID, required on payment, refund and reversal creation |

## 2. Field Validation Rules

### 2.1 People and contact
| Field | Rule |
|---|---|
| Customer / employee name | 2–150 chars, at least one letter |
| Father/husband name | 2–150 chars, optional |
| CNIC | Optional. Digits only after removing dashes and spaces. Exactly 13 digits. Stored without dashes. Displayed as `12345-1234567-1`. Duplicate CNIC raises a **warning**, not an error |
| Mobile number (Pakistan) | Accepts `03XXXXXXXXX`, `+923XXXXXXXXX`, `923XXXXXXXXX`, `00923XXXXXXXXX`, spaces/dashes ignored. Stored normalized as `+923XXXXXXXXX` (`+92` then `3` then 9 digits) |
| Alternate contact | Mobile as above, or landline/other: optional `+`, then 7–15 digits |
| WhatsApp number | Normalized E.164: Pakistani mobile as above, or international `+` followed by 8–15 digits. UI offers "same as contact number" |
| Contact number | Required for customers (mobile format) |
| Email | Optional, standard syntax, ≤ 150 chars, stored lower case |
| Address line | 3–300 chars |
| City, area | 2–100 chars |
| Remarks | ≤ 1000 chars |
| Registration date | Required, not in the future |
| Joining date | Required for employees, not more than 1 day in the future |

### 2.2 Accounts
| Field | Rule |
|---|---|
| Username | 3–32 chars, starts with a letter, then letters, digits, dot, underscore. Case-insensitive unique. Stored as given and as lower case |
| Password | 8–128 chars (minimum configurable 8–64). Must not equal or contain the username. Must not be in the shipped common-password list. Must not match the last 3 passwords |
| Full name | 2–100 chars |

### 2.3 Money and quantities
| Field | Rule |
|---|---|
| Price, rate | ≥ 0, max 99,999,999.99, 2 decimals |
| Payment, refund, credit note, charge total | > 0, max 99,999,999.99, 2 decimals |
| Quantity (pieces) | > 0, integer unless item allows decimals |
| Quantity (meters) | 0.01–10,000.00, 2 decimals |
| Speed | Integer Mbps 1–100000 |
| Tax percentage | 0.00–100.00, 2 decimals |
| Late fee value | ≥ 0 |
| Payment date/time | Not later than now + 5 minutes. Backdating up to 7 days **[DEFAULT]** (`payments.max_backdate_days`) |
| Currency | PKR for the whole installation in v1 |

### 2.4 Payment details
| Field | Rule |
|---|---|
| Transaction reference | 4–64 chars: letters, digits, `-`, `_`, `/`, `.`. Trimmed. Normalized to upper case for duplicate detection. Required when the method requires reference |
| Sender name | Optional, ≤ 100 chars |
| Sender account | Optional. Store only the last 4 digits (UI explains). ≤ 20 chars including mask |
| Allocation | Each amount > 0. Sum ≤ payment amount. Each amount ≤ the invoice's outstanding balance. Only invoices of the same customer, status ISSUED or PARTIALLY_PAID |
| Proof | Required when method requires proof, unless override (permission + reason) |

### 2.5 Operations
| Field | Rule |
|---|---|
| Serial number | 3–64 chars, letters, digits, `-_./`, normalized upper case, unique per item |
| Cable length | 0.01–10,000.00 m |
| Zone name | 2–100 chars, unique (case-insensitive) |
| Package name | 2–100 chars, unique |
| Incident expected restoration | Not before start time |
| Complaint subject | 3–200 chars. Description ≤ 2000 |
| Template body | ≤ 1024 chars (WhatsApp limit) |
| Stock quantity | Stock-out cannot exceed stock on hand unless `inventory.allow_negative` is on |

### 2.6 Files (CR-001 §8)
| Rule | Value |
|---|---|
| Allowed types | JPEG, PNG, WebP, PDF (content verified). HEIC pending Q-ATT-02 |
| Max size | Payment/refund proof 5 MB. Others 10 MB (configurable per category) |
| Files per record | 10 per category (configurable) |
| Filename | Sanitized for display, max 255. Stored name is system-generated |

## 3. Enumerations and Status Models

Values are stored as upper-case strings. Transitions not listed are forbidden and rejected by the backend.

### 3.1 Customer
| Status | Meaning |
|---|---|
| ACTIVE | Normal |
| INACTIVE | Temporarily not in use. Can be reactivated |
| ARCHIVED | Hidden from normal lists. History kept. Requires no active connections and zero balance (or explicit Owner confirmation) |

Types: RESIDENTIAL, COMMERCIAL. Transitions: ACTIVE ⇄ INACTIVE; INACTIVE → ARCHIVED; ARCHIVED → INACTIVE.

### 3.2 Connection
| From | To | Notes |
|---|---|---|
| (new) | PENDING | Created, awaiting installation/activation |
| PENDING | ACTIVE | Activation date required (installation completion, or manual `connection.update` with reason) |
| ACTIVE | SUSPENDED | Reason required. Not billed from the next billing evaluation **[DEFAULT]** |
| SUSPENDED | ACTIVE | Reactivation date recorded |
| ACTIVE / SUSPENDED | DISCONNECTED | Service ended, may return |
| DISCONNECTED | ACTIVE | Reconnection (new activation date) |
| any except TERMINATED | TERMINATED | Final. Reason required. Outstanding balance remains collectible |
| PENDING | TERMINATED | Cancelled before installation |

### 3.3 Installation
REQUESTED → UNDER_REVIEW → APPROVED → ASSIGNED → IN_PROGRESS → COMPLETED. CANCELLED allowed from any non-completed state with reason. ASSIGNED may return to APPROVED if all assignments are removed. COMPLETED is final. Completion requires: configuration verified, cable length recorded, at least one assigned installer.

### 3.4 Invoice
| Status | Meaning |
|---|---|
| ISSUED | Created, no payment or credit yet |
| PARTIALLY_PAID | Paid + credited > 0 and outstanding > 0 |
| PAID | Outstanding ≤ 0 |
| CANCELLED | Cancelled by reversal. Number retained. Only possible when no active payment allocations exist |

OVERDUE is **derived** (not stored): due date earlier than today, outstanding > 0, status not CANCELLED. Outstanding = total − paid − credited.

### 3.5 Payment
CONFIRMED → REVERSED (final). Payments are created CONFIRMED. A PENDING_VERIFICATION state is reserved for the future verification workflow and not used now.

### 3.6 Refund
PENDING_APPROVAL → COMPLETED or REJECTED. (Direct creation by a holder of `payment.refund` goes straight to COMPLETED.)

### 3.7 Credit note and receipt
Credit note: ISSUED (final; undone only by a compensating document). Receipt: ISSUED → VOID (when payment is reversed).

### 3.8 Approval request
PENDING → APPROVED | REJECTED | CANCELLED. Approver must differ from requester.

### 3.9 Complaint
OPEN → ASSIGNED → IN_PROGRESS → RESOLVED → CLOSED. Also IN_PROGRESS ⇄ ON_HOLD; any open state → CANCELLED (reason). RESOLVED → IN_PROGRESS (reopen before close). CLOSED → IN_PROGRESS only with `complaint.reopen` and reason. Resolution remarks required for RESOLVED. Priority: LOW, NORMAL, HIGH, URGENT. Reported via: PHONE, WALK_IN, WHATSAPP, OTHER.

### 3.10 Incident
OPEN → IN_PROGRESS → RESOLVED. CANCELLED from OPEN or IN_PROGRESS (reason). Scope type: ALL, ZONE, AREA, SELECTED. Resolution requires actual restoration time and remarks.

### 3.11 Notification (outbox)
| Status | Meaning |
|---|---|
| PENDING | Waiting to send (or waiting for scheduled/retry time) |
| SENDING | Claimed by the worker |
| ACCEPTED | Accepted by the WhatsApp API (not necessarily delivered) |
| FAILED | Permanent failure or retries exhausted. Manual retry allowed |
| CANCELLED | Cancelled by a user |
| HELD | Held for review (after restore, or opt-out change). Not sent until released |

Transitions: PENDING → SENDING → ACCEPTED | PENDING (retry) | FAILED. FAILED → PENDING (manual retry). PENDING/HELD → CANCELLED. HELD → PENDING (release).

### 3.12 Backup and restore
Backup: RUNNING → COMPLETED | FAILED. Verification: UNVERIFIED, L1_VERIFIED, L2_VERIFIED, L3_DRILLED, FAILED. Restore: STARTED → VALIDATING → STAGING → VERIFYING → SWITCHED → COMPLETED, or FAILED / ROLLED_BACK.

### 3.13 Other enumerations
| Domain | Values |
|---|---|
| Equipment unit | IN_STOCK, ASSIGNED, DAMAGED, RETURNED, RETIRED |
| Inventory transaction type | STOCK_IN, STOCK_OUT, ADJUSTMENT, ASSIGNMENT, RETURN, DAMAGED |
| Item category | ROUTER, MODEM, CABLE, CONNECTOR, ADAPTER, SWITCH, OTHER |
| Attachment status | ACTIVE, VOIDED, DELETED_PENDING_PURGE |
| Ledger entry type | INVOICE, PAYMENT, CREDIT_NOTE, REFUND, PAYMENT_REVERSAL, INVOICE_CANCELLATION, ADJUSTMENT, LATE_FEE |
| Invoice line type | PACKAGE, SERVICE, CHARGE, PRORATION, LATE_FEE, ADJUSTMENT |
| Charge pricing method | FIXED, PER_METER, PER_PIECE, PER_VISIT, CUSTOM |
| User status | PENDING_FIRST_LOGIN, ACTIVE, INACTIVE (locked is derived from `locked_until`) |
| Session end reason | LOGOUT, TIMEOUT, ABSOLUTE_TIMEOUT, SUPERSEDED, FORCED, DEACTIVATED, PASSWORD_CHANGED, RESTORE |
| License state | PROVISIONAL, ACTIVE, GRACE, EXPIRED_READONLY, SUSPENDED_READONLY, REVOKED_READONLY, UNLICENSED_READONLY |
| Consent source | REGISTRATION_FORM, VERBAL, WHATSAPP, IMPORT, OTHER |

## 4. Numbering Formats **[DEFAULT]**

Numbers come from `number_sequence`. Prefix and padding are configurable. Never reused. No yearly reset by default.

| Entity | Format | Example |
|---|---|---|
| Customer | `CUS-` + 6 digits | CUS-000001 |
| Connection | `CON-` + 6 digits | CON-000001 |
| Employee | `EMP-` + 4 digits | EMP-0001 |
| Invoice | `INV-` + 7 digits | INV-0000001 |
| Receipt | `RCT-` + 7 digits | RCT-0000001 |
| Credit note | `CRN-` + 6 digits | CRN-000001 |
| Refund | `RFD-` + 6 digits | RFD-000001 |
| Installation | `INS-` + 6 digits | INS-000001 |
| Complaint | `CMP-` + 6 digits | CMP-000001 |
| Incident | `INC-` + 6 digits | INC-000001 |
| Inventory item | `ITM-` + 5 digits | ITM-00001 |

Invoice and receipt numbers are gapless for issued documents (allocated inside the same transaction).

## 5. Default Settings

| Key | Default | Range / notes |
|---|---|---|
| `business.timezone` | Asia/Karachi | IANA zone |
| `business.currency` | PKR | fixed in v1 |
| `billing.day_of_month` | 1 | 1–28 |
| `billing.due_offset_days` | 9 | 0–60 |
| `billing.prorate_first_period` | true | |
| `billing.package_change_mode` | NEXT_PERIOD | NEXT_PERIOD or PRORATE |
| `billing.suspended_billing` | NOT_BILLED | NOT_BILLED or BILLED |
| `billing.prices_include_tax` | false | |
| `billing.late_fee_enabled` | false | |
| `billing.late_fee_type` / `late_fee_value` / `late_fee_grace_days` | FIXED / 0 / 0 | FIXED or PERCENT |
| `billing.auto_apply_credit` | true | |
| `billing.max_catchup_periods` | 3 | 1–12; beyond this needs manual run |
| `payments.max_backdate_days` | 7 | 0–60 |
| `payments.maker_checker_enabled` | false | applies to reversal/refund/invoice cancel |
| `receipt.format` | A4 | A4, THERMAL_80, THERMAL_58 |
| `receipt.language` | EN | EN, UR, EN_UR |
| `session.idle_timeout_minutes` | 10 | 5–60 |
| `session.absolute_timeout_hours` | 12 | 1–24 |
| `session.reauth_window_minutes` | 5 | 1–15 |
| `security.password_min_length` | 8 | 8–64 |
| `security.password_history_count` | 3 | 0–10 |
| `security.lockout_max_attempts` | 5 | 3–10 |
| `security.lockout_minutes` | 15 | 5–120 |
| `attachments.max_size_mb_proof` | 5 | 1–20 |
| `attachments.max_size_mb_default` | 10 | 1–50 |
| `attachments.max_files_per_record` | 10 | 1–30 |
| `attachments.purge_delay_days` | 35 | must exceed the daily-backup retention window (30) |
| `attachments.strip_gps_exif` | true (customer-related), false (technician site photos) | |
| `communication.reminder_send_time` | 09:00 | |
| `communication.retry_max_attempts` | 5 | |
| `communication.retry_backoff_minutes` | 5,15,60,360,1440 | |
| `communication.stuck_sending_minutes` | 10 | |
| `inventory.allow_negative` | false | |
| `backup.daily_time` | 21:00 | |
| `backup.retention_daily_days` / `weekly_weeks` / `monthly_months` | 30 / 4 / 12 | |
| `backup.external_warn_days` / `external_critical_days` | 7 / 30 | |
| `license.grace_days` | 14 | 7–30 (vendor-signed value wins) |
| `system.disk_warn_percent` / `disk_critical_percent` | 15 / 5 | |
| `audit.notification_log_retention_months` | 24 | |
| `idempotency.retention_days` | 7 | |
| `ui.default_page_size` | 20 | 10–100 |

## 6. Calculation Rules (algorithms in DOC-13)

| Rule | Definition |
|---|---|
| Rounding | Half-up to 2 decimals, applied per invoice line |
| Tax | Line tax = round(line net × tax percent / 100). Prices are tax-exclusive by default |
| Proration | `line = round(price × billable_days / days_in_period)`; billable_days counts from the billable-from date to period end inclusive |
| Due date | Invoice date + `billing.due_offset_days` |
| Outstanding | total − paid − credited |
| Customer net balance | Sum of ledger debits − credits. Positive = customer owes. Negative = customer credit |
| Overdue | Due date < today (business time zone) and outstanding > 0 |
| Allocation order | Oldest due date first, then oldest invoice number |
| Reminders | Trigger date = due date + offset (−3, 0, +3) |

## 7. Seed / Reference Data

### 7.1 Roles
ISP Owner, Manager, Installation Technician, Network Technician, Customer Support, Cashier / Accountant (system roles, DOC-12).

### 7.2 Payment methods
| Name | Requires reference | Requires proof |
|---|---|---|
| Cash | no | no |
| Bank Transfer | yes | yes |
| Mobile Wallet | yes | yes |
| Other | yes | no |

### 7.3 Charge types (editable)
Installation Fee (FIXED), Cable Charges (PER_METER, unit meter), Modem / Router Charges (PER_PIECE), Router Configuration Fee (FIXED), Connector Charges (PER_PIECE), Additional Equipment (CUSTOM), Other Service Charges (CUSTOM). Rates are zero until the business sets them.

### 7.4 Complaint categories
No Internet, Slow Internet, Router Problem, Cable Problem, Frequent Disconnection, Package Change, Payment Issue, Other.

### 7.5 Attachment categories
| Code | Name | Allowed types | Max size | Sensitive | Financial (void only) |
|---|---|---|---|---|---|
| PAYMENT_PROOF | Payment Proof | image, pdf | 5 MB | no | yes |
| REFUND_PROOF | Refund Proof | image, pdf | 5 MB | no | yes |
| CREDIT_NOTE_DOC | Credit Note Document | image, pdf | 10 MB | no | yes |
| IDENTITY_DOC | Identity Document | image, pdf | 10 MB | yes | no |
| AGREEMENT | Signed Agreement / Form | image, pdf | 10 MB | no | no |
| INSTALLATION_PHOTO | Installation Photo | image | 10 MB | no | no |
| COMPLETION_FORM | Completion Form | image, pdf | 10 MB | no | no |
| COMPLAINT_EVIDENCE | Complaint Evidence | image, pdf | 10 MB | no | no |
| INCIDENT_PHOTO | Incident Photo | image | 10 MB | no | no |
| PURCHASE_BILL | Purchase Bill | image, pdf | 10 MB | no | yes |
| EQUIPMENT_PHOTO | Equipment Photo | image | 10 MB | no | no |
| EXPENSE_RECEIPT | Expense Receipt | image, pdf | 10 MB | no | yes |
| EMPLOYEE_DOC | Employee Document | image, pdf | 10 MB | yes | no |
| SALARY_SLIP | Salary Slip | pdf, image | 10 MB | yes | yes |
| PROFILE_PHOTO | Profile Photo | image | 2 MB | no | no |
| BRANDING | Branding Asset | image | 2 MB | no | no |

### 7.6 Other seeds
Inventory categories (§3.13). Units: PIECE, METER, VISIT. Priorities. Number sequences. Default message templates (DOC-16 §7). Common-password list. Permission catalogue (DOC-12). No packages, zones, customers or users are seeded in production (the Owner is created by `bootstrap-admin`). Development-only sample data lives in a separate dev profile and never ships.

## 8. Cross-Entity Business Validations

| ID | Rule |
|---|---|
| XV-01 | A connection's zone must be active |
| XV-02 | A package must be active to be assigned to a new connection or package change |
| XV-03 | A customer must be ACTIVE to get new connections or installations |
| XV-04 | A recurring invoice is created only for ACTIVE connections (or SUSPENDED when `billing.suspended_billing` = BILLED). One-time invoices need pending charges |
| XV-05 | A payment may be recorded for any non-archived customer |
| XV-06 | Equipment unit must be IN_STOCK to be assigned |
| XV-07 | A technician (employee) assigned to a job must be ACTIVE |
| XV-08 | Only one active installer assignment per installation at a time (a configurator may be added) |
| XV-09 | A notification needs a valid WhatsApp number and opt-in, otherwise it is not created (reminders) or rejected (manual send) |
| XV-10 | Deleting a zone/package/charge type/payment method in use is blocked. Deactivation is allowed |