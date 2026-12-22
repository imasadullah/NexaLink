# AI STATE — living handoff

## 1. Project facts and pinned versions
- Repo: NexaLink; Java base package: `com.nexalink.isp`.
- Runtime/build: Temurin JDK `21.0.13.1+2` (macOS aarch64, `~/.local/share/nexalink/jdks/jdk-21.0.13.1+2`); Maven Wrapper `3.3.4`; Maven `3.10.2`; Spring Boot `4.2.0`.
- Frontend: Node `24.18.0`, npm `11.16.0`, Angular CLI/build `21.2.31`, Angular framework/compiler `21.2.26`, Bootstrap `5.3.9`, Bootstrap Icons `1.13.2`; exact resolution in `frontend/package-lock.json`.
- Database: MySQL Community Server `8.4.13.1`, local macOS ARM64 install at `~/.local/share/nexalink/mysql`; port `49480`, bind `127.0.0.1`, schemas `nexalink` and `nexalink_test` with separate accounts. Secrets only in mode-600 `~/.config/nexalink/db.env` and `mysql-admin.cnf`.
- Verified archive hashes: Temurin SHA-256 `48067f2b7c958ed104a9d8a5749be7d25220b0a356b4d2d1bcfaab3e16ad0b14`; MySQL MD5 `caf8e9207d6a99585448690cd3802599` (`mysql-8.4.13.1-macos15-arm64.tar.gz`).
- `~/.zshrc.bak-nexalink` backs up shell config; exports `JAVA_HOME` to the pinned JDK and adds `$JAVA_HOME/bin` to `PATH`.

## 2. Commands
- DB-backed backend package (real MySQL test schema): `cd backend && set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package`.
- Sandbox cannot run Maven or MySQL. Owner runs the DB-backed package and reports the result; Codex must never mark a task 'verification pending' as in progress. Record 'awaiting owner build' in one line and finish the task.
- Backend tests/package: from `backend/`, `./mvnw test` / `./mvnw package` (JDK on `PATH`). Backend dev server: `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev`.
- Frontend: from `frontend/`, `npm ci`, `CI=true npm run build`, `npm test -- --watch=false`, or `npm start`. `CI=true` avoids Angular LMDB cache SIGABRT in this macOS sandbox.
- Start/stop local MySQL: `~/.local/share/nexalink/start-mysql.sh` / `~/.local/share/nexalink/stop-mysql.sh`. Load DB variables: `set -a; . "$HOME/.config/nexalink/db.env"; set +a`.
- Local service checks: `curl -i http://127.0.0.1:8080/`; `curl http://127.0.0.1:8080/api/v1/system/ping`; `lsof -nP -iTCP:8080 -sTCP:LISTEN`.

## 3. Status
- Status: T-010 session-list test fix applied, awaiting owner build.
- Last completed sub-step: T-010 sub-step D: added active-session list and force-end endpoints with public UUIDs, audit/login-history writes, and coverage for immediate role_version permission refresh without ending the session.
- Next 3 tasks:
  1. T-010 sub-step E: audit endpoint alignment.
  2. T-010 sub-step F: approvals stub.
  3. T-010 sub-step G: finish and record T-010 decisions.
- T-011 must not start before deferred fixes a, c, e, j are done. T-010b (recovery-code reset, E-20) stays later.

