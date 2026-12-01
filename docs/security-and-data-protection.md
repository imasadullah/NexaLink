# 15 — Security Architecture, Data Protection and Risk Assessment

| Field | Value |
|---|---|
| Document ID | DOC-15 |
| Version | 0.1 (Draft) |
| Date | 2026-11-18 |
| Covers original deliverables | #16 Security Architecture, #37 Data Protection Policy, #38 Security Risk Assessment, #59 Security Testing Strategy |
| Related | DOC-04 §10, DOC-06, DOC-08, DOC-13, DOC-16 |
| Note | This is an engineering policy, not legal advice. Check local data-protection and tax-record obligations with a qualified adviser. |

---

## 1. Security Goals
1. Only authenticated, authorized people use the system, each under their own identity.
2. One staff member cannot see or change what their role does not allow, in the UI or the API.
3. Financial and audit records cannot be silently altered.
4. Customers' personal data and uploaded documents are protected on a shared laptop.
5. Backups are confidential and recoverable.
6. The system resists common web attacks even though it listens only on localhost.
7. Licensing and secrets are never exposed to the browser.

## 2. Trust Boundaries and Assets

| Boundary | Description |
|---|---|
| Browser ↔ backend | Same laptop, loopback only, but other software on the laptop or a malicious web page open in the same browser can still send requests |
| Backend ↔ MySQL | Local socket/loopback, dedicated low-privilege account |
| Backend ↔ file system | Service account only |
| Backend ↔ internet | WhatsApp API and vendor licensing service, outbound only |
| Laptop ↔ physical world | Theft, shared use, USB backup drive |

Key assets: financial records, customer personal data (names, phones, CNIC, addresses), identity documents and payment proofs, credentials and password hashes, session tokens, WhatsApp token, backup files and Recovery Kit, license entitlement, audit log.

## 3. Threats and Controls (summary threat model)

| # | Threat | Controls |
|---|---|---|
| T1 | Staff access functions beyond their role by changing URLs or calling the API | Backend permission check on every endpoint (default deny), data scope in queries, tests per role (DOC-12 §5) |
| T2 | Session theft or reuse on the shared laptop | Opaque server-side session, hash stored, HttpOnly + SameSite=Strict cookie, idle and absolute timeouts, single active session, logout clears state, no tokens in browser storage |
| T3 | Cross-site request forgery from another website in the browser | SameSite=Strict, CSRF token on state-changing requests, no permissive CORS (same origin only), Host/Origin header check |
| T4 | Cross-site scripting | Angular output encoding by default, no `innerHTML` with untrusted data, strict Content-Security-Policy (self only, no inline scripts), sanitized rich text (none planned), user-supplied text only as text |
| T5 | SQL injection | Parameterized queries only, JPA/named parameters, whitelisted sort fields |
| T6 | Brute force on login | Lockout (5 failures/15 minutes by default), generic errors, constant-time handling of unknown users, login history, rate limit |
| T7 | Weak or reused passwords | Policy (length, blocklist, history), bcrypt cost ≥ 12, forced change at first login and after reset |
| T8 | Malicious file upload (script disguised as image, path traversal, decompression bombs) | Allow-list by content signature, size limits, generated stored names, folder outside web root, authenticated serving with `nosniff`, image re-encode, no execution permissions on the folder, antivirus on the OS |
| T9 | Directory exposure of attachments through the web server | Attachments are never served as static files |
| T10 | Direct database tampering by a user with OS access | Not preventable by the app. Mitigate with OS account separation, restricted data folder, BitLocker, DB account separation, audit hash checks (optional), documented limitation |
| T11 | Audit log tampering | Application DB account has insert/select only on `audit_log`; Owner-only access; optional hash chain (future) |
| T12 | Financial manipulation (edit/delete payments) | Immutable records, reversal workflow with reason, re-auth, optional maker-checker, ledger reconciliation |
| T13 | Duplicate/double submission | Idempotency keys, unique constraints |
| T14 | Backup theft | Hybrid encryption, private key offline (Recovery Kit), external drive stored separately |
| T15 | Backup loss or corruption | Verification levels, restore drills, multiple destinations |
| T16 | Secrets leakage in logs/repo | No secrets in code, masked logging, `.gitignore`, secret scanning in review checklist |
| T17 | Unauthorized license sharing | DOC-16: signed entitlements, business binding, vendor control. Not claimed to be unbreakable |
| T18 | Vendor reset token abuse | Signed, deployment-bound, single-use, short-lived, audited |
| T19 | Software update tampering | Signed installers/packages verified before install; vendor distribution only |
| T20 | WhatsApp token theft | Stored encrypted with the application key, write-only in UI, never logged, rotate on suspicion |
| T21 | Unsolicited messages / consent violations | Opt-in records, template-only business messages, opt-out honored, queue review |
| T22 | Denial of service by large exports or uploads | Size limits, one export per user, paging, timeouts |
| T23 | Clock tampering to extend a grace period | Server time in signed responses, monotonic last-seen clock, large backward jumps flagged |
| T24 | Local malware on the laptop | Out of scope for the app. OS updates, antivirus, standard user accounts |

