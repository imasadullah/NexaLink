# 11 — API Specification

| Field | Value |
|---|---|
| Document ID | DOC-11 |
| Version | 0.1 (Draft) |
| Date | 2026-11-18 |
| Covers original deliverables | #26 API Specification, #27 Endpoint Catalogue, #28 Request/Response Contracts, #29 Auth API Requirements, #30 Error Handling and Validation Standards, #31 External Integration API Requirements (local side; vendor/WhatsApp in DOC-16) |
| Related | DOC-09 (values), DOC-10 (fields), DOC-12 (permissions), DOC-13 (behavior) |
| Format | Conceptual. No code. Field names are camelCase in JSON |

---

## 1. Conventions

| Topic | Rule |
|---|---|
| Base path | `/api/v1`. Same origin as the Angular app, over loopback |
| Format | JSON, UTF-8. File upload is `multipart/form-data` |
| Identifiers | Always `publicId` (UUID). Internal numeric IDs never leave the server |
| Dates | `YYYY-MM-DD` for business dates. UTC ISO-8601 with `Z` for timestamps |
| Money | JSON **string** with 2 decimals (`"1500.00"`). Never a number |
| Naming | Resource paths plural kebab-case. Actions as sub-resources (`/payments/{id}/reverse`) |
| Authentication | Session cookie (HttpOnly, SameSite=Strict). State-changing requests send the CSRF token header (`X-XSRF-TOKEN`) |
| Authorization | Every endpoint names the permission it needs. No permission = 403. Data scope applied server-side |
| Idempotency | `Idempotency-Key` header (UUID) **required** on: create payment, create refund, reverse payment, cancel invoice, create credit note, manual billing run. Replays return the original result with `Idempotent-Replay: true` |
| Optimistic locking | Update bodies carry `version`. Mismatch returns 409 `CONFLICT_VERSION` |
| Pagination | `page` (0-based), `size` (default 20, max 100), `sort=field,asc|desc` (whitelisted fields only) |
| List response | `{ "items": [...], "page": 0, "size": 20, "totalItems": 135, "totalPages": 7 }` |
| Filtering | Query parameters per endpoint. Unknown parameters are rejected with 400 |
| Search | `q` parameter, max 100 chars |
| Caching | `Cache-Control: no-store` on all API responses |
| Security headers | `X-Content-Type-Options: nosniff`, frame denial, `Referrer-Policy: no-referrer`, CSP restricting sources to self |
| Public (no session) endpoints | `POST /auth/login`, `GET /auth/csrf`, `GET /setup/status`, `POST /auth/recover`, `POST /auth/vendor-reset`, `POST /setup/restore` (only when not initialized), health on loopback. Everything else requires a session |
| Maintenance mode | All endpoints except auth, restore status, health return 503 `SYSTEM_MAINTENANCE` |
| License read-only | Write endpoints for business data return 403 `LICENSE_READ_ONLY` (DOC-16 §6) |
| Correlation | Every response carries `X-Correlation-Id`. It is also in error bodies and logs |

## 2. Error Format and Codes

```
{ "type": "https://isp.local/errors/VALIDATION_FAILED",
  "title": "Validation failed", "status": 400,
  "errorCode": "VALIDATION_FAILED",
  "detail": "One or more fields are invalid.",
  "fieldErrors": [ { "field": "amount", "code": "MIN_VALUE", "message": "Amount must be greater than zero." } ],
  "correlationId": "…", "timestamp": "2026-11-18T10:15:30Z" }
```
`message` texts are user-friendly and never expose internals.

