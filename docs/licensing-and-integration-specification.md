# 16 — Licensing and Integration Specification

| Field | Value |
|---|---|
| Document ID | DOC-16 |
| Version | 0.1 (Draft) |
| Date | 2026-11-18 |
| Covers original deliverables | #15 Integration Architecture, #17 Licensing Architecture, #31 External Integration API Requirements, #34 License Activation and Validation Specification, #35 Business Identity Binding Specification, #36 Unauthorized Sharing Prevention Strategy |
| Related | DOC-04 §9, DOC-08, DOC-09 (license states), DOC-13 §4.19 |
| Scope | Part A: licensing (client side in detail, vendor service as an interface contract). Part B: WhatsApp Business Cloud API. Part C: other integrations. The vendor licensing service is a **separate sub-project** (Q-10). |

---

# Part A — Licensing

## 1. Principles
1. One license belongs to one registered business. A different business needs separate vendor authorization.
2. The vendor controls issuance, suspension, revocation, transfer. The ISP Owner controls only their own business.
3. The laptop verifies signed entitlements **locally** with an embedded public key. The private signing key never leaves the vendor.
4. Temporary internet loss must not disable the system (grace period).
5. Licensing never deletes, corrupts or withholds business data. Worst case is read-only mode with backup, export and restore still available.
6. No claim that copying is impossible. The strategy raises the cost of misuse and supports a commercial agreement.

## 2. Parties and Components
| Component | Where | Role |
|---|---|---|
| Vendor licensing service | Vendor-hosted (separate project) | Registers businesses, issues licenses and signed entitlements, records activations/validations, suspends/revokes/transfers |
| Vendor admin portal | Vendor-side | Platform Super Admin operations (never on client laptops) |
| License client module | In the Spring Boot app (`licensing`) | Activation, validation calls, signature verification, state machine, read-only enforcement |
| `license_cache` table | Local MySQL | Stores last entitlement, signature, times, state |

## 3. Vendor-side Data (for the separate project)
Business (id, tenant id, name, contact), License (id, key hash, plan, status, issue date, expiry, max installations, features, grace days), Activation (license, deployment id, fingerprint hash, app version, first/last seen, status), Validation history, Revocation/suspension history, Transfer requests, Admin audit trail, Signing key registry (key id, algorithm, validity, status).

## 4. Entitlement (signed document)
Claims (conceptual): `entitlementId`, `licenseId`, `businessId` (registered business), `tenantId`, `businessName`, `plan`, `features`, `status` (ACTIVE, SUSPENDED, REVOKED), `issuedAt`, `notBefore`, `expiresAt`, `maxInstallations`, `deploymentId` (bound), `fingerprintHash` (optional soft binding), `graceDays`, `serverTime`, `keyId`.
Signature: asymmetric (for example Ed25519 or RSA-PSS), over canonical form of the claims. The client embeds one or more public keys by `keyId` (supports rotation). Unknown key ID, bad signature, wrong deployment ID or wrong business → entitlement rejected.

## 5. Flows

### 5.1 Activation (internet required)
1. Owner enters license key (License screen or first-run wizard).
2. Client sends: license key, deployment ID (generated at install), fingerprint hash, app version, business name entered at setup. No customer data.
3. Vendor verifies the license, checks installation count, records the activation, returns the signed entitlement and `serverTime`.
4. Client verifies the signature, checks that `deploymentId` equals its own, stores the entitlement in `license_cache`, stores `licenseBusinessId` on the local `business` row, sets state ACTIVE.
5. Provisional period: before activation the system runs in state PROVISIONAL for **14 days** from first install **[DEFAULT, Q-L1]**, then moves to UNLICENSED_READONLY until activated.

### 5.2 Validation (periodic)
- Every 24 hours when online (and at startup if the last validation is older than 24 hours): send entitlement ID, deployment ID, app version. Vendor returns a fresh signed entitlement (new expiry window or status change) and server time.
- Offline: continue. Grace is measured from the last successful validation: `graceDays` (default 14). State ACTIVE while within the last-validated + validation interval; GRACE after that until `last_validated_at + graceDays`; after that EXPIRED_READONLY.
- The Owner sees warnings starting at 7 days without validation.

### 5.3 Suspension, revocation, expiry
| Event | State | Behavior |
|---|---|---|
| Vendor suspends (non-payment, dispute) | SUSPENDED_READONLY | Takes effect on the next successful validation (or after grace if never online) |
| Vendor revokes | REVOKED_READONLY | Same timing |
| `expiresAt` passes | EXPIRED_READONLY | Immediately (verified locally) |
| Vendor reactivates/renews | ACTIVE | On next validation, or by entering a newly issued entitlement file |

