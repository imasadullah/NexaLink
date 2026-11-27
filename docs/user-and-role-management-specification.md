# 06 — Initial User and Role Management Specification

| Field | Value |
|---|---|
| Document ID | DOC-06 |
| Version | 0.1 (Draft) |
| Date | 2026-11-17 |
| Related | DOC-03 SRS §3.1–3.3, DOC-04 §5, DOC-05, CR-001 |
| Scope | Provisioning, users, roles, permissions, sessions, single-laptop user switching, recovery. Licensing roles (vendor admin) are separate (doc 34). |

---

## 1. Principles

1. Every person has their own account. No shared accounts.
2. The backend decides access on every request. The UI only mirrors the result.
3. Default deny: no permission, no access.
4. One shared local database for all users. No per-user databases.
5. One active interactive user at a time on the laptop.
6. The previous user's data must not remain reachable after logout.
7. Least privilege: new roles start with nothing.
8. Everything sensitive is audited.

## 2. Actors and Account Types

| Account type | Description |
|---|---|
| ISP Owner | First account created at provisioning. Controls only this business |
| Staff user | Created by an Owner (or user with `user.manage`) |
| Platform Super Admin | **Not an application user on the laptop.** Exists only in the vendor licensing service (separate) |

An **employee** is a business record. A **user** is a login. A user may link to at most one employee. An employee may have no login.

## 3. Initial Admin Provisioning

