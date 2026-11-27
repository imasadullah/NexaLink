# 14 — Frontend and UI/UX Specification

| Field | Value |
|---|---|
| Document ID | DOC-14 |
| Version | 0.1 (Draft) |
| Date | 2026-11-18 |
| Covers original deliverables | #11 Frontend Architecture, #39 Sitemap, #40 Navigation and Sidebar, #41 Design System, #42 Screen Inventory, #43 Screen-wise Specs, #44 Dashboard Layout, #45 Form and Table Guidelines, #46 User Workflows |
| Related | DOC-04 §4, DOC-06 §7 and §11, DOC-11 (API), DOC-12 (permissions) |
| Rules | Angular 21, Bootstrap 5 **CSS only** (no Bootstrap JavaScript), custom components, no Angular Material, no PrimeNG. |

---

## 1. Frontend Architecture

### 1.1 Folder structure
```
frontend/src/app/
  core/        auth service, session manager, api client, interceptors, guards, permission service,
               error handling, toast service, config, i18n helpers, time helpers
  shared/      ui components, directives, pipes, validators, models
  layout/      shell, sidebar, topbar, breadcrumbs
  features/
    auth/ dashboard/ customers/ connections/ catalog/ employees/ installations/
    billing/ payments/ receipts/ complaints/ network/ inventory/ communication/
    reports/ settings/ admin/ (users, roles, audit) backup/ system/ license/
```
Each feature has lazy-loaded routes, its own API service, models and components. Standalone components only.

### 1.2 Core services
| Service | Responsibility |
|---|---|
| `AuthService` | Login, logout, current user, permissions (signal), forced password change, reauthenticate |
| `SessionManager` | Polls `/auth/session` (no idle refresh), shows the timeout warning, forces logout on expiry, clears state |
| `PermissionService` | `has(code)`, `scope(code)`; used by guards and the directive |
| `ApiClient` | Base URL, JSON handling, money as strings, standard error parsing |
| Interceptors | CSRF header, credentials, error normalization (401 → login, 403 reauth → prompt, 503 → maintenance page), loading indicator, correlation ID display |
| `ToastService`, `ConfirmService` | Notifications and confirmation dialogs |
| `ClearStateService` | Resets every feature store, caches, blob URLs, form drafts; called on logout/timeout |

### 1.3 Security behavior
- Route guard checks login and permission. Unauthorized access shows a "not permitted" page. This is a convenience; the backend decides.
- `*appHasPermission` directive and `PermissionService` hide menu items, tabs, buttons and widgets.
- No token or password in browser storage. Cookies are handled by the browser.
- Logout/timeout: call the backend, run `ClearStateService`, navigate to login, replace history so Back does not reveal pages.
- Sensitive previews (identity documents) open in a modal, are not cached (`no-store`), and the blob URL is revoked on close.
- Warn before leaving a form with unsaved changes. On session timeout unsaved drafts are discarded (the warning says so).

### 1.4 Offline and PWA
Service worker caches the app shell only (HTML, JS, CSS, icons). API responses are never cached. If the backend is unreachable, show a clear "Service unavailable. Retrying…" state, keep the form open, retry. IndexedDB is limited to non-sensitive preferences (column choices, page size).

### 1.5 State
Signals for local/UI state, RxJS for streams. Feature services hold read-only copies fetched from the server; the server is authoritative. No global store library.

## 2. Design System

### 2.1 Tokens (CSS variables on top of Bootstrap 5)
| Token | Value (initial) |
|---|---|
| Primary | `#1f6feb` (blue) |
| Success / Warning / Danger / Info | Bootstrap defaults adjusted for contrast |
| Neutral surface | `#f6f8fa`, cards `#ffffff`, border `#d0d7de` |
| Font | System UI stack. Urdu-capable fallback font for Urdu text (Noto Nastaliq Urdu or similar, bundled locally, not from the internet) |
| Base size | 14 px for tables, 16 px for forms and body |
| Spacing | Bootstrap scale (4/8/16/24/32) |
| Radius | 6 px |
| Density | Compact tables (row 36–40 px) |

All fonts and icons are bundled locally (no CDN) because the app must work offline.