| HTTP | errorCode (examples) | Use |
|---|---|---|
| 400 | `VALIDATION_FAILED`, `MALFORMED_REQUEST`, `UNKNOWN_PARAMETER` | Bad input |
| 401 | `AUTH_REQUIRED`, `AUTH_INVALID_CREDENTIALS`, `AUTH_SESSION_EXPIRED`, `AUTH_SUPERSEDED` | Not logged in / session ended |
| 403 | `PERMISSION_DENIED`, `AUTH_REAUTH_REQUIRED`, `AUTH_PASSWORD_CHANGE_REQUIRED`, `AUTH_ACCOUNT_LOCKED`, `AUTH_ACCOUNT_INACTIVE`, `LICENSE_READ_ONLY`, `CSRF_INVALID` | Forbidden |
| 404 | `NOT_FOUND` | Missing or not visible to the user (also used when data scope hides the record) |
| 409 | `CONFLICT_VERSION`, `DUPLICATE_VALUE`, `INVALID_STATE_TRANSITION`, `IDEMPOTENCY_CONFLICT`, `HAS_DEPENDENCIES` | State conflicts |
| 413 | `FILE_TOO_LARGE` | Upload size |
| 415 | `FILE_TYPE_NOT_ALLOWED` | Upload type |
| 422 | Business rule errors: `PROOF_REQUIRED`, `REFERENCE_REQUIRED`, `DUPLICATE_REFERENCE_WARNING`, `ALLOCATION_EXCEEDS_AMOUNT`, `ALLOCATION_EXCEEDS_BALANCE`, `INSUFFICIENT_CREDIT`, `PAYMENT_ALREADY_REVERSED`, `INVOICE_HAS_ACTIVE_PAYMENTS`, `BACKDATE_NOT_ALLOWED`, `STOCK_INSUFFICIENT`, `SERIAL_ALREADY_ASSIGNED`, `NO_OPT_IN`, `NO_WHATSAPP_NUMBER`, `LAST_OWNER_PROTECTED`, `PERMISSION_ESCALATION` | Valid format but rule violated |
| 429 | `RATE_LIMITED` | Login or upload rate limit |
| 500 | `INTERNAL_ERROR` | Unexpected. Generic message with correlation ID |
| 503 | `SYSTEM_MAINTENANCE`, `DATABASE_UNAVAILABLE` | Not available |

**Warnings vs errors:** duplicate-warning situations (duplicate CNIC, duplicate reference, duplicate file) first return 422 with a `DUPLICATE_*_WARNING` code and details so the UI can ask the user. The client resubmits with `acknowledgeWarnings: true` to proceed; the success response then carries a `warnings` array.

## 3. Authentication and Session API

| Method | Path | Permission | Notes |
|---|---|---|---|
| POST | `/auth/login` | public | Body: `username`, `password`. Success: sets cookie, returns `user` (id, username, fullName, employeeId), `roles`, `permissions` (with scopes), `mustChangePassword`, `idleExpiresAt`, `absoluteExpiresAt`. Ends other sessions (superseded) |
| POST | `/auth/logout` | session | Ends session, clears cookie |
| GET | `/auth/me` | session | Current user, roles, permissions, session times. Refreshes idle timer |
| GET | `/auth/session` | session | Remaining time only. **Does not** refresh the idle timer (for the UI countdown) |
| POST | `/auth/change-password` | session | `currentPassword`, `newPassword`. Ends other sessions. Clears forced-change flag |
| POST | `/auth/reauthenticate` | session | `password`. Opens re-auth window (default 5 min) |
| POST | `/auth/recover` | public | `username`, `recoveryCode`, `newPassword` |
| POST | `/auth/vendor-reset` | public | `username`, `resetToken`, `newPassword` |
| GET | `/auth/csrf` | public | Ensures the CSRF cookie/token exists |
| GET | `/setup/status` | public | `{ initialized, licenseState, restoreAvailable }` (no sensitive data) |

Login errors return the same message for wrong username or wrong password. Lockout is reported as `AUTH_ACCOUNT_LOCKED` with `lockedUntil` only after the lock is active.

## 4. Endpoint Catalogue

Notation: **P** = permission (DOC-12), **IK** = Idempotency-Key required, **RA** = re-authentication required, **AP** = may create an approval request (maker-checker). "List" endpoints support pagination, sorting and the filters shown.