### 3.1 Command (requirement, not code)
`java -jar isp-management.jar bootstrap-admin` (or the installer's guided equivalent).

### 3.2 Steps and rules
| # | Step | Rule |
|---|---|---|
| 1 | Check initialization state | If the business is already initialized, stop with a clear message. No second business, no overwrite |
| 2 | Initialize database | Run migrations. Seed reference data: default roles, permissions, payment methods, attachment categories, complaint categories, units |
| 3 | Create business record | Business name, contact, time zone, currency, billing defaults. Business ID generated. (License binding later) |
| 4 | Create ISP Owner | Prompt for username, full name, optional phone. Owner role assigned. Not linked to an employee unless chosen later |
| 5 | Initial password | Either generated (random, strong) or entered via secure prompt (not echoed, not in command history) |
| 6 | Display credentials | Shown **once** on the console. Not written to any log, file or database in plain text |
| 7 | Force change | Account flagged "must change password" |
| 8 | Lock provisioning | An initialization flag and a unique constraint make provisioning run once. Re-run requires a documented, audited reset procedure by the vendor |
| 9 | Audit | Provisioning event recorded with OS user name and time |

### 3.3 Prohibitions
No universal default password. No default account such as "admin/admin". No plain-text password storage. No provisioning from the web UI.

### 3.4 First login
Owner logs in with the one-time password, must set a new password (policy in §6.1), then is guided through: backup passphrase and Recovery Kit, recovery code for password reset (§9), business profile, billing defaults, creation of initial staff users, license activation.

## 4. Roles

### 4.1 Default roles
| Role | Intended person | Notes |
|---|---|---|
| ISP Owner | Business owner | All permissions. Cannot be deleted. Cannot lose `user.manage`, `role.manage`, `backup.*`. At least one active Owner must exist |
| Manager | Operations manager | Operations, approvals, reports. No backup restore, license, role management by default |
| Installation Technician | Installer | Own assigned installations, equipment, photos |
| Network Technician | Network/fault work | Own assigned incidents and complaints |
| Customer Support | Support desk | Customers, complaints, messages |
| Cashier / Accountant | Payments | Invoices, payments, receipts, ledger, collection reports |

### 4.2 Custom roles
- Created by users with `role.manage` (Owner by default).
- Start empty. Permissions are added individually.
- Name unique. Cannot be named like a system role.
- System roles (default six) can have permissions adjusted except protected Owner permissions. A "reset to default" action restores the shipped set.
- A role in use cannot be deleted. It can be deactivated after reassigning users.
- A user may hold **more than one role**. Effective permissions are the union.

### 4.3 Data scope
Some permissions carry a scope:
| Scope | Meaning |
|---|---|
| ALL | Any record of that kind |
| ASSIGNED | Only records assigned to the user's linked employee (installations, complaints, incidents) |
| OWN_CREATED | Only records the user created |

Technician roles use ASSIGNED. A technician with no linked employee sees nothing. Scope is applied inside backend queries, not only in screens.

## 5. Permissions

### 5.1 Naming
`<area>.<action>`, lower case. Permissions are system-defined (seeded). Users cannot invent permissions.

### 5.2 Catalogue (initial)

| Area | Permissions |
|---|---|
| Dashboard | `dashboard.view` (widgets further filtered by other permissions) |
| Customers | `customer.view`, `customer.create`, `customer.update`, `customer.delete` (archive; hard delete only when no history), `customer.document.view`, `customer.document.upload` |
| Connections | `connection.view`, `connection.create`, `connection.update`, `connection.suspend`, `connection.reactivate`, `connection.terminate`, `connection.package_change` |
| Employees | `employee.view`, `employee.manage`, `employee.salary.view`, `employee.document.view`, `employee.document.upload` |
| Packages and charges | `package.view`, `package.manage`, `charge.view`, `charge.manage` |
| Installation | `installation.view`, `installation.create`, `installation.assign`, `installation.update`, `installation.complete`, `installation.cancel` |
| Billing | `billing.view`, `billing.create`, `billing.run`, `billing.adjust` (credit notes), `invoice.cancel`, `billing.settings.manage` |
| Payments | `payment.view`, `payment.create`, `payment.reverse`, `payment.refund`, `payment.proof.view`, `payment.proof.upload`, `payment.proof.override`, `payment.verify` (reserved), `ledger.view` |
| Receipts | `receipt.view`, `receipt.print`, `receipt.reprint` |
| Complaints | `complaint.view`, `complaint.create`, `complaint.assign`, `complaint.update`, `complaint.resolve`, `complaint.close`, `complaint.reopen`, `complaint.cancel` |
| Communication | `communication.view`, `communication.send`, `communication.manage` (templates/rules), `communication.settings.manage` (WhatsApp credentials) |
| Network | `network.view`, `network.manage` (zones), `incident.create`, `incident.update`, `incident.resolve`, `incident.notify` |
| Inventory | `inventory.view`, `inventory.manage`, `inventory.transact`, `inventory.adjust`, `inventory.assign` |
| Expenses (later) | `expense.view`, `expense.create`, `expense.manage` |
| Reports | `reports.view`, `reports.export`, `reports.financial` |
| Attachments | `attachment.view`, `attachment.upload`, `attachment.delete`, `attachment.void`, `attachment.settings.manage` |
| Settings | `settings.view`, `settings.manage`, `settings.branding.manage` |
| Users and security | `user.view`, `user.manage`, `role.manage`, `session.manage`, `audit.view` |
| Backup | `backup.view`, `backup.create`, `backup.restore`, `backup.export`, `backup.settings.manage` |
| License | `license.view`, `license.manage` |
| System | `system.health.view`, `system.logs.view` |

Master-brief permissions map directly (`customer.view`, `billing.view`, `payment.create`, `payment.reverse`, `installation.assign`, `installation.complete`, `complaint.assign`, `complaint.resolve`, `communication.send`, `communication.manage`, `employee.manage`, `reports.view`, `settings.manage`, `user.manage`, `backup.create`, `backup.restore`).

### 5.3 Default role-permission matrix (summary)

✔ = granted. A = ASSIGNED scope. V = view only. (blank) = none. The full matrix is doc 33.

| Area | Owner | Manager | Install Tech | Network Tech | Support | Cashier |
|---|---|---|---|---|---|---|
| Dashboard | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ |
| Customers | ✔ | ✔ | V (assigned jobs) | V (assigned) | ✔ create/update | V |
| Customer documents | ✔ | ✔ | | | V | |
| Connections | ✔ | ✔ | V (A) | V (A) | V | V |
| Employees (+salary) | ✔ | V (no salary) | | | | |
| Packages, charges | ✔ | ✔ manage | | | V | V |
| Installation | ✔ | ✔ | A update/complete | | V | |
| Billing | ✔ | ✔ | | | V | ✔ (view, create) |
| Billing run, invoice cancel, credit notes | ✔ | ✔ | | | | optional |
| Payments create | ✔ | ✔ | | | | ✔ |
| Payment reverse / refund | ✔ | ✔ | | | | request only (needs approval) |
| Proof upload/view | ✔ | ✔ | | | | ✔ |
| Proof override | ✔ | ✔ | | | | |
| Receipts view/print | ✔ | ✔ | | | | ✔ |
| Receipt reprint | ✔ | ✔ | | | | ✔ (logged) |
| Complaints | ✔ | ✔ | A | A | ✔ create/assign | |
| Communication send | ✔ | ✔ | | | ✔ | |
| Communication manage / WhatsApp settings | ✔ | manage templates | | | | |
| Network zones/incidents | ✔ | ✔ | | A update/resolve | V, create | |
| Inventory | ✔ | ✔ | transact (own jobs) | transact (own jobs) | | |
| Reports | ✔ | ✔ | own work | own work | support reports | collection reports |
| Settings | ✔ | limited | | | | |
| Users, roles, sessions, audit | ✔ | audit view (optional) | | | | |
| Backup | ✔ (all) | view | | | | |
| License, system health, logs | ✔ | health view | | | | |

## 6. Authentication Rules

### 6.1 Passwords
| Rule | Default | Configurable |
|---|---|---|
| Hashing | bcrypt, cost ≥ 12, per-user salt (D-017) | Algorithm upgrade path (rehash on login) |
| Minimum length | 8 | Owner can raise (recommend 10+) |
| Blocklist | Common/weak passwords and username rejected | |
| History | Last 3 cannot be reused | Yes |
| Expiry | None by default | Optional |
| Display | Never shown, logged or emailed | |
| Reset by Owner | Temporary password, forced change at next login | |

### 6.2 Lockout
5 consecutive failures lock the account for 15 minutes (increasing on repeats). Generic error text ("username or password incorrect") to avoid disclosing which part was wrong. Owner can unlock. Failures are logged with time and reason. Lockout counts per account, not per laptop (no IP concept on loopback).

### 6.3 Re-authentication
Password re-entry is required (valid for a short window, default 5 min) before: restore, backup key/passphrase operations, creating/changing users or roles, resetting passwords, payment reversal, refund, invoice cancellation, license changes, bulk delete/archive, and viewing sensitive documents if configured.

## 7. Sessions on a Shared Laptop

### 7.1 Model
| Aspect | Design |
|---|---|
| Token | Random, opaque, 256-bit. Only a hash is stored in `user_session` |
| Transport | HttpOnly, SameSite=Strict cookie (Secure flag when TLS is used). No token or password in browser storage |
| CSRF | Token required on state-changing requests |
| Idle timeout | 10 minutes default (range 5–60). Warning shown before expiry |
| Absolute timeout | 12 hours default |
| Single active session | A successful login ends all other sessions and records "superseded" |
| Logout | Server invalidates session. Browser clears state (§7.3) |
| Termination triggers | Logout, timeout, supersede, password change, user deactivation, role/permission change (permissions refreshed immediately), Owner force-end, restore |
| Idle lock (Should) | Optional soft lock after short inactivity requiring the same user's password, before hard timeout |

### 7.2 Quick user switching workflow
1. Current user chooses **Switch user** (or session ends by timeout).
2. Server invalidates the current session. Browser clears user state.
3. Login screen appears. The next person enters their own username and password.
4. No passwordless switching, no "remember me", no cached credentials.
5. Switch is logged as logout of A and login of B.

### 7.3 State clearing on logout/timeout (frontend)
Clear in-memory stores, route data, form drafts, search results, in-memory file previews and blob URLs, any session or local storage entries tied to the user, and service worker caches containing API data (none are cached by design). Navigate to the login page. Browser back button must not reveal prior pages (pages re-check the session and clear caches). Unsaved form data is discarded with a warning before timeout.

### 7.4 Session visibility
Owner (`session.manage`) can see the current session (user, login time, last activity) and end it. Login history lists logins, logouts, failures, supersede and timeouts.

## 8. User Management

### 8.1 Owner capabilities
Change own username/password/profile; create, edit, activate/deactivate users; reset passwords; assign roles; manage permissions through roles; link users to employees; view audit and login history.

### 8.2 User lifecycle
| State | Meaning |
|---|---|
| Pending first login | Created with temporary password, must change password |
| Active | Can log in |
| Locked | Temporary lockout after failures |
| Inactive | Cannot log in. History kept. Reactivation possible |
(No hard delete.)

### 8.3 Rules
- Username unique, case-insensitive, 3–32 characters, letters/digits/dot/underscore.
- Changing a username is audited. Sessions end.
- Deactivating the last active Owner is blocked. Changing the last Owner's role is blocked.
- A user cannot grant roles or permissions that include permissions they do not hold (Owner exempt). A user cannot edit their own roles.
- Users cannot deactivate themselves if that leaves no Owner.
- Role changes take effect on the next request (permission cache invalidated by role-version).
- Password reset by Owner never reveals the old password. New temporary password shown once.
- Creating a user records who created them.

### 8.4 Employee linkage
Optional one-to-one link. Linking enables ASSIGNED-scope visibility. Unlinking is audited. Deactivating an employee does not delete the user, but warns.

### 8.5 Maker-checker (optional, D-018)
When enabled, payment reversal, refund and invoice cancellation need approval from a different user holding the approving permission. Requester cannot approve their own request. Pending requests appear on the approver's dashboard. Every step is audited.

## 9. Credential Recovery

| Situation | Procedure |
|---|---|
| Staff forgets password | Owner resets (temporary password, forced change) |
| Owner forgets password, has recovery code | Owner enters one-time **recovery code** (generated at first login, shown once, printed and stored safely) to reset own password. Code is single-use. A new one is issued after use |
| Owner forgets password, lost recovery code | Vendor-assisted reset: Owner contacts vendor, identity verified out-of-band. Vendor issues a **signed, time-limited, deployment-bound reset token**. Backend verifies the signature with the embedded public key. Token works once. All of it is audited |
| Local reset command | A documented command on the laptop requires OS administrator access plus the recovery code or vendor token. It does not work with administrator access alone |
| Account locked | Wait for lockout expiry or Owner unlocks |

Rationale: no email or cloud is assumed, so recovery must be offline-capable. Anyone with OS administrator access can already reach the database; the extra token requirement raises the bar for casual abuse and creates an audit trail. This residual risk is documented in doc 38.

## 10. Backend Authorization Design

| Rule | Detail |
|---|---|
| Every endpoint declares required permission(s) | Missing declaration = denied (default deny, enforced by a startup check or test) |
| Data scope | Applied in service/query layer |
| Direct URL/API access | Tested for each role (unauthorized returns forbidden, not just hidden UI) |
| Frontend | Receives the permission list after login. Hides unavailable menu items, dashboard widgets and buttons. Never decides alone |
| Responses | No data leakage in error messages. Unauthorized resource existence is not revealed where scope applies |
| Sensitive fields | Salary, CNIC, identity documents returned only to holders of the relevant permission. Otherwise omitted or masked |
| Audit | Denied attempts to sensitive endpoints are logged |

## 11. Role-Based UI Behavior

| Role | Landing dashboard | Menu (summary) |
|---|---|---|
| ISP Owner | Business overview: collections, overdue, active connections, complaints, incidents, backup status, license, disk | All modules |
| Manager | Operations: pending approvals, jobs, collections, complaints | Operations modules, reports |
| Installation/Network Technician | My jobs: assigned installations/complaints/incidents | My work, equipment, history |
| Customer Support | Open complaints, customer search, message queue | Customers, complaints, communication |
| Cashier | Today's collections, payments missing proof, overdue list | Customers (view), invoices, payments, receipts, ledger, collection reports |

Menu items appear only if the user holds at least one relevant view permission.

## 12. Audit Events (user and security)

Login success/failure/lockout, logout, timeout, supersede, password change/reset, recovery code use, vendor reset token use, user create/update/activate/deactivate, role create/update/permission change, role assignment, employee link/unlink, session force-end, denied access to sensitive endpoints, provisioning, maker-checker requests and decisions.
Each entry: time (UTC), user, action, target, result, summary of change, correlation ID.

## 13. Screens (inventory for doc 42)

Login; Forced password change; Switch user (login); Profile; Change password; Users list; User create/edit; Reset password; Roles list; Role create/edit (permission picker with search by area); Role assignment; Employee link; Login history; Audit log; Active session; Approvals (if maker-checker); Recovery code regeneration.

## 14. Acceptance Criteria (summary, expanded in doc 57)

| ID | Criterion |
|---|---|
| AC-USR-01 | Provisioning runs once and refuses a second run |
| AC-USR-02 | Initial password is never persisted in plain text or logs |
| AC-USR-03 | First login forces password change |
| AC-USR-04 | Cashier cannot open user management, license, backup restore or employee salary by UI or direct API |
| AC-USR-05 | Technician sees only assigned jobs by UI and API |
| AC-USR-06 | After logout, back button and direct URL show no previous data |
| AC-USR-07 | New login supersedes old session and logs it |
| AC-USR-08 | Role change takes effect without re-login |
| AC-USR-09 | Deactivated user is logged out and cannot log in |
| AC-USR-10 | Last active Owner cannot be deactivated or demoted |
| AC-USR-11 | Five failed logins lock the account |
| AC-USR-12 | Sensitive actions demand re-authentication |
| AC-USR-13 | Recovery code and vendor token each work once and are audited |
| AC-USR-14 | Idle timeout ends session and clears state |

## 15. Test Scenarios (seed for doc 56)

Owner logs in → logs out → cashier logs in (sees only permitted modules) → attempts direct URL to settings (denied) → logs out → technician logs in (sees assigned work only) → attempts payment API (denied) → previous user data absent from browser state. Also: unauthorized API requests, session expiry, password change, user deactivation, role change mid-session, simultaneous login attempt superseding session.

## 16. Open Items

| ID | Item |
|---|---|
| UR-01 | Confirm session defaults (10 min idle, 12 h absolute) with the client |
| UR-02 | Confirm maker-checker default (off) |
| UR-03 | Decide whether Manager may view salary and audit log |
| UR-04 | Decide whether Cashier may create refunds directly or only request them |