### 2.2 Reusable components (all custom)
| Component | Notes |
|---|---|
| `PageHeader` | Title, breadcrumb, primary action |
| `FilterPanel` | Search box, filters, "clear", saved view of last filters per screen |
| `DataTable` | Server-side pagination, sorting, column visibility, row actions, loading and empty states |
| `Pagination` | Page size selector (10/20/50/100) |
| `StatusBadge` | Maps status enums to colors and icons (never color alone) |
| `FormField` | Label, input, hint, error text, required marker |
| `MoneyInput`, `PhoneInput`, `CnicInput`, `DateInput` | Masking and validation per DOC-09, money kept as string |
| `ConfirmDialog` | Destructive/irreversible confirmations, optional typed phrase |
| `ReauthDialog` | Password prompt for sensitive actions |
| `Toast` | Success/error/info, auto-dismiss, accessible |
| `LoadingState`, `EmptyState`, `ErrorState` | Consistent placeholders |
| `FileUploader` | Drag-drop, paste from clipboard, camera capture, preview, progress, per-file validation (DOC-09 §2.6) |
| `AttachmentGallery` | Thumbnails, viewer with zoom/rotate, PDF viewer, void/delete actions by permission |
| `DateRangeFilter` | Presets (today, this month, last month) |
| `CustomerSelector`, `EmployeeSelector`, `PackageSelector`, `ZoneSelector`, `InvoiceSelector` | Type-ahead with server search |
| `Modal`, `Tabs`, `Dropdown`, `Tooltip`, `Stepper` | Own implementations on Bootstrap CSS |
| `PrintArea` | Print-friendly styles for receipts and reports |
| `KpiCard`, `Chart` | Dashboard widgets (one lightweight chart library) |

### 2.3 Layout
Left sidebar (collapsible, grouped, icons plus labels), top bar (business name, global customer search, active user menu with Switch user / Change password / Logout, backup/license/disk alert indicators for the Owner), content area with breadcrumbs. Laptop-first. Tablet layout collapses the sidebar. Minimum width 1024 px for full layout.

## 3. Sitemap and Navigation

Menu items appear only if the user holds at least one relevant view permission (DOC-12).

| Group | Item | Route | Needs |
|---|---|---|---|
| — | Dashboard | `/dashboard` | dashboard.view |
| Customers | Customers | `/customers` | customer.view |
| | Connections | `/connections` | connection.view |
| | Import customers | `/customers/import` | customer.import |
| Work | Installations | `/installations` | installation.view |
| | Complaints | `/complaints` | complaint.view |
| | My Jobs (technicians) | `/my-jobs` | installation.view or complaint.view (scope A) |
| Billing | Invoices | `/billing/invoices` | billing.view |
| | Billing runs | `/billing/runs` | billing.view |
| | Payments | `/payments` | payment.view |
| | Record payment | `/payments/new` | payment.create |
| | Receipts | `/receipts` | receipt.view |
| | Refunds and credit notes | `/billing/adjustments` | payment.view |
| | Approvals | `/approvals` | approval.decide |
| Network | Zones | `/network/zones` | network.view |
| | Incidents | `/network/incidents` | network.view |
| Inventory | Items and stock | `/inventory/stock` | inventory.view |
| | Equipment units | `/inventory/units` | inventory.view |
| | Transactions | `/inventory/transactions` | inventory.view |
| Communication | Message queue | `/communication/queue` | communication.view |
| | Templates and rules | `/communication/templates` | communication.view |
| | Send message | `/communication/send` | communication.send |
| Catalogue | Packages | `/catalog/packages` | package.view |
| | Charges and taxes | `/catalog/charges` | charge.view |
| People | Employees | `/employees` | employee.view |
| Reports | Reports | `/reports` | reports.view |
| Administration | Users | `/admin/users` | user.view |
| | Roles | `/admin/roles` | user.view |
| | Audit and login history | `/admin/audit` | audit.view |
| | Settings | `/settings/*` | settings.view |
| | Backup & Restore | `/backup` | backup.view |
| | System health | `/system/health` | system.health.view |
| | License | `/license` | license.view |
| — | Profile, change password | `/profile` | any logged-in user |

## 4. Screen Inventory and Key Specifications

### 4.1 Authentication
| Screen | Route | Purpose and key behavior |
|---|---|---|
| Login | `/login` | Username, password. Generic error. Locked message after lock. Link to "Forgot password?" (recovery code / vendor token). If not initialized: setup message or "Restore existing business" |
| Forced password change | `/change-password` | Shown when `mustChangePassword`. Strength hints from policy |
| Session warning dialog | overlay | 60 seconds before idle expiry: "Stay signed in" (refreshes) or "Sign out" |
| Switch user | menu | Logs out then shows login |
| Recovery | `/recover` | Recovery code or vendor token flow |