### 4.1 Users, roles, security administration
| Method | Path | P | Notes |
|---|---|---|---|
| GET | `/users` | user.view | Filters: `q`, `status`, `roleId` |
| POST | `/users` | user.manage, RA | Create. Returns temporary password once |
| GET/PUT | `/users/{id}` | user.view / user.manage | PUT includes `version` |
| POST | `/users/{id}/activate`, `/deactivate`, `/unlock` | user.manage, RA | Deactivate ends sessions. Blocks last Owner |
| POST | `/users/{id}/reset-password` | user.manage, RA | Returns temporary password once |
| PUT | `/users/{id}/roles` | user.manage, RA | Body `roleIds`. Escalation check |
| GET | `/roles`, `/roles/{id}` | user.view | Includes permissions and scopes |
| POST | `/roles` | role.manage, RA | |
| PUT | `/roles/{id}` | role.manage, RA | Name/description/active |
| PUT | `/roles/{id}/permissions` | role.manage, RA | Body list of `{permissionCode, dataScope}`. Bumps role versions |
| POST | `/roles/{id}/reset-to-default` | role.manage, RA | System roles only |
| GET | `/permissions` | role.manage | Catalogue grouped by area |
| GET | `/sessions` | session.manage | Active session(s) |
| POST | `/sessions/{id}/end` | session.manage | |
| GET | `/audit-logs` | audit.view | Filters: `userId`, `action`, `entityType`, `from`, `to`, `q` |
| GET | `/login-history` | audit.view | Filters: `userId`, `result`, `from`, `to` |
| POST | `/auth/recovery-code/regenerate` | user.manage, RA | Owner. Returns code once |
| GET | `/approvals` | approval.decide or own requests | Filters: `status`, `type` |
| POST | `/approvals/{id}/approve`, `/reject` | approval.decide, RA | Requester cannot decide own request |

### 4.2 Settings and reference data
| Method | Path | P | Notes |
|---|---|---|---|
| GET/PUT | `/settings/business` | settings.view / settings.manage | Name, contact, time zone (read-only after init) |
| GET/PUT | `/settings/{group}` | settings.view / settings.manage | Groups: `billing`, `session`, `security`, `receipt`, `attachments`, `numbering`, `inventory`, `communication` |
| POST | `/settings/branding/logo` | settings.branding.manage | Multipart. Creates BRANDING attachment |
| GET/POST/PUT | `/payment-methods`, `/payment-methods/{id}` | billing.settings.manage (write), payment.view (read) | Deactivate, not delete |
| GET/PUT | `/attachment-categories` | attachment.settings.manage | |
| GET/POST/PUT | `/network-zones`, `/network-zones/{id}` | network.view / network.manage | |
| GET/POST/PUT | `/complaint-categories` | complaint.view / settings.manage | |
| GET/POST/PUT | `/tax-rates` | billing.settings.manage | |

### 4.3 Customers and connections
| Method | Path | P | Notes |
|---|---|---|---|
| GET | `/customers` | customer.view | Filters: `q` (name, code, phone, CNIC), `status`, `type`, `zoneId`, `area`, `packageId`, `hasBalance`, `overdue` |
| POST | `/customers` | customer.create | Body fields per DOC-09 §2.1 plus `primaryAddress`, `whatsappOptIn`, `optInSource`, `acknowledgeWarnings` |
| GET | `/customers/{id}` | customer.view | Profile overview (sensitive fields filtered by permission) |
| PUT | `/customers/{id}` | customer.update | |
| POST | `/customers/{id}/archive`, `/activate`, `/deactivate` | customer.delete / customer.update | Archive rules DOC-09 §3.1 |
| GET | `/customers/{id}/summary` | customer.view | Balance, credit, open invoices, active connections, last payment |
| GET | `/customers/{id}/ledger` | ledger.view | Paginated entries, `from`, `to`, running balance |
| GET | `/customers/{id}/statement` | ledger.view | `from`, `to`, `format=json|pdf` |
| POST | `/customers/import/validate`, `/customers/import/commit` | customer.import | Multipart CSV/XLSX. Validate returns row errors without saving |
| GET/POST | `/customers/{id}/connections` | connection.view / connection.create | |
| GET | `/connections` | connection.view | Filters: `status`, `zoneId`, `packageId`, `customerId`, `q` |
| GET/PUT | `/connections/{id}` | connection.view / connection.update | |
| POST | `/connections/{id}/activate`, `/suspend`, `/reactivate`, `/disconnect`, `/terminate` | connection.update / .suspend / .reactivate / .terminate | Body `effectiveDate`, `reason` |
| POST | `/connections/{id}/change-package` | connection.package_change | Body `packageId`, `effectiveDate`, `reason`, optional `priceOverride` |
| GET | `/connections/{id}/history` | connection.view | |
| GET/POST/DELETE | `/connections/{id}/services` | connection.update | Recurring additional services |
| GET/PUT | `/customers/{id}/notification-preference` | customer.view / communication.send | Opt-in/out with source and notes |