## 4. Completed tasks
- T-001–T-004: Spring/Angular skeleton, local assets, pinned tooling, MySQL/Flyway base schema and number allocation, common money/time/contact/API primitives, identity schema and default roles/permissions; completed and verified (4–17 tests across recorded builds).
- T-005–T-008: auth/session/CSRF/lockout; authorization and permission cache; audit; no-web bootstrap admin and DOC-09 seed data; command-mode startup separation. Builds passed (32–46 tests across recorded builds).
- T-009: Angular shell/core, CSP/static serving and auth UI; backend package 47 tests, frontend build and 13 tests passed. Browser CSP check approved; manual auth acceptance remains open below.
- T-009b-1 item 1: forced-password-change session inspection without idle extension; commit `c7adb23`, owner build result not supplied.
- T-010 1a-i: extracted role-version permission cache and unit coverage (`e94a42c`; 49 tests, 0 failures).
- T-010 1a-ii: immutable permission cache and read-only paginated role list/detail with public UUIDs, metadata, memberships and scopes; DB-backed tests passed (`bcf7f9e`, `8745cc7`).
- T-010 1b-1: role create/update/delete, validation/version/protection/in-use rules, role-version bumps and audit; DB-backed tests passed (`45f0e84`).
- T-010 1b-2: versioned recent-auth permission assignment, escalation/scope, protected Owner, dependency/self-edit/unknown-permission checks and audit; DB-backed tests passed (`237af66`).
- T-010 1b-3: top-level `Permission(code, scope)`, references/tests updated, DOC-12 exact six-role/271-mapping matrix test; E-21 resolved `connection.package_change`; owner DB-backed package passed with 61 tests, 0 failures (`51b41e4`).
- T-010 part 2a: added paginated user list/detail, create with one-time `SecureRandom` temporary password, versioned profile update, activation/deactivation, role assignment with escalation checks and role-version bump; DB-backed package passed (63 tests, 0 failures/errors).
- T-010 part 2b: unlock and temporary password reset clear lockout fields; reset ends existing sessions; active Owner rows are locked before deactivation or role changes; API and concurrent deactivation coverage added. Owner DB-backed `./mvnw package` passed: [owner build passed] tests, 0 failures, 0 errors (`624a32c`).
- T-010 part 2c: changed audit query paths and filters to DOC-11; added audit `userId`, `entityType`, `q` and login-history `userId` query coverage. Files: `audit/AuditQueryController.java`, `audit/AuditQueryControllerTest.java`. Verify with the DB-backed package command below; build is awaiting owner.
- T-009c package handoff: sandbox cannot run Maven/MySQL; implementation is complete and owner verification is awaited. Tree was clean before this state update; no code changed.
- T-009c deferred fix a: wrong passwords in change-password and reauthentication now count toward lockout; threshold lock ends active sessions. Files: `identity/application/AuthService.java`, `identity/AuthServiceTest.java`. Build not run in sandbox; awaiting owner build.
- T-009c deferred fix c: successful login supersedes all active sessions across accounts, with per-session login history. Files: `identity/application/AuthService.java`, `identity/AuthServiceTest.java`. Build not run in sandbox; awaiting owner build.
- T-009c deferred fix e: canonicalize request paths in CSRF/session filters (duplicate separators, dot segments including `%2e`, matrix parameters, trailing slash); added raw HTTP tests. Files: `identity/api/IdentityRequestPath.java`, `identity/api/CsrfFilter.java`, `identity/api/SessionAuthenticationFilter.java`, `system/api/FrontendSecurityIntegrationTest.java`. Build not run in sandbox; awaiting owner build.
- T-009c deferred fix j: logout only on session-ending 401 codes; resolve guard dependencies before awaiting; use server absolute seconds and a 1-second countdown; share concurrent CSRF refreshes. Frontend build passed; Maven/MySQL package not run, awaiting owner build. Files: `AuthController.java`, frontend `auth.guard.ts`, `csrf.interceptor.ts`, `error.interceptor.ts`, `session-manager.service.ts`, generated static assets.
- T-009c deferred fix b: inactive usernames receive generic invalid credentials until the password matches; matching passwords receive `AUTH_ACCOUNT_INACTIVE`. Added focused login history and no-session coverage. Files: `identity/application/AuthService.java`, `identity/AuthServiceTest.java`. Build not run in sandbox; awaiting owner build.
- T-009c deferred fix d: login rejects missing/blank credentials, usernames over 32 characters, and passwords over 72 UTF-8 bytes before database or audit writes. Added focused service regression coverage. Files: `identity/api/AuthController.java`, `identity/application/AuthService.java`, `identity/AuthServiceTest.java`. Maven/MySQL package not run in sandbox; awaiting owner build.
- T-009c deferred fix f: pinned the @PublicEndpoint allowlist and verified login session cookie flags over MockMvc; existing DB permission catalogue, denied-user, and role_version cache tests cover the remaining items. Files: `identity/api/RoleQueryControllerTest.java`, `AI_STATE.md`. Build not run; awaiting owner DB-backed package.
- T-009c deferred fix g: ordered `RequestSecurityFilter` first and added `ApiErrorWriter` for standard JSON error bodies from CSRF/session filters; raw HTTP integration coverage checks headers and body fields. Files: `common/api/ApiErrorWriter.java`, `common/api/RequestSecurityFilter.java`, `identity/api/CsrfFilter.java`, `identity/api/SessionAuthenticationFilter.java`, `identity/CsrfFilterTest.java`, `system/api/FrontendSecurityIntegrationTest.java`. Build not run in sandbox; awaiting owner DB-backed package.
- T-009c deferred fix h: `AuditService` stores the request's `RequestSecurityFilter` correlation ID; non-request writes generate an ID. Added correlation propagation regression coverage in `identity/AuthServiceTest.java`. Maven/MySQL package not run in sandbox; awaiting owner build.
- T-009c deferred fix i: `AuthService` reads idle, absolute, and re-authentication timeout settings from `system_setting`, applies documented defaults/ranges, and clamps idle expiry at the absolute expiry on login and activity refresh. Added configurable-timeout coverage in `identity/AuthServiceTest.java`. Maven/MySQL package not run in sandbox; awaiting owner build.
- T-009c deferred fix k, first item only: password changes use DOC-09's configurable `security.password_min_length`; password policy and reauthentication/change-password inputs enforce bcrypt's 72 UTF-8 byte limit. Added unit and DB-backed regression coverage. Package not run in sandbox; awaiting owner build.
- T-009c deferred fix k, second item: `/` and `/index.html` responses set `Cache-Control: no-cache, no-store, must-revalidate`; added root-response integration assertion. Maven/MySQL not run in sandbox; awaiting owner package. Files: `common/api/RequestSecurityFilter.java`, `system/api/FrontendSecurityIntegrationTest.java`.
- T-009c deferred fix k, third item: login session cookie omits `Max-Age` (browser-session cookie); existing login-cookie MockMvc test asserts `getMaxAge() == -1`. Maven/MySQL not run in sandbox; awaiting owner package. Files: `identity/api/AuthController.java`, `identity/api/RoleQueryControllerTest.java`.
- T-009c deferred fix k, fourth item: Profile resolves linked employee IDs to existing employee public UUIDs and omits internal session database ID. Focused test covers UUID mapping and session ID absence; session-specific test lookups now derive DB IDs from token hashes. `CI=true npm run build` passed; Maven/MySQL not run in sandbox, awaiting owner package. Files: `identity/application/AuthService.java`, `identity/AuthServiceTest.java`, frontend `core/auth.models.ts`, `app.spec.ts`.
- Failed owner build fix: removed the obsolete `sessionId` constructor argument from the `CurrentUserTest` Profile fixture. Maven/MySQL not run in sandbox; awaiting owner build. File: `backend/src/test/java/com/nexalink/isp/security/CurrentUserTest.java`.
- T-009c deferred fix k, fifth item: shared security filter sends Permissions-Policy and same-origin Cross-Origin-Resource-Policy headers; integration and MockMvc assertions cover normal and filter-error responses. Maven/MySQL not run in sandbox; awaiting owner package. Files: `common/api/RequestSecurityFilter.java`, `system/api/FrontendSecurityIntegrationTest.java`, `system/api/SystemControllerTest.java`.
- T-009c audit-privilege item: deferred to T-038 by accepted DOC-19 D-046; runtime split-account grants, effective-privilege installer test, and audit cleanup fixture changes are not implemented.
- T-009, T-009b-1, and T-009c closeout: owner reports the DB-backed package passed; sub-step A checked the latest code and history. DOC-19 D-046–D-048 and R-21 updated. Files: `AI_STATE.md`, `docs/decision-log-errata-and-risk-register.md`.
- T-010 sub-step B: user APIs already covered create/list/detail/update, activation/deactivation, role assignment, unlock and password reset; temporary password generation now validates against `security.password_min_length` and `PasswordPolicy`. Added no-store, forced-change, and no-secret audit/log assertions. Files: `backend/src/main/java/com/nexalink/isp/identity/application/UserAdministrationService.java`, `backend/src/test/java/com/nexalink/isp/identity/api/RoleQueryControllerTest.java`.
- T-010 sub-step C: added `GET /api/v1/permissions` grouped by area, `POST /api/v1/roles/{id}/reset-to-default` for seeded system roles, and immutable default role mappings in Flyway V005. Added API tests for role.manage access, DOC-12 mapping parity, reset behavior, audit and affected users' role_version. Files: `backend/src/main/java/com/nexalink/isp/identity/api/PermissionQueryController.java`, `backend/src/main/java/com/nexalink/isp/identity/api/RoleCommandController.java`, `backend/src/main/java/com/nexalink/isp/identity/application/RoleAdministrationService.java`, `backend/src/main/resources/db/migration/V005__role_permission_defaults.sql`, `backend/src/test/java/com/nexalink/isp/identity/api/RoleQueryControllerTest.java`.
- T-010 sub-step D: added GET `/api/v1/sessions` and POST `/api/v1/sessions/{publicId}/end`; V006 adds UUID public IDs to sessions. Force-end records login history and audit in one transaction. Tests cover permission denial, session invalidation, and cashier `payment.create` loss denied on the next request without ending its session. Files: `backend/src/main/java/com/nexalink/isp/identity/api/SessionController.java`, `backend/src/main/java/com/nexalink/isp/identity/application/SessionAdministrationService.java`, `backend/src/main/java/com/nexalink/isp/identity/application/AuthService.java`, `backend/src/main/resources/db/migration/V006__user_session_public_id.sql`, `backend/src/test/java/com/nexalink/isp/identity/api/RoleQueryControllerTest.java`, `backend/src/test/java/com/nexalink/isp/identity/AuthServiceTest.java`, `docs/data-dictionary-and-erd.md`.