### 4.2 Dashboards (DOC-12 §3)
| Role | Widgets (top to bottom) |
|---|---|
| Owner | KPI row: collections today/month, overdue total, active connections, open complaints. Alerts strip: backup age, external copy age, disk space, license, failed messages. Charts: collections last 30 days, new connections last 6 months. Lists: pending approvals, active incidents, payments missing proof |
| Manager | Pending approvals, installations awaiting approval/assignment, open complaints by priority, collections, overdue, active incidents |
| Technician | My jobs today (installations and complaints), status chips, next scheduled, recent history |
| Support | Open complaints, customer quick search, message queue failures, active incidents |
| Cashier | Collections today, payments missing proof, overdue list, recent receipts, quick "Record payment" button |

### 4.3 Customers
| Screen | Notes |
|---|---|
| Customer list | Filters: search (name, code, phone, CNIC), status, type, zone, package, has balance, overdue. Columns: code, name, phone, connections, balance, status. Row click → profile |
| Customer form | Create/edit. Fields per DOC-09 §2.1. "WhatsApp same as contact" toggle. Opt-in checkbox with source. Duplicate warnings inline with "Continue anyway" |
| Customer profile | Header: name, code, status, balance badge, quick actions (Record payment, Add connection, New complaint, Send message). Tabs: Overview, Connections, Charges, Invoices, Payments, Complaints, Installations, Messages, Documents (restricted), Activity History |
| Customer import | Upload → validate → error report → commit. Template download |
| Connection list/detail | Status actions with reason dialogs, package change, history, services, equipment |

### 4.4 Billing, payments, receipts
| Screen | Notes |
|---|---|
| Invoices list | Filters per DOC-11 §4.6. Status badges, overdue flag |
| Invoice detail | Lines, allocations, credit notes, attachments, actions (PDF, credit note, cancel). Cancel needs reason and re-auth |
| Billing runs | List with counts. "Preview" and "Run billing for period" dialogs. Error details per connection |
| Payments list | Filters incl. "Proof missing". Proof icon column |
| **Record payment** | See §5.1 |
| Payment detail | Amount, method, reference, allocations, proof gallery, receipt link/print/reprint, reverse (reason + re-auth), upload more proof |
| Receipts register | List, filter, reprint (duplicate label), PDF |
| Refunds / credit notes | Create with reason, proof upload |
| Approvals | Pending list with requester, type, reason. Approve/reject with reason and re-auth |

### 4.5 Operations
| Screen | Notes |
|---|---|
| Installations list/detail | Workflow stepper (Requested → … → Completed). Actions per status and permission. Tabs: Details, Charges, Assignments, Work record (cable length, equipment with serials, remarks), Photos & files, History. "Complete" shows a checklist (config verified, cable length, equipment) |
| My jobs | Cards for assigned installations/complaints with next action buttons |
| Complaints list/detail | Priority and status badges, assignment dialog, resolution dialog (remarks required), history timeline, photos |
| Zones | Simple CRUD list |
| Incidents list/detail | Create dialog with scope (all, zones, areas, selected). Shows affected counts (opted-in, no WhatsApp). Buttons: Notify outage, Resolve (with restoration time and "notify restoration"), Cancel |
| Inventory | Stock table with low-stock highlight. Transaction dialog (stock in/out/adjust/assign/return/damaged). Serial list. Customer equipment history |
| Employees | List/form. Salary field hidden without permission. Documents tab restricted |
| Catalogue | Packages with price history and "new price from date" action. Charge types with rates. Taxes. Additional services |

### 4.6 Communication
| Screen | Notes |
|---|---|
| Message queue | Filters by status/purpose. Row actions retry, cancel, release (HELD). Status explanation text. Banner when offline or credentials missing |
| Templates and rules | Template editor with placeholder picker and live preview (Urdu-safe). Provider approval status. Rules list with offsets |
| Send message | Select customer(s) or a group, pick template, preview, confirm count with opt-in/no-number exclusions |
| WhatsApp settings | In Settings. Token is write-only ("••• saved") with "Send test" |

### 4.7 Reports
Report catalogue (grouped), parameter panel (date range, filters), result table with pagination, totals row where relevant, Export (Excel/PDF) and Print buttons. Large exports show a progress toast and a download link.

### 4.8 Administration
| Screen | Notes |
|---|---|
| Users | List, create/edit, activate/deactivate, reset password (shows temporary password once in a copy-friendly dialog), unlock, roles, link employee |
| Roles | Role list, permission picker grouped by area with search, scope selector (All / Assigned / Own) for scoped permissions, dependency hints, "reset to default" for system roles |
| Audit and login history | Filters and detail drawer |
| Settings | Tabs: Business, Billing, Payments and receipts, Numbering, Attachments, Security and sessions, Communication, Branding |
| Profile | Name, phone, change password, recovery code regeneration (Owner) |