### 4.4 Employees, packages, charges
| Method | Path | P |
|---|---|---|
| GET/POST/PUT | `/employees`, `/employees/{id}` | employee.view / employee.manage (salary only with employee.salary.view) |
| GET/POST/PUT | `/packages`, `/packages/{id}` | package.view / package.manage |
| GET/POST | `/packages/{id}/prices` | package.view / package.manage (new effective-dated price) |
| GET/POST/PUT | `/additional-services` | package.view / package.manage |
| GET/POST/PUT | `/charge-types`, `/charge-types/{id}` | charge.view / charge.manage |
| GET/POST | `/charge-types/{id}/rates` | charge.view / charge.manage |
| POST | `/charges/calculate` | charge.view | Body `chargeTypeId`, `quantity` → unit price, total (preview) |

### 4.5 Installations
| Method | Path | P | Notes |
|---|---|---|---|
| GET | `/installations` | installation.view | Scope ASSIGNED for technicians. Filters: `status`, `assignedTo`, `from`, `to`, `q` |
| POST | `/installations` | installation.create | Customer, address, zone, requested package |
| GET/PUT | `/installations/{id}` | installation.view / installation.update | |
| POST | `/installations/{id}/submit-review`, `/approve`, `/cancel` | installation.update / installation.assign / installation.cancel | |
| PUT | `/installations/{id}/charges` | installation.update | Replace charge lines (each stores unit price, quantity, total) |
| POST | `/installations/{id}/assignments` | installation.assign | `employeeId`, `roleType`. Previous assignment ended with history |
| POST | `/installations/{id}/start` | installation.update | Assigned technician |
| PUT | `/installations/{id}/work-record` | installation.update | Cable length, equipment used (serials), remarks |
| POST | `/installations/{id}/complete` | installation.complete | Verifies configuration, activates connection, creates pending charges and installation invoice |
| GET | `/installations/{id}/history` | installation.view | |

### 4.6 Billing and invoices
| Method | Path | P | Notes |
|---|---|---|---|
| GET | `/invoices` | billing.view | Filters: `customerId`, `connectionId`, `status`, `overdue`, `from`, `to`, `q` (number) |
| GET | `/invoices/{id}` | billing.view | Lines, allocations, credit notes, attachments |
| GET | `/invoices/{id}/pdf` | billing.view | PDF stream |
| POST | `/customer-charges` | billing.create | Pending one-time charge |
| POST | `/invoices` | billing.create | Manual one-time invoice from pending charges |
| POST | `/invoices/{id}/cancel` | invoice.cancel (or .request), RA, IK, AP | Reason required. Blocked with active allocations |
| POST | `/credit-notes` | billing.adjust, RA, IK | Body `invoiceId`, `amount`, `reason` |
| GET | `/billing/runs` | billing.view | |
| GET | `/billing/runs/{id}` | billing.view | Counts and error details |
| POST | `/billing/runs/preview` | billing.run | Body `periodStart`. Returns would-be counts and a sample, creates nothing |
| POST | `/billing/runs` | billing.run, IK | Manual run for a period. Idempotent |

### 4.7 Payments, receipts, refunds, proof
| Method | Path | P | Notes |
|---|---|---|---|
| GET | `/payments` | payment.view | Filters: `customerId`, `methodId`, `status`, `from`, `to`, `receivedBy`, `proofMissing`, `reference` |
| POST | `/payments` | payment.create, IK | See §5.1 |
| GET | `/payments/{id}` | payment.view | Allocations, receipt, proofs |
| POST | `/payments/{id}/reverse` | payment.reverse (or .request), RA, IK, AP | Reason required |
| POST | `/payments/{id}/proofs` | payment.proof.upload | Multipart (`file`, `description`) |
| GET | `/payments/{id}/proofs` | payment.proof.view | Metadata list |
| GET | `/payments/{id}/receipt` | receipt.view | Receipt data (JSON) |
| GET | `/receipts` | receipt.view | Receipt register. Filters: `from`, `to`, `status`, `q` |
| GET | `/receipts/{id}/pdf` | receipt.view | Query `format=A4|THERMAL_80|THERMAL_58` |
| POST | `/receipts/{id}/print-log` | receipt.print / receipt.reprint | Server decides ORIGINAL vs DUPLICATE |
| GET | `/payments/preview-allocation` | payment.create | `customerId`, `amount` → default allocation proposal |
| POST | `/refunds` | payment.refund (or .request), RA, IK, AP | |
| GET | `/refunds` | payment.view | |