### 5.4 Deployment transfer (replacement laptop)
1. Owner contacts vendor. Vendor verifies identity out-of-band and authorizes transfer in the portal (old deployment marked retired).
2. On the new laptop (after restoring or fresh install) the Owner activates with the license key. The new deployment ID is bound.
3. If activation cannot yet happen, the restored system runs read-only (data accessible, backup/export allowed) until activated. Data is never withheld.
4. The old laptop's entitlement stops validating (vendor returns REVOKED for the retired deployment ID).

### 5.5 Offline renewal (optional)
The vendor can issue a signed entitlement file that the Owner imports through the License screen (for sites without reliable internet). Same verification rules.

## 6. Read-only Mode (exact behavior)
| Allowed | Blocked |
|---|---|
| Login, logout, password change | Creating or editing customers, connections, invoices, payments, receipts, complaints, incidents, inventory, packages and other business data |
| Viewing all data, reports, exports, printing existing receipts/invoices | Billing runs and scheduled billing |
| Backup (manual and scheduled), verify, download | WhatsApp sending (outbox paused) |
| Restore, recovery kit, system health, license screens | New user creation (existing users can log in) |
| Audit log viewing | |
API returns 403 `LICENSE_READ_ONLY` for blocked writes. The UI shows a persistent banner with the reason and a link to the License screen. PROVISIONAL and ACTIVE/GRACE states have full functionality (GRACE shows a warning banner).

## 7. Business Identity Binding
| Mechanism | Detail |
|---|---|
| Single business per installation | `business` table singleton (DOC-10). No UI or API to create a second business |
| License business ID | Stored locally at activation. Entitlement `businessId` must equal it on every verification |
| Backup binding | Backup manifest carries `businessId` and `deploymentId` of origin. Restore refuses a different `businessId` (DOC-08 §9.1) |
| Deployment binding | Entitlement is bound to the deployment ID. Copying the folder to another laptop does not carry validity because the vendor will see two deployment IDs for one license and the installation count limits it |
| Soft hardware fingerprint | Hash of stable machine attributes sent at activation. A mismatch triggers re-verification with the vendor (not an immediate lock) so ordinary hardware changes do not break legitimate use |
| Vendor-side limits | `maxInstallations` per license, usage anomalies visible in validation history |

## 8. Clock and Tamper Handling
- Every validation response carries signed `serverTime`; the client stores `last_server_time` and a monotonic `last_seen_clock`.
- If the system clock moves backward by more than 24 hours relative to `last_seen_clock`, flag a warning, do not extend grace, and require a successful online validation before returning to ACTIVE.
- `expiresAt` checks use the later of system time and `last_server_time`.
- Local tampering of `license_cache` fails signature verification. Deleting `license_cache` returns the installation to the provisional/unlicensed path (it does not grant a fresh trial: the first-install date is also recorded in the signed entitlement history and in the vendor record).

## 9. Unauthorized Sharing Prevention Strategy (honest statement)
Layers, in order of strength:
1. **Commercial:** license agreement per business, no resale, audit rights, termination terms. This is the strongest control.
2. **Vendor-controlled distribution:** installer provided by the vendor to the client, versions tied to licensed businesses, signed packages.
3. **Signed entitlements and activation with business and deployment binding** (this part).
4. **Installation limits and validation history** to detect one license in many places.
5. **Backend authorization:** the license state is enforced in the backend, never in Angular.
6. **Code hardening (limited value):** compiled, signed releases; no private keys on client.
Limits: someone with source code and full control of a laptop may be able to remove checks. This system cannot make that impossible, and must not be described to clients as unbreakable.

## 10. Licensing Client Requirements (summary)
Verify signature and claims locally; refuse expired/not-yet-valid entitlements; store only the entitlement and times; never log license keys in full; expose state to the UI and health page; run validation as a scheduled job; allow manual validation; clear error messages when the vendor service is unreachable; support multiple public keys by key ID.

## 11. Vendor Service API Contract (for the separate project)
| Operation | Request | Response |
|---|---|---|
| `POST /api/license/v1/activate` | licenseKey, deploymentId, fingerprintHash, appVersion, businessName | signed entitlement, serverTime, or error (invalid key, limit reached, suspended) |
| `POST /api/license/v1/validate` | entitlementId, deploymentId, appVersion | signed entitlement (possibly new status), serverTime |
| `POST /api/license/v1/transfer-status` | licenseKey, deploymentId | whether a transfer is authorized |
| Vendor admin (portal only) | register business, create license, activate/suspend/revoke/reactivate, change limits, authorize transfer, view history | — |
Transport HTTPS with certificate validation. Requests carry no customer data. Responses are signed independently of TLS.

---

# Part B — WhatsApp Business Cloud API

## 12. Prerequisites (client side)
A Meta business account, a WhatsApp Business account and a phone number registered for the Cloud API, a system access token with messaging permissions, and an approved set of message templates. The vendor guides setup. Costs and policies are set by Meta and may change; verify current terms before launch (Q-06).