### 4.9 Backup, system, license
| Screen | Notes |
|---|---|
| Backup & Restore | Status cards, Backup now, History table (type, date, size, verification, locations), Verify, Schedule and retention form, Destinations (external drive path with test), Recovery Kit setup/regenerate, Restore wizard, Rollback panel (after restore). See §5.3 |
| System health | Cards per check with status color and text, last updated, refresh |
| License | State, plan, expiry, grace, deployment ID, Activate/Validate buttons |
| Maintenance page | Full-screen message with progress during restore/upgrade |

## 5. Key Workflows

### 5.1 Record payment (target ≤ 5 steps)
1. Search/select customer (type-ahead; selected customer shows balance, credit, overdue, open invoices).
2. Enter amount (default suggestion: total outstanding; "Pay oldest first" shown).
3. Choose method (cash, bank, wallet, other). Non-cash reveals reference, date-time, sender last-4 and **proof uploader** (required when the method requires it; paste screenshot works).
4. Review allocation preview (auto by default, editable with permission). Remarks optional.
5. Confirm. On success: receipt panel with **Print**, **Download PDF**, **New payment**. Duplicate warnings appear before confirm with "Continue anyway".
Error states: missing proof (inline, with override link only for `payment.proof.override` holders asking for a reason), validation messages, network failure (form stays, retry with the same idempotency key).

### 5.2 Customer registration to first bill
Customer form → add connection (address, package, zone) → create installation request → manager approves/assigns → technician work record → complete (activates, creates installation invoice) → record payment → receipt.

### 5.3 Backup and restore
Backup: Backup now → progress → result with verification status and external copy status. Restore wizard: 1 choose backup (details, verification, warning that newer data will be lost) → 2 provide Recovery Kit file and passphrase → 3 type confirmation phrase and re-authenticate → 4 progress (safety backup, maintenance, validate, stage, verify, switch) → 5 post-restore checklist (set sequence numbers, review held messages, billing resume confirmation, reconciliation report) → done. Rollback available for the retention window.

### 5.4 Outage
Create incident → review affected counts → Notify outage → technician updates → Resolve with restoration time → optional restoration message.

### 5.5 User switching
Menu → Switch user → logout → login screen → next user. No auto-fill, no remembered usernames.

## 6. Form Guidelines
- Labels above fields. Required fields marked. Help text under the field.
- Validate on blur and on submit. Show the first error in a summary and focus it. Messages in plain language (DOC-09 rules).
- Disable the submit button while saving. Prevent double submit (idempotency keys on money actions).
- Sensible defaults. Remember the last used payment method per user session only.
- Dates use a date picker plus typed entry. Business dates displayed `DD-MM-YYYY`. Money shown with thousands separators and 2 decimals, prefixed by currency code `PKR`.
- Reason dialogs: required text 5–500 characters with counter.
- Never clear a form on server error.

## 7. Table Guidelines
- Server-side pagination, sorting, filtering. Default page size 20. Row count visible.
- Sticky header. Compact rows. Numeric columns right-aligned. Status as badge with text.
- Row actions in a kebab menu, primary action visible. Bulk actions only where defined.
- Empty state explains what to do next. Loading state keeps layout stable.
- Column visibility per user stored in IndexedDB (non-sensitive).
- Export respects current filters.

## 8. Accessibility and Usability
Keyboard navigable, visible focus, labels bound to inputs, ARIA roles for dialogs and toasts, color never the only signal, minimum contrast AA, large click targets for cashier workflows, short and direct wording for non-technical users.

## 9. Printing
Receipt templates: A4 and thermal 80/58 mm with business logo, address, receipt number, date-time, customer, connection, allocations, method, reference, amount, balance after, cashier, footer text, "DUPLICATE COPY" watermark when applicable. Invoice template: A4. Statement and reports: print stylesheet with repeated headers. Use server PDFs for exact layout; browser print for quick prints.

## 10. Localization
UI text English in v1, translation-ready (message keys). Unicode Urdu supported in names, addresses, templates and receipts. RTL layout for Urdu text blocks only; full RTL UI is a later change request.

## 11. Frontend Definition of Done
Matches DOC-11 contracts; permission directive and guards in place; session and state clearing verified; forms follow §6; tables follow §7; no Bootstrap JavaScript; no new dependencies without approval; unit tests for services and key components; manual test of the happy path and one error path; `AI_STATE.md` updated.