### 4.8 Attachments
| Method | Path | P | Notes |
|---|---|---|---|
| POST | `/attachments` | attachment.upload (+ parent-specific) | Multipart: `file`, `categoryCode`, `entityType`, `entityId`, `description`. Returns metadata and warnings (duplicate file) |
| GET | `/attachments?entityType=&entityId=` | attachment.view (+ parent/category permission) | Metadata list |
| GET | `/attachments/{id}/content` | per category | Streams file with `Content-Disposition`, `nosniff`, `no-store`. Sensitive categories write an access log entry |
| GET | `/attachments/{id}/thumbnail` | per category | |
| POST | `/attachments/{id}/void` | attachment.void, RA | Reason required |
| DELETE | `/attachments/{id}` | attachment.delete | Non-financial only |

### 4.9 Complaints
| Method | Path | P | Notes |
|---|---|---|---|
| GET | `/complaints` | complaint.view | Scope ASSIGNED for technicians. Filters: `status`, `priority`, `categoryId`, `assignedTo`, `customerId`, `q`, `from`, `to` |
| POST | `/complaints` | complaint.create | |
| GET/PUT | `/complaints/{id}` | complaint.view / complaint.update | |
| POST | `/complaints/{id}/assign` | complaint.assign | `employeeId` |
| POST | `/complaints/{id}/start`, `/hold`, `/resolve`, `/close`, `/reopen`, `/cancel` | complaint.update / .resolve / .close / .reopen / .cancel | `resolve` needs `resolutionRemarks` |
| GET | `/complaints/{id}/history` | complaint.view | |

### 4.10 Network incidents
| Method | Path | P | Notes |
|---|---|---|---|
| GET | `/incidents` | network.view | Filters: `status`, `zoneId`, `from`, `to` |
| POST | `/incidents` | incident.create | `scopeType`, `zoneIds`, `connectionIds`, `title`, times. Computes affected connections |
| GET/PUT | `/incidents/{id}` | network.view / incident.update | |
| GET | `/incidents/{id}/affected` | network.view | Affected connections with notification flags |
| PUT | `/incidents/{id}/affected` | incident.update | Manual add/remove |
| POST | `/incidents/{id}/notify-outage` | incident.notify | Queues messages for affected, opted-in customers. Returns counts (queued, skipped with reasons) |
| POST | `/incidents/{id}/resolve` | incident.resolve | `actualRestoreAt`, `resolutionRemarks`, `notifyRestoration` |
| POST | `/incidents/{id}/cancel` | incident.update | |

### 4.11 Inventory
| Method | Path | P | Notes |
|---|---|---|---|
| GET/POST/PUT | `/inventory/items`, `/inventory/items/{id}` | inventory.view / inventory.manage | Stock on hand included |
| GET/POST/PUT | `/inventory/locations` | inventory.view / inventory.manage | |
| GET | `/inventory/stock` | inventory.view | By item and location. Low-stock flag |
| POST | `/inventory/transactions` | inventory.transact (adjustment: inventory.adjust) | Types per DOC-09. Stock-in may carry a purchase bill attachment |
| GET | `/inventory/transactions` | inventory.view | Filters: `itemId`, `type`, `from`, `to` |
| GET/POST | `/inventory/units` | inventory.view / inventory.transact | Serial numbers |
| POST | `/inventory/units/{id}/assign`, `/return`, `/mark-damaged` | inventory.assign / inventory.transact | |
| GET | `/customers/{id}/equipment` | inventory.view | Current and past equipment |