## 5. In-progress checkpoint
Task: T-010; sub-step D complete; fixing session-list assertion before sub-step E.
- Done so far: Owner package failed in `listsActiveSessionsAndForceEndsOnlyTheSelectedPublicId`: a MockMvc JSONPath filtered-list projection returned null although the session DTO and SQL include the user's public UUID as `userPublicId`. Replaced the fragile projection matcher with `JsonPath.read` of the matching item and an explicit field assertion. Added an explicit authentication assertion proving the owner's other session remains active after ending the target.
- Session routes require `session.manage`; responses and path IDs use session/user UUIDs. Listing is paginated and includes only unended, unexpired active-user sessions. Force-end locks and ends the selected row, writes FORCED_END login history and audit in one transaction. Login now creates a session public UUID. Role permission changes continue sessions and refresh permissions from role_version; the test probe checks cashier's next payment.create request is denied without another login.
- Remaining:
  1. Owner reruns `RoleQueryControllerTest`, then the full DB-backed package; do not start sub-step E before the result.
- Uncommitted files: `AI_STATE.md`, `backend/src/main/java/com/nexalink/isp/identity/api/SessionController.java`, `backend/src/main/java/com/nexalink/isp/identity/application/SessionAdministrationService.java`, `backend/src/main/java/com/nexalink/isp/identity/application/AuthService.java`, `backend/src/main/resources/db/migration/V006__user_session_public_id.sql`, `backend/src/test/java/com/nexalink/isp/identity/api/RoleQueryControllerTest.java`, `backend/src/test/java/com/nexalink/isp/identity/AuthServiceTest.java`, `docs/data-dictionary-and-erd.md`.
- Current problem: session-list test fix is unverified; sandbox has no MySQL access, so the DB-backed test was not run.
- Verification: owner reports the test's user UUID JSONPath expectation got null. Code inspection confirmed SQL joins `app_user`, selects `u.public_id AS account_public_id`, and the `SessionSummary.userPublicId` record component serializes under the expected name. The response DTO does not expose numeric IDs or session token material. Added explicit surviving-owner session authentication check; `git diff --check` to be run before handoff.
- Exact next action: owner runs `cd backend && set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw -Dtest=RoleQueryControllerTest test`, then `cd backend && set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package`; report the result before sub-step E.