## 4. Security Requirements by Area

### 4.1 Authentication and sessions
As in DOC-06 §6–§7 and DOC-13 §4.17. Cookie attributes: HttpOnly, SameSite=Strict, `Path=/`, Secure when TLS is enabled. Session token 256-bit random; only SHA-256 hash stored. Idle timeout 10 minutes default. Sensitive actions need re-authentication.

### 4.2 Authorization
Default deny; permission annotations enforced and tested; scope enforced in the service layer; unauthorized object access returns 404; frontend hiding is cosmetic.

### 4.3 Transport and headers
Loopback HTTP is acceptable in v1. Optional local TLS is a later change request. Headers: `Content-Security-Policy` (default-src self; no inline script; img-src self data blob), `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, `Cache-Control: no-store` for API. Reject requests whose `Host` is not localhost/127.0.0.1 to defeat DNS-rebinding style attacks.

**Erratum (D-043, T-009):** The Content-Security-Policy uses `default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob:; font-src 'self' data:; object-src 'none'; base-uri 'self'; frame-ancestors 'none'; form-action 'self'`. The `style-src` inline allowance is required by Angular runtime component styles and style attributes; it does not permit inline scripts or `unsafe-eval`. App resources remain local. Any CSP change must be checked in a real browser with the console open and no CSP errors.

### 4.4 Input and output
Validate at the boundary (DOC-09). Reject unknown JSON fields where appropriate. Encode on output. Limit body size. Never echo raw exception text.

### 4.5 Cryptography
Standard JDK providers only. Passwords: bcrypt. Tokens: SecureRandom. Hashing for lookups: SHA-256. Backup: AES-256-GCM + RSA-OAEP key wrapping (DOC-08). Application encryption key for stored secrets generated at install, stored with restrictive OS permissions, excluded from backups. No custom cryptography.

### 4.6 Secrets
Database password, application key, WhatsApp token, license data: never in source control, never in the browser, never in logs. Config files readable only by the service account and administrators.

### 4.7 Logging
Application log: operational events, errors, correlation IDs. No passwords, tokens, CNIC numbers, full phone numbers where avoidable (mask middle digits), file contents. Audit log (database): business and security events. Log files rotate (size/time) and are retained 30–90 days. Owner can view recent filtered logs (`system.logs.view`).

### 4.8 Dependency and build security
Pin versions. Review dependency additions. Run the ecosystem's vulnerability audit on each release (Angular npm audit equivalent, Java dependency check). Update promptly for critical issues. Build artifacts are signed before distribution.

### 4.9 Operating-system hardening (installation checklist)
Windows user passwords on all accounts; standard users for daily work where possible; BitLocker enabled; automatic updates with active hours; Windows Security on; service account is low-privilege; data folder permissions restricted; no file sharing of the data folder; USB drive labelled and stored safely; screen lock after inactivity.

### 4.10 Known limitation (must be stated to the client)
Anyone with administrator access to the laptop or physical access to its disk can read or alter local data regardless of application permissions. Application security protects against ordinary users and mistakes, not against a determined local administrator.

## 5. Data Protection Policy

### 5.1 Data classification
| Class | Examples | Handling |
|---|---|---|
| Restricted | CNIC numbers and copies, identity documents, employee documents, salary data, password hashes, tokens, recovery material | Need-to-know permission, viewing logged, masked in lists, never in logs, included only in encrypted backups |
| Confidential | Customer names, phones, addresses, financial records, payment proofs | Permission-based access, audit on changes, encrypted backups |
| Internal | Settings, catalogue, inventory | Normal access control |
| Public | None | |

### 5.2 Principles
1. **Minimization:** collect only fields the business needs. CNIC, father name, email are optional. Sender account numbers keep only the last 4 digits.
2. **Purpose limitation:** data is used for operating the ISP business (service, billing, support, notifications).
3. **Access control:** permissions per role (DOC-12). Sensitive fields omitted or masked without permission.
4. **Storage:** all data stays on the client laptop and its backups. No cloud sync.
5. **Retention:** financial and audit records kept indefinitely (business and tax record needs; confirm local requirements). Notification logs 24 months. Sessions 90 days. Temporary files 24 hours. Voided/deleted attachments per category rules. Personal documents of archived customers retained until the Owner decides to purge (Q-ATT-05).
6. **Deletion:** customers with financial history are archived, not erased. A documented "erase personal data" procedure (anonymize non-financial personal fields while keeping financial records) can be added by change request if the client needs it.
7. **Consent and messaging:** WhatsApp messages only to opted-in customers; consent source and date recorded; opt-out honored immediately and held messages cancelled.
8. **Masking:** CNIC shown as `*****-*******-1` in lists. Full value only on detail with `customer.view` and an audit-free read (view of identity documents is logged).
9. **Breach handling:** if the laptop or a backup is lost: revoke the old deployment with the vendor, restore on a new laptop, change all passwords, regenerate the Recovery Kit and backup key, inform affected people as the client's legal obligations require.
10. **Free AI tools:** development must never use real customer data (DOC-AI playbook §11).

### 5.3 Data subject requests (client-operated)
Customers may ask what data is held or request correction. The system supports view/export of a customer profile and ledger (statement), and correction through normal edit with audit. Deletion requests are handled under the retention rules above.

### 5.4 Backup data protection
Encrypted at rest; copies on external media are under the Owner's physical control; Recovery Kit stored separately from backups; lost media is treated as a potential incident.

## 6. Security Risk Assessment

Likelihood (L) and impact (I): 1 low, 3 high. Score = L × I.

| ID | Risk | L | I | Score | Mitigation | Residual |
|---|---|---|---|---|---|---|
| SR-01 | Laptop theft exposes data | 2 | 3 | 6 | BitLocker, Windows passwords, encrypted backups, revoke deployment | Medium without BitLocker |
| SR-02 | Staff misuse of financial functions | 3 | 3 | 9 | Roles, reversal workflow, audit, maker-checker option, reports on reversals | Medium |
| SR-03 | Lost Recovery Kit | 2 | 3 | 6 | Setup verification, two copies, optional escrow | Medium |
| SR-04 | Disk failure with no external backup | 2 | 3 | 6 | External drive required, health alerts, restore drills | Low |
| SR-05 | Malicious upload | 2 | 2 | 4 | DOC-15 §3 T8 controls | Low |
| SR-06 | Local admin tampering | 2 | 3 | 6 | Documented limitation, OS hardening | Accepted |
| SR-07 | License bypass | 3 | 2 | 6 | DOC-16 layers, contract | Accepted |
| SR-08 | WhatsApp compliance issues | 2 | 2 | 4 | Opt-in, templates, queue review | Low |
| SR-09 | Sessions left open | 3 | 2 | 6 | Idle timeout, single session, switch user | Low |
| SR-10 | Developer mistakes (AI code) | 3 | 3 | 9 | Docs as truth, tests, review checklist, security tests (§7) | Medium |
| SR-11 | Dependency vulnerability | 2 | 2 | 4 | Pinned versions, audits, updates | Low |
| SR-12 | Restore creates duplicate numbers/messages | 2 | 2 | 4 | DOC-08 §10 protections | Low |
| SR-13 | Clock manipulation | 2 | 1 | 2 | DOC-16 §8 | Low |

## 7. Security Testing Strategy

| Area | Tests |
|---|---|
| Authorization | Every endpoint × role matrix (automated). Direct object access. Scope bypass attempts. Permission escalation. Last-owner protection |
| Authentication | Lockout, timeout, supersede, password policy, forced change, re-auth window, recovery code single-use, vendor token validation, no passwords in logs/responses |
| Session | Cookie flags, token not in storage, logout clears state, back button after logout, deactivated user kicked |
| Web attacks | CSRF without token rejected, cross-origin request rejected, XSS payloads in all text fields render inert, security headers present, Host header check |
| Injection | SQL meta-characters in search/sort/filter parameters, path traversal in filenames and parameters |
| Uploads | Renamed executables, double extensions, oversized files, corrupt images, polyglot files, EXIF stripping, direct URL access denied, sensitive file access logged |
| Financial integrity | Duplicate submission, concurrent payments on one customer, reversal rules, allocation limits, reconciliation detects tampering |
| Backup | Wrong passphrase, tampered backup detected, no secrets inside backup, restore refuses other business |
| Secrets | Repository scan for keys/passwords, log scan |
| Dependencies | Vulnerability audit before each release |
| Manual review | Quarterly review of permissions, audit log, backup status, Windows hardening checklist |

Release gate: no open High/Critical security finding.
