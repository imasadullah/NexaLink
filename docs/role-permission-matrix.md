# 12 — Role-Permission Matrix

| Field | Value |
|---|---|
| Document ID | DOC-12 |
| Version | 0.1 (Draft) |
| Date | 2026-11-18 |
| Covers original deliverable | #33 Role-Permission Matrix |
| Related | DOC-06 §4–§5 (model), DOC-11 (endpoint permissions) |
| Use | Source for the permission seed migration and default role mappings. The Owner can change non-protected mappings later. |

Legend: **✔** granted, scope ALL. **A** granted with ASSIGNED scope (only records assigned to the user's linked employee). **C** OWN_CREATED scope. **V** view/limited (explained in notes). **–** not granted.
Roles: **OWN** ISP Owner · **MGR** Manager · **INS** Installation Technician · **NET** Network Technician · **SUP** Customer Support · **CSH** Cashier / Accountant.

New permissions added here (to be applied to DOC-06 §5.2): `customer.import`, `approval.decide`, `payment.reverse.request`, `payment.refund.request`, `invoice.cancel.request`.

---

## 1. Permission Catalogue and Defaults

### 1.1 Dashboard and customers
| Permission | OWN | MGR | INS | NET | SUP | CSH | Notes |
|---|---|---|---|---|---|---|---|
| dashboard.view | ✔ | ✔ | ✔ | ✔ | ✔ | ✔ | Widgets are further filtered by other permissions |
| customer.view | ✔ | ✔ | A | A | ✔ | ✔ | Technicians see only customers of their assigned jobs |
| customer.create | ✔ | ✔ | – | – | ✔ | – | |
| customer.update | ✔ | ✔ | – | – | ✔ | – | |
| customer.delete | ✔ | ✔ | – | – | – | – | Archive. Hard delete only when no history |
| customer.import | ✔ | ✔ | – | – | – | – | |
| customer.document.view | ✔ | ✔ | – | – | – | – | Identity documents. SUP optional |
| customer.document.upload | ✔ | ✔ | – | – | ✔ | – | |
| connection.view | ✔ | ✔ | A | A | ✔ | ✔ | |
| connection.create | ✔ | ✔ | – | – | ✔ | – | |
| connection.update | ✔ | ✔ | – | – | – | – | |
| connection.suspend | ✔ | ✔ | – | – | – | – | |
| connection.reactivate | ✔ | ✔ | – | – | – | – | |
| connection.terminate | ✔ | ✔ | – | – | – | – | |
| connection.package_change | ✔ | ✔ | – | – | – | – | |

### 1.2 Employees, packages, charges
| Permission | OWN | MGR | INS | NET | SUP | CSH | Notes |
|---|---|---|---|---|---|---|---|
| employee.view | ✔ | ✔ | – | – | – | – | Without salary |
| employee.manage | ✔ | – | – | – | – | – | MGR optional |
| employee.salary.view | ✔ | – | – | – | – | – | |
| employee.document.view | ✔ | – | – | – | – | – | |
| employee.document.upload | ✔ | – | – | – | – | – | |
| package.view | ✔ | ✔ | – | – | ✔ | ✔ | |
| package.manage | ✔ | ✔ | – | – | – | – | |
| charge.view | ✔ | ✔ | V | – | ✔ | ✔ | INS can preview charges on own jobs |
| charge.manage | ✔ | ✔ | – | – | – | – | |

### 1.3 Installation
| Permission | OWN | MGR | INS | NET | SUP | CSH | Notes |
|---|---|---|---|---|---|---|---|
| installation.view | ✔ | ✔ | A | A | ✔ | – | NET sees assigned configuration jobs |
| installation.create | ✔ | ✔ | – | – | ✔ | – | |
| installation.assign | ✔ | ✔ | – | – | – | – | Also covers approval |
| installation.update | ✔ | ✔ | A | A | – | – | Work record, notes |
| installation.complete | ✔ | ✔ | A | A | – | – | |
| installation.cancel | ✔ | ✔ | – | – | – | – | |

### 1.4 Billing, payments, receipts
| Permission | OWN | MGR | INS | NET | SUP | CSH | Notes |
|---|---|---|---|---|---|---|---|
| billing.view | ✔ | ✔ | – | – | ✔ | ✔ | SUP view-only |
| billing.create | ✔ | ✔ | – | – | – | ✔ | One-time charges and manual invoices |
| billing.run | ✔ | ✔ | – | – | – | – | |
| billing.adjust | ✔ | ✔ | – | – | – | – | Credit notes |
| invoice.cancel | ✔ | ✔ | – | – | – | – | |
| invoice.cancel.request | ✔ | ✔ | – | – | – | ✔ | Creates approval request |
| billing.settings.manage | ✔ | – | – | – | – | – | Payment methods, taxes, billing settings |
| payment.view | ✔ | ✔ | – | – | V | ✔ | SUP sees balances and payment status, not proof |
| payment.create | ✔ | ✔ | – | – | – | ✔ | |
| payment.reverse | ✔ | ✔ | – | – | – | – | Direct execution |
| payment.reverse.request | ✔ | ✔ | – | – | – | ✔ | |
| payment.refund | ✔ | ✔ | – | – | – | – | |
| payment.refund.request | ✔ | ✔ | – | – | – | ✔ | |
| payment.proof.view | ✔ | ✔ | – | – | – | ✔ | |
| payment.proof.upload | ✔ | ✔ | – | – | – | ✔ | |
| payment.proof.override | ✔ | ✔ | – | – | – | – | Reason mandatory |
| payment.verify | ✔ | ✔ | – | – | – | – | Reserved for future workflow |
| ledger.view | ✔ | ✔ | – | – | V | ✔ | SUP: balance only |
| receipt.view | ✔ | ✔ | – | – | – | ✔ | |
| receipt.print | ✔ | ✔ | – | – | – | ✔ | |
| receipt.reprint | ✔ | ✔ | – | – | – | ✔ | Logged as duplicate |
| approval.decide | ✔ | ✔ | – | – | – | – | Requester cannot approve own request |

### 1.5 Complaints, communication
| Permission | OWN | MGR | INS | NET | SUP | CSH | Notes |
|---|---|---|---|---|---|---|---|
| complaint.view | ✔ | ✔ | A | A | ✔ | – | |
| complaint.create | ✔ | ✔ | – | – | ✔ | – | |
| complaint.assign | ✔ | ✔ | – | – | ✔ | – | |
| complaint.update | ✔ | ✔ | A | A | ✔ | – | |
| complaint.resolve | ✔ | ✔ | A | A | – | – | |
| complaint.close | ✔ | ✔ | – | – | ✔ | – | |
| complaint.reopen | ✔ | ✔ | – | – | – | – | |
| complaint.cancel | ✔ | ✔ | – | – | ✔ | – | |
| communication.view | ✔ | ✔ | – | – | ✔ | – | |
| communication.send | ✔ | ✔ | – | – | ✔ | – | |
| communication.manage | ✔ | ✔ | – | – | – | – | Templates and rules |
| communication.settings.manage | ✔ | – | – | – | – | – | WhatsApp credentials |

### 1.6 Network, inventory, expenses
| Permission | OWN | MGR | INS | NET | SUP | CSH | Notes |
|---|---|---|---|---|---|---|---|
| network.view | ✔ | ✔ | – | ✔ | ✔ | – | |
| network.manage | ✔ | ✔ | – | – | – | – | Zones |
| incident.create | ✔ | ✔ | – | ✔ | ✔ | – | |
| incident.update | ✔ | ✔ | – | A | – | – | |
| incident.resolve | ✔ | ✔ | – | A | – | – | |
| incident.notify | ✔ | ✔ | – | – | ✔ | – | Sends outage/restoration messages |
| inventory.view | ✔ | ✔ | V | V | – | – | Technicians see equipment relevant to their jobs |
| inventory.manage | ✔ | ✔ | – | – | – | – | Items and locations |
| inventory.transact | ✔ | ✔ | A | A | – | – | Stock out/returns for own jobs |
| inventory.adjust | ✔ | ✔ | – | – | – | – | |
| inventory.assign | ✔ | ✔ | A | A | – | – | |
| expense.view | ✔ | – | – | – | – | ✔ | Phase 2 |
| expense.create | ✔ | – | – | – | – | ✔ | Phase 2 |
| expense.manage | ✔ | – | – | – | – | – | Phase 2 |

### 1.7 Reports, attachments, settings
| Permission | OWN | MGR | INS | NET | SUP | CSH | Notes |
|---|---|---|---|---|---|---|---|
| reports.view | ✔ | ✔ | V | V | V | V | Each role sees only the report codes in §2 |
| reports.export | ✔ | ✔ | – | – | ✔ | ✔ | |
| reports.financial | ✔ | ✔ | – | – | – | ✔ | Financial report codes only |
| attachment.view | ✔ | ✔ | A | A | ✔ | ✔ | Always combined with parent/category permission |
| attachment.upload | ✔ | ✔ | A | A | ✔ | ✔ | Parent-specific rule applies |
| attachment.delete | ✔ | ✔ | – | – | – | – | Non-financial only |
| attachment.void | ✔ | ✔ | – | – | – | – | Financial attachments |
| attachment.settings.manage | ✔ | – | – | – | – | – | |
| settings.view | ✔ | ✔ | – | – | – | – | |
| settings.manage | ✔ | – | – | – | – | – | |
| settings.branding.manage | ✔ | – | – | – | – | – | |

### 1.8 Users, security, backup, license, system
| Permission | OWN | MGR | INS | NET | SUP | CSH | Notes |
|---|---|---|---|---|---|---|---|
| user.view | ✔ | – | – | – | – | – | |
| user.manage | ✔ | – | – | – | – | – | Protected for Owner |
| role.manage | ✔ | – | – | – | – | – | Protected for Owner |
| session.manage | ✔ | – | – | – | – | – | |
| audit.view | ✔ | – | – | – | – | – | MGR optional (UR-03) |
| backup.view | ✔ | ✔ | – | – | – | – | |
| backup.create | ✔ | – | – | – | – | – | |
| backup.restore | ✔ | – | – | – | – | – | Protected for Owner |
| backup.export | ✔ | – | – | – | – | – | |
| backup.settings.manage | ✔ | – | – | – | – | – | Protected for Owner |
| license.view | ✔ | – | – | – | – | – | |
| license.manage | ✔ | – | – | – | – | – | |
| system.health.view | ✔ | ✔ | – | – | – | – | |
| system.logs.view | ✔ | – | – | – | – | – | |

**Protected Owner permissions** (cannot be removed from the ISP Owner role): `user.manage`, `role.manage`, `backup.create`, `backup.restore`, `backup.settings.manage`, `settings.manage`, `license.manage`, `session.manage`.

## 2. Reports by Role (codes from DOC-11 §4.13)

| Report code | OWN | MGR | INS | NET | SUP | CSH |
|---|---|---|---|---|---|---|
| customer-list | ✔ | ✔ | – | – | ✔ | ✔ |
| active-connections, suspended-connections | ✔ | ✔ | – | – | ✔ | ✔ |
| new-installations | ✔ | ✔ | A | A | – | – |
| installation-charges | ✔ | ✔ | – | – | – | ✔ |
| monthly-billing, daily-collections, monthly-collections | ✔ | ✔ | – | – | – | ✔ |
| outstanding-payments, overdue-customers | ✔ | ✔ | – | – | ✔ (view) | ✔ |
| customer-ledger | ✔ | ✔ | – | – | – | ✔ |
| package-wise-customers, area-wise-customers | ✔ | ✔ | – | – | ✔ | – |
| complaint-summary | ✔ | ✔ | A | A | ✔ | – |
| technician-performance | ✔ | ✔ | own | own | – | – |
| incident-history | ✔ | ✔ | – | ✔ | ✔ | – |
| inventory-stock, equipment-assignment-history | ✔ | ✔ | – | – | – | – |
| whatsapp-delivery | ✔ | ✔ | – | – | ✔ | – |
| employee-list | ✔ | ✔ (no salary) | – | – | – | – |
| payments-without-proof, receipt-register | ✔ | ✔ | – | – | – | ✔ |
| attachment-storage, sensitive-document-access, backup-history, approval-history | ✔ | – | – | – | – | – |

## 3. Dashboard Widgets by Permission

| Widget | Needs | Shown to |
|---|---|---|
| Collections today / month | payment.view + reports.financial | OWN, MGR, CSH |
| Overdue customers | billing.view | OWN, MGR, CSH |
| Payments missing proof | payment.proof.view | OWN, MGR, CSH |
| Pending approvals | approval.decide | OWN, MGR |
| Active / suspended connections | connection.view | OWN, MGR, SUP |
| Open complaints | complaint.view | OWN, MGR, SUP, INS, NET (own) |
| My jobs | installation.view or complaint.view with scope A | INS, NET |
| Active incidents | network.view | OWN, MGR, NET, SUP |
| Message queue (failed/held) | communication.view | OWN, MGR, SUP |
| Low stock | inventory.view | OWN, MGR |
| Backup status, external copy age | backup.view | OWN, MGR |
| Disk space, license state | system.health.view / license.view | OWN (MGR health only) |

## 4. Rules for Role and Permission Management

1. Permissions are seeded. Users cannot create permission codes.
2. A user's effective set is the union of their roles. For the same permission, the broadest scope wins (ALL over ASSIGNED over OWN_CREATED).
3. A user cannot grant a permission they do not hold (Owner exempt) and cannot edit their own roles.
4. Dependencies are enforced when saving a role: granting a `*.create/update/...` permission requires the matching `*.view` permission. `payment.proof.upload` requires `payment.view`. `receipt.reprint` requires `receipt.print`. The UI auto-adds required permissions and warns.
5. Maker-checker: users with only a `.request` permission always create an approval request. Users with the direct permission execute immediately unless `payments.maker_checker_enabled` forces approval for everyone (the approver must still differ from the requester).
6. Role changes bump `role_version` for affected users so new permissions apply on the next request.
7. Seed mappings are versioned. A later release that adds a permission adds it to the Owner automatically and to other system roles only as stated in release notes.

## 5. Test Seeds

For each role: log in, request every endpoint in DOC-11 and assert allowed/denied per this matrix. Include scope tests (technician with scope A sees only assigned records through UI and API), `.request` flow tests, protected Owner permission tests, dependency enforcement tests, and permission escalation attempts.