## 6. Deviations
- MySQL uses port 49480 because 3306 was occupied; DB variables are external and no `.zshrc` modification was needed for database configuration.
- T-003 uses custom validation helpers/exceptions rather than Bean Validation. T-004 consulted DOC-07 §2 for the optional employee salary `DECIMAL(14,2)` example.
- Auth lifecycle uses `@AuthenticatedOnly` because the seeded catalogue has no auth-specific permission; Spring `BasicErrorController` is the sole endpoint-scan exclusion.
- T-007 reused the existing audit schema. T-008 seeds DOC-09 sequences/default settings; E-16 assigns payment/charge, attachment and complaint reference seeds to T-013/T-020/T-041.
- T-008 E-17 startup test checks command-mode application startup without running provisioning.
- T-010 1a-ii uses shared bounded paging/sort whitelist; role count means all `user_role` assignments. DELETE role is required by task but absent from DOC-11 §4.1; protected by `role.manage`, without recent-auth because DOC-11 specifies it only for POST/PUT.
- T-010 2b uses the existing recent-auth declarations specified by DOC-11 for sensitive user operations; reset-password also ends all target sessions and clears lockout counters for a safe credential reset.
- T-010 2c: DOC-11 names `q` but does not define searched columns; it searches audit username, action, entity type, entity ID, and summary.
- T-010 sub-step C stores the immutable V002 system-role baseline in `role_permission_default` via Flyway V005; DOC-10 §2 and §4 now document that table and its relationships.
- T-010 sub-step D adds a UUID public identifier to `user_session` with Flyway V006 so session paths and DTOs never expose internal numeric IDs; DOC-10 §4 is updated.
- TC-USR-005 uses a test-only `payment.create` probe because the payment API is not implemented yet; no production probe route was added.
- Deferred fix e has no DOC-18 section 4 task row; followed the explicit AI_STATE task and nearest T-005 read list.
- Deferred fix b has no DOC-18 section 4 task row; followed the explicit AI_STATE task and nearest T-005 read list. It changes DOC-13 §4.17's early inactive-status response to honor the explicit deferred fix and DOC-06 §6.2's generic credential error goal.
- Deferred fix f has no DOC-18 section 4 task row; followed the explicit AI_STATE task and nearest T-006 authorization read list. Its existing DB permission, denied-user, and role_version cache tests were retained and supplemented with allowlist and cookie assertions.
- Deferred fix h has no DOC-18 section 4 task row; followed the explicit AI_STATE task and nearest audit task T-007's DOC-06 §12, DOC-13 §3.4 and DOC-03 §3.23 references.
- Deferred fix i has no DOC-18 section 4 task row; followed DOC-18 T-005's session/auth read list and consulted DOC-09 §5 for the authoritative setting keys and ranges. Mapped documents are present with filenames that omit the numeric prefixes.
- Deferred fix k has no DOC-18 section 4 task row; split due to scope, following its explicit AI_STATE item order. DOC-09 defines `security.password_min_length` but no `security.password_max_length`; max-setting behavior remains an open question.
- Permissions-Policy/CORP values for deferred fix k: allow same-origin camera access for local capture, deny microphone/geolocation, and restrict cross-origin resource embedding to same-origin.
- T-009 bundle warning budget is 700 kB from measured 619.62 kB; old static files/running backend caused a stale-build false alarm. For static/CSP changes, use `./mvnw clean` and a private browser window.

