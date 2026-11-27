# AI PROJECT BRIEF — ISP ERP (read this fully at the start of EVERY session)

This file is a short digest of the full documentation in `docs/`. If anything here conflicts with `docs/`, the `docs/` file wins; report the conflict in `AI_STATE.md`, do not guess.
Precedence if documents disagree: docs/19 errata > docs/09–13 > docs/01–08 > CR-001.

## 1. What we are building Project name: NexaLink.
A locally installed ISP Operations & Management System for ONE client laptop (Pakistan, PKR, time zone Asia/Karachi). Angular frontend served by a Spring Boot backend; local MySQL is the only authoritative database. Multiple staff accounts share one database, one active user at a time. No cloud, no server, no LAN access in this version.

## 2. Hard rules (never break)
1. **Backend enforces all permissions** (default deny). Hiding UI is cosmetic only. Permission codes and defaults are in docs/12.
2. **Never hard-delete or edit confirmed financial records** (invoices, payments, receipts, ledger, refunds). Correct with reversal / credit note / compensating entries (docs/13 §4).
3. **Money = exact decimal** (never float/double); in JSON, money is a string with 2 decimals. Timestamps stored in UTC; business dates in the business time zone. Use the injectable Clock, never call "now" directly.
4. **Store transaction-time prices** (unit price, quantity, tax, total) on every transaction.
5. **No Angular Material, no PrimeNG.** Bootstrap 5 CSS + custom components. Do not use Bootstrap JavaScript. All fonts and icons are bundled locally (no CDN).
6. **No JWT.** Server-side session: random opaque token, only its hash stored, HttpOnly + SameSite=Strict cookie, CSRF protection.
7. **No new dependencies** unless listed in docs/04 §12 or approved by the user. Ask first.
8. **No secrets, passwords or tokens** in code, logs, browser storage, test fixtures or commits.
9. **Browser storage never holds business data or files.** IndexedDB only for non-sensitive preferences.
10. **Schema changes only via versioned Flyway migrations.** Never edit a released migration; add a new one. Tables and columns follow docs/10.
11. **Attachments:** files on disk (never DB blobs), generated names, outside web root, served only through an authenticated permission-checked endpoint; financial attachments are voided, never deleted.
12. **Everything runs without internet** except WhatsApp and license validation.
13. Services bind to **localhost only**.
14. **Do not invent requirements.** If something is unclear or missing, write it under "Open questions" in `AI_STATE.md` and choose the safest minimal option, or ask.
15. **Tests use fake data only** and a real MySQL test instance (not an in-memory substitute).

## 3. Stack
Java (current LTS), Spring Boot (latest stable, pinned), Spring Web/Security/Data JPA/Validation, Flyway, MySQL 8.4 LTS, bcrypt (cost ≥ 12). Angular 21 (standalone components, lazy routes, Reactive Forms, signals + RxJS), Bootstrap 5 CSS, Bootstrap Icons. Tests: JUnit + Spring test; Angular unit tests.

## 4. Architecture
- Backend = modular monolith. Modules: identity, audit, settings, customers, catalog, employees, installations, billing, payments, attachments, complaints, network, inventory, communication, reports, backup, licensing, scheduler, system (structure in docs/13 §1).
- Layers per module: controller (HTTP + DTO validation + permission declaration) → application service (use case, transaction, authorization, audit) → domain → repository. Integration adapters (WhatsApp, license, filesystem, mysqldump) sit behind interfaces with fake implementations for tests.
- **Never return entities from APIs; use DTOs.** A module does not read another module's tables directly; it calls that module's service.
- API base path `/api/v1`, identifiers are `publicId` (UUID), pagination on every list (page size capped), standard error body with error codes (docs/11). `Idempotency-Key` on payment, refund, reversal, cancel, credit note and manual billing run.
- Financial algorithms (payment, allocation, reversal, refund, billing, proration, reconciliation, receipt numbering) must follow docs/13 §4 exactly, including lock order and ledger entries.
- Scheduler: persistent job table, idempotent jobs, catch-up after the laptop was off. Outbox pattern for WhatsApp.
- Frontend: feature folders lazy-loaded; shared UI components; HTTP interceptors (CSRF, errors, session expiry); permission directive + route guards; clear all user state on logout/timeout (docs/14).

## 5. Conventions
- DB: InnoDB, utf8mb4, snake_case singular table names, internal BIGINT PK + `public_id` UUID for API exposure, `created_at/by`, `updated_at/by`, `version` (optimistic lock) on mutable tables, append-only tables have no update/delete. Business numbers (invoice, receipt, customer code…) come from `number_sequence` (row-locked, gapless).
- Permission codes: `area.action` (docs/12). Every endpoint declares its permission; a test must fail if one does not.
- Java packages: `<base>.isp.<module>.{api,application,domain,repository,integration}` (confirm base package in `AI_STATE.md`).
- Names: classes PascalCase, methods/vars camelCase, REST paths kebab-case plural nouns, JSON fields camelCase.
- Angular: `src/app/features/<feature>`, `src/app/shared`, `src/app/core`, `src/app/layout`.
- Tests are required for: permission checks, financial logic, idempotency, validation rules, migrations. Prefer small focused tests.
- Commit messages: `T-<id>: short description`.

## 6. How to work (process rules)
1. Read this brief and `AI_STATE.md` first. Read only the doc sections the task names (the "Read" column in docs/18 for backlog tasks).
2. Do exactly the task given. No extra features, no refactors outside the task, no renaming unrelated files.
3. Work in small steps. After each completed sub-step, update `AI_STATE.md` "In-progress checkpoint".
4. Run the build and tests before declaring done. Report real results, never claim a test passed if not run.
5. If you cannot run something, say so plainly and give the exact command for the user to run.
6. At the end, update `AI_STATE.md` (done, deviations, open questions, next task, commands).
7. If a requirement is missing, ambiguous, or conflicts with a hard rule, stop that part and ask in the reply and in `AI_STATE.md` instead of guessing.

## 7. Where to find detail (open only what the task names)
Documents are in docs/. References like DOC-06 or "docs/13" mean these files:
DOC-01 docs/project-charter.md · DOC-02 docs/business-requirements-document.md · DOC-03 docs/software-requirements-specification.md · DOC-04 docs/system-architecture-document.md · DOC-05 docs/single-laptop-deployment-architecture.md · DOC-06 docs/user-and-role-management-specification.md · DOC-07 docs/database-design-plan.md · DOC-08 docs/backup-and-restore-architecture.md · DOC-09 docs/reference-data-validation-and-status-models.md · DOC-10 docs/data-dictionary-and-erd.md · DOC-11 docs/api-specification.md · DOC-12 docs/role-permission-matrix.md · DOC-13 docs/backend-implementation-guide.md · DOC-14 docs/frontend-and-ux-specification.md · DOC-15 docs/security-and-data-protection.md · DOC-16 docs/licensing-and-integration-specification.md · DOC-17 docs/test-strategy-and-test-catalogue.md · DOC-18 docs/development-task-backlog.md (source of tasks) · DOC-19 docs/decision-log-errata-and-risk-register.md · CR-001 docs/CR-001_Attachments_and_Payment_Receipts.md.
Precedence if documents disagree: DOC-19 > DOC-09 to DOC-13 > DOC-01 to DOC-08 > CR-001.