### 4.12 Communication
| Method | Path | P | Notes |
|---|---|---|---|
| GET/POST/PUT | `/communication/templates`, `/templates/{id}` | communication.view / communication.manage | |
| GET/POST/PUT | `/communication/rules`, `/rules/{id}` | communication.view / communication.manage | |
| GET | `/communication/queue` | communication.view | Filters: `status`, `customerId`, `purpose`, `from`, `to` |
| POST | `/communication/queue/{id}/retry`, `/cancel`, `/release` | communication.send | Release applies to HELD |
| POST | `/communication/messages` | communication.send | Individual message to a customer (template + parameters) |
| POST | `/communication/batches` | communication.send | Bulk/scheduled |
| GET | `/communication/history` | communication.view | By customer |
| GET/PUT | `/communication/settings` | communication.settings.manage | Phone number ID, business account ID, token (write-only, never returned), API version |
| POST | `/communication/settings/test` | communication.settings.manage | Send test message |
| GET | `/communication/status` | communication.view | Internet reachable, credentials present, queue depth |

### 4.13 Reports and dashboards
| Method | Path | P | Notes |
|---|---|---|---|
| GET | `/reports` | reports.view | Catalogue of reports the user may run |
| GET | `/reports/{code}` | reports.view (reports.financial for financial codes) | Params per report, paginated |
| GET | `/reports/{code}/export` | reports.export | `format=xlsx|pdf`. Large exports run as a background job (`202` with job link) |
| GET | `/exports/{jobId}` | reports.export | Status and download |
| GET | `/dashboard` | dashboard.view | Returns only widgets the user's permissions allow |

Report codes: `customer-list`, `active-connections`, `suspended-connections`, `new-installations`, `installation-charges`, `monthly-billing`, `daily-collections`, `monthly-collections`, `outstanding-payments`, `overdue-customers`, `customer-ledger`, `package-wise-customers`, `area-wise-customers`, `complaint-summary`, `technician-performance`, `incident-history`, `inventory-stock`, `equipment-assignment-history`, `whatsapp-delivery`, `employee-list`, `payments-without-proof`, `receipt-register`, `attachment-storage`, `sensitive-document-access`, `backup-history`, `approval-history`.

### 4.14 Backup, restore, license, system
| Method | Path | P | Notes |
|---|---|---|---|
| GET | `/backup/status` | backup.view | Last success, external copy age, next run, free space, warnings |
| GET | `/backups` | backup.view | History, filters `type`, `status` |
| POST | `/backups` | backup.create | Manual backup. Returns job id |
| POST | `/backups/{id}/verify` | backup.view | Body `level=L1|L2` (L2 needs kit) |
| POST | `/backups/{id}/protect` | backup.settings.manage | Toggle protected flag |
| GET | `/backups/{id}/download` | backup.export, RA | Encrypted file |
| DELETE | `/backups/{id}` | backup.settings.manage, RA | Blocked by retention safety rules |
| GET/PUT | `/backup/settings` | backup.view / backup.settings.manage | Schedule, retention, destinations |
| POST | `/backup/recovery-kit/setup` | backup.settings.manage, RA | Generates key pair, returns kit once, requires test confirmation |
| POST | `/backup/recovery-kit/confirm` | backup.settings.manage | Proves kit works |
| POST | `/restore/precheck` | backup.restore, RA | Checks compatibility, identity, space, kit |
| POST | `/restore/start` | backup.restore, RA | Body `backupId`, `confirmPhrase`, kit upload and passphrase. Enters maintenance mode |
| GET | `/restore/status` | public during maintenance, else backup.view | Progress states |
| POST | `/restore/rollback` | backup.restore, RA | Within rollback window |
| POST | `/restore/post-actions` | backup.restore | Sequence adjustments, release held messages |
| POST | `/setup/restore` | public, only if not initialized | First-run restore on a replacement laptop |
| GET | `/license` | license.view | State, plan, expiry, grace, deployment ID |
| POST | `/license/activate` | license.manage, RA | License key |
| POST | `/license/validate` | license.manage | Force online check |
| GET | `/system/health` | system.health.view | Checks in DOC-05 §9.3 |
| GET | `/system/info` | system.health.view | Versions, uptime, schema version |
| GET | `/system/logs` | system.logs.view | Recent log lines (filtered, no sensitive data) |