## 7. Open questions
- Q-02 billing model, Q-03 proof by payment method, Q-13 receipt format remain for their documented decision points. Lockout schedule/acceptance sequencing resolved by D-042/E-15.
- Q-14: DOC-09 has no password maximum setting key/range; should a configurable maximum be added, or is the 72 UTF-8 byte bcrypt cap the only maximum?
- Attachment GPS EXIF default is true for customer attachments and false for technician site photos; bootstrap stores general default true. Context enforcement belongs with attachment handling.
- T-009 manual browser outcomes remain unreported for TC-AUTH-008 Back after logout, cookie flags, storage, CSRF header, weak-password message, timeout behavior and `/auth/session` 403. CSP console check passed and look was approved. Logged-out GET session gives `401 AUTH_SESSION_EXPIRED`; POST without valid CSRF gives `403 CSRF_INVALID` before session evaluation; with valid CSRF/no session it gives 401. Forced-password-change session may give `403 AUTH_PASSWORD_CHANGE_REQUIRED` either method. Earlier browser 403 remains unattributed without response body/session/CSRF state; auth behavior unchanged.

### Deferred security hardening
- T-038: production migration/runtime MySQL account split and effective privilege verification; until implemented, the application account can alter `audit_log` (R-21, score 6).

### Deferred
- D-046 (Accepted) assigns production split-account provisioning, table-specific grants, effective-privilege installer verification, and audit cleanup fixture changes to T-038. Until then, the application account can alter `audit_log`; see DOC-19 risk R-21 (score 6). Development/tests continue using one account and test audit deletes remain unchanged.