## 13. Configuration (Settings → Communication)
Phone number ID, business account ID, API version, access token (write-only; stored encrypted; never returned to the browser), default language, "internet check" endpoint. A **Send test message** button validates setup.

## 14. Behavior
| Topic | Rule |
|---|---|
| Message types | Template messages for all business-initiated messages (reminders, outage, restoration, receipts). Free-text messages only within an allowed customer-initiated conversation window, which this system does not handle (no inbound) |
| Templates | Created in Meta's manager and **approved** there. The system stores the provider template name, language, body preview, placeholder order and approval status (DRAFT/SUBMITTED/APPROVED/REJECTED). Only APPROVED templates can be used |
| Parameters | Template placeholders are positional. The local template record maps names to positions (§15) |
| Sending | Outbox worker (DOC-13 §4.13) calls the adapter. HTTPS with timeout. Rate limited |
| Result | The API call returns acceptance or an error. **Delivered/read status requires a public webhook**, which is not available on a closed laptop. v1 records ACCEPTED/FAILED only. Options for a later change request: a small vendor-hosted relay or secure tunnel (A-03) |
| Errors | Mapped to transient (retry) or permanent (fail) per DOC-13 §4.13. Error text stored without the token |
| Consent | Only opted-in customers. Opt-out stops all sends. Records kept |
| Numbers | Stored in E.164 (`+923XXXXXXXXX`). Invalid numbers are rejected before queueing |
| Receipts | Optional later: send the receipt PDF as a document or a summary template (Could, FR-RCP-006). Requires media upload support and policy check |
| Offline | Messages remain PENDING. The queue page shows "Internet not available" |
| Privacy | Messages contain only what the template needs (name, invoice number, amount, due date). No CNIC or full account numbers |

## 15. Default Template Set (English; Urdu versions optional)
Provider approval is required before use. Placeholders are positional in the provider template; names below are the local names.

| Local code | Purpose | Body (draft) | Placeholders (position order) |
|---|---|---|---|
| `fee_reminder_before` | 3 days before due | "Dear {{1}}, your internet bill {{2}} of PKR {{3}} is due on {{4}}. Package: {{5}}. {{6}}" | customerName, invoiceNumber, amountDue, dueDate, packageName, paymentInstructions |
| `fee_reminder_due` | Due date | "Dear {{1}}, your internet bill {{2}} of PKR {{3}} is due today ({{4}}). {{5}}" | customerName, invoiceNumber, amountDue, dueDate, paymentInstructions |
| `fee_reminder_overdue` | 3 days after | "Dear {{1}}, your internet bill {{2}} of PKR {{3}} was due on {{4}} and is unpaid. Please pay to avoid service interruption. {{5}}" | customerName, invoiceNumber, amountDue, dueDate, paymentInstructions |
| `outage_notice` | Incident start | "Dear {{1}}, we are facing a network issue in your area ({{2}}). Expected restoration: {{3}}. We apologise for the inconvenience." | customerName, areaName, expectedRestoration |
| `restoration_notice` | Incident resolved | "Dear {{1}}, your internet service has been restored. Thank you for your patience." | customerName |
| `payment_receipt` (optional) | After payment | "Dear {{1}}, we received PKR {{2}} on {{3}}. Receipt {{4}}. Thank you." | customerName, amount, date, receiptNumber |

---

# Part C — Other Integrations

## 16. Summary
| Integration | Direction | Requirement |
|---|---|---|
| Vendor licensing | Outbound HTTPS | Part A |
| WhatsApp Cloud API | Outbound HTTPS | Part B |
| MySQL | Local | Dedicated account, loopback, DOC-05 |
| mysqldump / MySQL tools | Local process | Run by the backup engine with a protected options file |
| External USB drive | Local file system | Path configured, copy and verify (DOC-08) |
| Printers | Browser print | A4 and thermal layouts |
| Excel/PDF | Backend libraries | DOC-04 §12 |
| Internet connectivity check | Outbound HTTPS | Lightweight request to the WhatsApp or vendor host. Failure means "offline" and pauses sending without consuming attempts |
| Future (not built) | — | Router/RADIUS integration, payment gateways, inbound webhooks, LAN/mobile access |

## 17. Integration Rules
1. Every integration sits behind an interface with a fake implementation for tests.
2. All outbound calls have timeouts and are never made inside database transactions.
3. Failures never block local business operations.
4. Credentials are stored encrypted or protected and are never returned by any API.
5. Responses from external services are treated as untrusted input.
6. Integration events are logged without secrets.

## 18. Open Items
| ID | Item |
|---|---|
| L-01 | Q-L1: provisional period length (default 14 days) |
| L-02 | Signature algorithm choice (Ed25519 vs RSA-PSS) based on JDK support at build time |
| L-03 | Delivery/read status approach (relay/tunnel) |
| L-04 | Vendor portal scope and hosting (separate project) |
| L-05 | Verify current WhatsApp policy, pricing and template rules before go-live |