## 5. Key Contracts

### 5.1 Create payment — `POST /payments` (IK)
Request fields: `customerId`; `methodId`; `amount` (string); `receivedAt` (optional, default now); `transactionReference`; `senderName`; `senderAccountLast4`; `allocations` (optional list of `{invoiceId, amount}`, absent = automatic allocation); `proofAttachmentIds` (IDs of attachments uploaded earlier, or empty); `overrideProof` (bool) with `overrideReason`; `remarks`; `acknowledgeWarnings`.
Behavior: validations in DOC-09 §2.4 and algorithm in DOC-13 §6.2. Proof files are uploaded first (`POST /attachments` with `entityType=PAYMENT_DRAFT`, linked to the payment on creation) or uploaded afterwards.
Response 201: `payment` (id, amount, method, status, receivedAt, reference), `allocations`, `unallocatedAmount`, `receipt` (id, number), `customerBalanceAfter`, `warnings`.
Errors: `PROOF_REQUIRED`, `REFERENCE_REQUIRED`, `DUPLICATE_REFERENCE_WARNING`, `ALLOCATION_EXCEEDS_AMOUNT`, `ALLOCATION_EXCEEDS_BALANCE`, `BACKDATE_NOT_ALLOWED`, `PERMISSION_DENIED` (override without permission), `VALIDATION_FAILED`.

### 5.2 Reverse payment — `POST /payments/{id}/reverse` (IK, RA)
Request: `reason`. Response 200 with updated payment, voided receipt and reversed allocations; or 202 with `approvalRequestId` when it creates an approval request. Errors: `PAYMENT_ALREADY_REVERSED`, `HAS_DEPENDENCIES` (refund exists).

### 5.3 Invoice view — `GET /invoices/{id}`
Header (number, status, type, period, issue date, due date, subtotal, tax, total, paid, credited, outstanding, overdue flag), `customer`, `connection`, `lines[]`, `allocations[]` (payment id, receipt number, amount, date), `creditNotes[]`, `attachments[]`.

### 5.4 Customer summary — `GET /customers/{id}/summary`
`netBalance`, `creditAvailable`, `outstandingTotal`, `overdueTotal`, `openInvoices`, `activeConnections`, `lastPayment` (date, amount), `openComplaints`.

### 5.5 Create incident — `POST /incidents`
`title`, `description`, `scopeType`, `zoneIds[]` or `areas[]` or `connectionIds[]`, `startAt`, `expectedRestoreAt`, `assignedEmployeeId`. Response includes `affectedCount`, `optedInCount`, `withoutWhatsAppCount`.

### 5.6 Upload attachment — `POST /attachments`
Multipart parts: `file`, `categoryCode`, `entityType`, `entityId`, `description`. Response: `attachmentId`, `originalFilename`, `contentType`, `sizeBytes`, `checksum`, `status`, `warnings` (for example `DUPLICATE_FILE`).

## 6. Authorization Rules for Endpoints

1. Controller declares permission (default deny; a test fails if any endpoint lacks a declaration).
2. Service re-checks data scope and parent permission (attachments inherit the parent record's visibility).
3. Sensitive actions (RA) verify that the re-authentication window is open.
4. Direct object access outside scope returns 404, not 403.
5. Every state-changing endpoint writes an audit entry in the same transaction (DOC-13 §12).

## 7. Rate Limits and Safety

| Area | Limit |
|---|---|
| Login | 5 failures per account then lockout (DOC-06 §6.2). Additional global delay after repeated failures |
| Upload | Max 20 files per minute per user. Size limits per category |
| Reports/exports | One large export at a time per user |
| Maximum request body | 12 MB for JSON/multipart (largest allowed file plus overhead) |

## 8. Versioning and Compatibility
`/api/v1` is stable while the product version is 1.x. Backward-compatible additions (new optional fields, new endpoints) are allowed. Breaking changes require `/api/v2`. The Angular app and backend ship together, so the API is not public.

## 9. Local Integration Endpoints
There are no inbound public webhooks (no public address). Outbound integrations (WhatsApp, vendor licensing) are described in DOC-16.