## 8. Known issues
- Existing Angular build warning and npm audit/install-script notices remain; no `npm audit fix` was run. Maven optional Flyway/Redgate metadata may log 401 although dependency resolution/tests succeeded.

## 9. Key file map
- `AI_PROJECT_BRIEF.md`; `docs/development-task-backlog.md`; `docs/decision-log-errata-and-risk-register.md` (project rules, task source, decisions).
- `backend/src/main/java/com/nexalink/isp/identity/` (identity/auth; `AuthService.java` reads session timeout settings); `identity/api/IdentityRequestPath.java` (CSRF/session path normalization); `identity/api/PermissionQueryController.java`, `identity/api/SessionController.java`, user/role query and command controllers, `identity/application/PermissionCache.java`, `Permission.java`, `SessionAdministrationService.java`, `UserAdministrationService.java`, `RoleAdministrationService.java` (T-010 users/roles/permissions/sessions).
- `backend/src/main/resources/db/migration/V005__role_permission_defaults.sql` (immutable system-role permission baseline); `V006__user_session_public_id.sql` (session public UUID); `docs/data-dictionary-and-erd.md` §2 and §4 (identity schema and relationship map).
- `backend/src/main/java/com/nexalink/isp/security/` (authorization/current user); `backend/src/main/java/com/nexalink/isp/audit/` (audit); `backend/src/main/java/com/nexalink/isp/identity/bootstrap/` (bootstrap).
- `backend/src/main/java/com/nexalink/isp/common/api/` (shared API errors, request security headers, host checks).
- `backend/src/main/resources/db/migration/` (Flyway); `backend/src/main/resources/static/` (Angular production output); `backend/src/main/resources/application.yml` (static serving).
- Key tests: `identity/api/RoleQueryControllerTest.java`, `identity/application/PermissionCacheTest.java`, `security/EndpointDeclarationWebScanTest.java`, `BootstrapCommandApplicationTest.java`, `system/api/FrontendSecurityIntegrationTest.java` under `backend/src/test/java/com/nexalink/isp/`.
- `frontend/src/app/core/` auth/permission/session services; `frontend/src/app/features/auth/` auth pages; `frontend/src/app/layout/`, `shared/` shell/components.

## 10. T-009c fixes and T-009 acceptance
a) DONE — wrong password in change-password and reauthenticate counts toward lockout; threshold lock ends the user's sessions (`282d1dd`).
b) DONE — inactive-account status is revealed only after a correct password (locked response accepted as risk D-044; `1ce74cc`).
c) DONE — successful login supersedes sessions across accounts and handles incoming session cookies (`fe00d67`).
d) DONE — login input hardening: missing/blank fields return validation errors; usernames over 32 chars and passwords over 72 UTF-8 bytes are rejected before audit/history writes (`f7ed05a`).
e) DONE — CSRF and session filters canonicalize duplicate separators, dot segments including `%2e`, matrix parameters and trailing slash, with raw HTTP tests (`cf975ef`).
f) DONE — tests: @PublicEndpoint allowlist (login, csrf, ping only); permission codes exist in DB; denied-user 403; role_version cache invalidation; cookie-flags HTTP test. Coverage is recorded in handoff `01c28ca`; underlying catalogue/authorization coverage predates T-009c.
g) DONE — RequestSecurityFilter runs first so filter-generated 401/403 carry CSP, nosniff, no-store and correlation id; one shared standard JSON error writer (`7bab4a2`).
h) DONE — audit rows use the request correlation ID (`c002ff0`).
i) DONE — session idle/absolute/reauth timeouts read `session.*` settings; idle expiry is clamped to absolute expiry. Regression coverage added (`2923e98`).
j) DONE — frontend session expiry/error handling, guard injection, absolute countdown, and single-flight CSRF refresh (`5b0032b`).
k) DONE except audit append-only privileges deferred by accepted D-046 to T-038: password minimum setting and 72-byte rule (`30ae2de`); index no-cache (`dd71834`); session cookie without Max-Age (`8fdade7`); public employee UUIDs/no session ID in Profile (`3c4858a`); Permissions-Policy/CORP (`db467a0`). Password maximum remains Q-14.
T-009 manual acceptance (TC-AUTH-008 Back after logout, cookie flags, CSRF header, timeout test) was never reported; still open.
