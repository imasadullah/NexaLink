# AI STATE — living handoff

## 1. Project facts and pinned versions
- Repo root: NexaLink; base Java package: `com.nexalink.isp` (T-001).
- Runtime/build pins: Temurin JDK `21.0.13.1+2` (macOS aarch64, installed at `~/.local/share/nexalink/jdks/jdk-21.0.13.1+2`); Maven Wrapper `3.3.4`; Maven distribution `3.10.2`; Spring Boot `4.2.0`.
- Frontend pins: Node `24.18.0`, npm `11.16.0` (already installed); Angular CLI/build `21.2.31`; Angular framework/compiler `21.2.26`; Bootstrap `5.3.9`; Bootstrap Icons `1.13.2`. Exact packages and full transitive resolution are recorded in `frontend/package-lock.json`.
- Database pin for T-002: MySQL Community Server `8.4.13.1` (macOS 15 ARM64 compressed TAR); installed under `~/.local/share/nexalink/mysql` after checking MySQL's official download listing and release notes.
- Official version sources: [Temurin release](https://github.com/adoptium/temurin21-binaries/releases/tag/jdk-21.0.13.1%2B2), [Adoptium support](https://adoptium.net/support), [Spring Boot releases](https://github.com/spring-projects/spring-boot/releases), [Spring Boot requirements](https://docs.spring.io/spring-boot/system-requirements.html), [Maven release history](https://maven.apache.org/docs/history.html), [Maven Wrapper releases](https://github.com/apache/maven-wrapper/releases), [Angular compatibility](https://angular.dev/reference/versions), [Angular CLI npm](https://www.npmjs.com/package/@angular/cli), [Bootstrap npm](https://www.npmjs.com/package/bootstrap), [Bootstrap Icons npm](https://www.npmjs.com/package/bootstrap-icons), [MySQL 8.4 release notes](https://dev.mysql.com/doc/relnotes/mysql/8.4/en/).
- Temurin archive SHA-256 matched Adoptium's official sidecar: `48067f2b7c958ed104a9d8a5749be7d25220b0a356b4d2d1bcfaab3e16ad0b14`.
- MySQL archive MD5 matched MySQL's official download page: `caf8e9207d6a99585448690cd3802599`; archive: `mysql-8.4.13.1-macos15-arm64.tar.gz`.
- `~/.zshrc` backup: `~/.zshrc.bak-nexalink`. Added exactly:
  `export JAVA_HOME="$HOME/.local/share/nexalink/jdks/jdk-21.0.13.1+2/Contents/Home"`
  `export PATH="$JAVA_HOME/bin:$PATH"`

## 2. Commands
- JDK architecture check: `uname -m` → `arm64`.
- JDK download: `curl -fsSL -D /tmp/nexalink-adoptium.headers 'https://api.adoptium.net/v3/binary/latest/21/ga/mac/aarch64/jdk/hotspot/normal/eclipse' -o /tmp/nexalink-temurin-jdk.tar.gz`.
- JDK checksum sidecar: `curl -fsSL 'https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/OpenJDK21U-jdk_aarch64_mac_hotspot_21.0.13.1_2.tar.gz.sha256.txt'`; verify with `shasum -a 256 /tmp/nexalink-temurin-jdk.tar.gz`.
- JDK install: `mkdir -p "$HOME/.local/share/nexalink/jdks" && tar -xzf /tmp/nexalink-temurin-jdk.tar.gz -C "$HOME/.local/share/nexalink/jdks"`; back up rc with `cp "$HOME/.zshrc" "$HOME/.zshrc.bak-nexalink"`, then add the two exports above.
- Frontend install/verify: from `frontend/`, `npm ci`, `CI=true npm run build`, `npm test -- --watch=false`. `CI=true` bypasses the Angular LMDB persistent-cache SIGABRT in this macOS sandbox.
- Scaffold/package setup used: `npx --yes @angular/cli@21.2.31 new frontend --skip-git --package-manager npm --style css --routing --ssr=false`; `npm install --save-exact bootstrap@5.3.9 bootstrap-icons@1.13.2`; `npm install --save-exact @angular/common@21.2.26 @angular/compiler@21.2.26 @angular/core@21.2.26 @angular/forms@21.2.26 @angular/platform-browser@21.2.26 @angular/router@21.2.26 @angular/compiler-cli@21.2.26 @angular/build@21.2.31 @angular/cli@21.2.31`.
- Backend test/package: from `backend/`, `./mvnw test` and `./mvnw package` (JDK must be on `PATH`).
- T-002 DB-backed package command: from `backend/`, `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package` (uses the real MySQL test schema).
- Backend run: from `backend/`, `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev`; stop with Ctrl-C.
- Local verification: `curl -i http://127.0.0.1:8080/`; `curl http://127.0.0.1:8080/api/v1/system/ping`; `lsof -nP -iTCP:8080 -sTCP:LISTEN`.
- Frontend dev server: from `frontend/`, `npm start`.
- MySQL 8.4.13.1 local instance: port `49480` (3306 was occupied when configured), bind `127.0.0.1`; schemas `nexalink` and `nexalink_test`, each with a separate schema-scoped account. Secrets are only in `~/.config/nexalink/db.env` and `~/.config/nexalink/mysql-admin.cnf` (mode 600).
- Start/stop MySQL: `~/.local/share/nexalink/start-mysql.sh`; `~/.local/share/nexalink/stop-mysql.sh`.
- Load local DB variables for a shell: `set -a; . "$HOME/.config/nexalink/db.env"; set +a`.

## 3. Status
- Current phase: P0 Foundation.
- Last completed task: T-010 part 1a-i (permission cache extraction), committed as `e94a42c`; owner verified `./mvnw package` with 49 tests, 0 failures, BUILD SUCCESS.
- Last completed task: T-010 part 1a-ii read-only role list/get API; implementation and tests in `bcf7f9e`/`8745cc7`; owner verified DB-backed `./mvnw package`, all tests passed (count not provided).
- Last completed task: T-010 part 1b-1 role create/update/delete; owner verified DB-backed `./mvnw package`, all tests passed, committed as `45f0e84`.
- Last completed task: T-010 part 1b-2 role permission assignment; owner verified DB-backed `./mvnw package`, all tests passed, committed as `237af66`.
- In progress: T-010 part 1b-3 Permission record extraction and DOC-12 matrix test; implementation complete, owner build verification pending.
- Next 3 tasks: (1) T-010 part 2 (users, sessions, last-Owner lock, temporary passwords, unlock/reset, audit endpoint alignment); (2) T-009c deferred security fixes (section 10); (3) T-011, which must wait until deferred fixes a, c, e, j (section 10) are done.

## 4. Completed tasks
- T-001 — Spring Boot/Angular skeleton, loopback service, local Bootstrap assets, Maven Wrapper, pinned versions and corrected DOC map; files under `backend/`, `frontend/`, `.gitignore`, `AI_PROJECT_BRIEF.md`, `docs/decision-log-errata-and-risk-register.md`.
- T-002 — MySQL 8.4.13.1 local installation, env-based JDBC, Flyway V001 base schema, and transactional number allocation; files under `backend/src/main/`, `backend/src/test/`, `backend/pom.xml`, plus local configuration/scripts outside the repo. `./mvnw package` passed with 4 tests against real MySQL.
- T-003 — exact Money, injectable Asia/Karachi BusinessTime, phone/CNIC normalization, standard API errors, correlation/security headers, loopback Host validation, and bounded/whitelisted paging parameters; common API tests. `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package` passed with 16 tests against real MySQL.
- T-004 — V002 identity/security schema, 6 default roles, 103 permissions and 271 role mappings; migration integration test verifies Owner, Cashier, and technician mappings. `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package` passed with 17 tests against real MySQL.
- T-005 — login, sessions, CSRF, lockout and password rules; V003/V004, identity auth service/controller/filter, DB-backed auth tests, DOC-10/18/19 updates. Final `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package` passed with 32 tests against MySQL 8.4.13.1. TC-AUTH-008/010 and auth audit wiring are assigned to T-009/T-006/T-007 by E-15.
- T-006 — permission annotations and MVC enforcement, endpoint declaration startup validation, CurrentUser scopes, recent-auth enforcement, role-version keyed permission cache, service-level grant/dependency/protected-role rules; 37 tests pass and package built against MySQL 8.4.13.1.
- T-007 — transaction-bound audit event writing and auth lifecycle wiring; paginated/filterable audit and login-history queries with `audit.view`; append-only MySQL grant guidance; query integration tests. `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package` passed with 43 tests against real MySQL; JAR built.
- T-008 — no-web `bootstrap-admin` command, transactional business and Owner creation, force-change password, recovery-code hash, secret-free audit, and rerun refusal. Seeds all 11 DOC-09 sequences and every DOC-09 default setting in existing tables; MySQL test asserts values, first customer number, and provisioning invariants. Updated DOC-18 and E-16 in DOC-19. `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package` passed with 44 tests against `nexalink_test`.
- T-008 E-17 acceptance follow-up — web-only controllers, filters, interceptors, exception advice, endpoint scan, security headers, and loopback Host validation load only in servlet mode; full no-web startup test and web-mode undeclared-endpoint scan test added. DOC-18 requires command-mode startup; DOC-19 records E-17. DB-backed package passed with 46 tests and built the JAR against `nexalink_test`; no bootstrap provisioning was run.
- T-009 — frontend shell and core services, including strict CSP and local static serving. User confirmed a real-browser console check had no CSP errors and approved the look. Manual results for TC-AUTH-008 logout/Back/refresh; cookie HttpOnly/SameSite/Secure flags; empty browser storage; CSRF header on POST; weak-password message; timeout warning/continue/expiry; and `/auth/session` 403 were not supplied (the result fields remain unfilled). Fresh DB-backed `./mvnw package` passed with 47 tests; `CI=true npm run build` passed at 619.62 kB; `npm test -- --watch=false` passed 13 tests. See checkpoint for the stale-build note and verification procedure.
- T-009b-1 item 1 — forced-password-change users can inspect session without extending idle time; `SessionAuthenticationFilter.java`, `AuthServiceTest.java`. Committed as `c7adb23`; owner DB-backed build result not supplied.
- T-010 part 1a-i — extracted role-version-keyed permission cache into `PermissionCache`; added cache reuse/version refresh unit test. Committed as `e94a42c`. Owner verified `./mvnw package`: 49 tests, 0 failures, BUILD SUCCESS.
- T-010 part 1a-ii — immutable cached permissions and read-only paginated role list/detail endpoints with public UUIDs, role metadata, membership count, permission scopes; DB-backed integration tests. Files: `PermissionCache.java`, `PermissionCacheTest.java`, `RoleQueryController.java`, `RoleQueryControllerTest.java`, `ApiExceptionHandler.java`. Owner verified DB-backed `./mvnw package`; all tests passed, count not supplied.
- T-010 part 1b-1 — role create/update/delete routes and transactional administration service with validation, version conflicts, protected/system/in-use rules, assigned-user `role_version` bumps and audit; DB-backed MockMvc coverage added. Owner verified DB-backed `./mvnw package`, all tests passed; committed as `45f0e84`.
- T-010 part 1b-2 — versioned recent-auth role permission assignment with escalation/scope, protected Owner, dependency, self-edit, unknown permission and audit/version rules; DB-backed MockMvc coverage added. Owner verified DB-backed `./mvnw package`, all tests passed; committed as `237af66`.
- T-010 part 1b-3 — extracted `Permission` to a top-level record and updated service/cache/security references and focused tests; added DOC-12-driven assertion for all six default roles and 271 role-permission/scope mappings. Source matrix and V002 seed match exactly; Maven not run per instruction, owner verification pending.

## 5. In-progress checkpoint
Task: T-010 part 1b-3 ONLY (Permission extraction and DOC-12 matrix test).
Done so far: Extracted top-level `Permission(code, scope)` and updated service/cache/security references and focused tests. Added a DB-backed test comparing all six default roles and seeded permission/scope mappings against DOC-12. Owner reported only `connection.package_change=ALL` for ISP Owner and Manager as unexpected; the test parser rejected underscores in permission codes and skipped that DOC-12 row. DOC-12 already contains the row with ✔ for both roles (ALL per its legend); E-21 records the correction and the parser now accepts underscores, keeping the full exact comparison.
Remaining:
1. Owner runs the DB-backed package command and reports any failures; Maven was not run per task instruction.
2. Then T-010 part 2: users, sessions, last-Owner lock with `SELECT ... FOR UPDATE` and concurrency test, temporary passwords, unlock/reset, audit endpoint alignment.
3. Then T-009c deferred security fixes; T-011 remains gated by fixes a, c, e, j.
Uncommitted files: `AI_STATE.md`, `docs/decision-log-errata-and-risk-register.md`, `backend/src/test/java/com/nexalink/isp/identity/api/RoleQueryControllerTest.java`, `backend/src/main/java/com/nexalink/isp/identity/application/Permission.java`, `backend/src/main/java/com/nexalink/isp/identity/application/AuthService.java`, `backend/src/main/java/com/nexalink/isp/identity/application/PermissionCache.java`, `backend/src/main/java/com/nexalink/isp/identity/application/RoleAdministrationService.java`, `backend/src/main/java/com/nexalink/isp/security/CurrentUser.java`, `backend/src/test/java/com/nexalink/isp/identity/application/PermissionCacheTest.java`, `backend/src/test/java/com/nexalink/isp/security/CurrentUserTest.java`.
Current problem: Awaiting owner DB-backed build verification. DOC-12 already contains `connection.package_change` with ALL for ISP Owner and Manager; E-21 documents the correction. `git diff --check` passed; the changed Java regex was manually reread and is syntactically valid. Maven was not run per task instruction.
Exact next action: owner runs `cd backend && set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package`.

## 6. Deviations
- MySQL uses port 49480 because 3306 was occupied. No `.zshrc` change was needed; database variables are loaded from the external mode-600 env file.
- T-003 uses custom validation helpers/exceptions rather than adding Bean Validation, avoiding a dependency and following the existing foundation implementation.
- T-004 also consulted DOC-07 §2 for the documented `DECIMAL(14,2)` money precision example used for optional employee salary; identity-specific requirements came from the task's listed Read sections.
- Auth lifecycle endpoints use `@AuthenticatedOnly` because the seeded catalogue has no auth-specific permission. Spring Boot's framework `BasicErrorController` is the sole scan exclusion; all application endpoints require an explicit declaration.
- T-007 reused the existing `audit_log` schema, so that slice needed no migration.
- T-008 bootstrap seeds the number sequences and default settings documented in DOC-09 §4–5. Payment method/charge type, attachment category, and complaint category reference tables and seeds are assigned by E-16 to T-013, T-020, and T-041 respectively; units and item categories are fixed code enums.
- T-008 E-17 startup test selects the same command-mode application configuration as `bootstrap-admin` but omits the provisioning argument from `run`, so startup is verified without executing interactive provisioning.
- T-010 part 1a-ii follows DOC-11 §4.1, which lists no role-specific filters; list supports the shared bounded paging and sort whitelist. Role count means all `user_role` assignments.
- T-010 part 1b-1 DELETE is explicitly in the task but absent from DOC-11 §4.1; it is protected by `role.manage` without `@RequiresRecentAuth`, since DOC-11 only marks POST/PUT as recent-auth.
- T-009 bundle warning budget is 700 kB based on the measured 619.62 kB bundle, leaving 80.38 kB (~13%) for foundation growth; the 1 MB error ceiling remains. Old static files or a running old backend caused a stale-build false alarm; after changing static output or CSP, run `./mvnw clean` and use a private browser window.

## 7. Open questions
- T-005 lockout schedule and acceptance sequencing are resolved by D-042/E-15 in DOC-19. Q-02 (billing model), Q-03 (proof by payment method), Q-13 (receipt format) remain for their documented decision points.
- No unresolved T-008 questions. DOC-09 describes `attachments.strip_gps_exif` as true for customer-related attachments and false for technician site photos; bootstrap stores the general default as `true`. Context-specific enforcement belongs with attachment handling.
- T-009 browser acceptance: user reports no CSP console errors and approves the look. The manual results supplied in the latest note are blank placeholders; outcomes for TC-AUTH-008, cookie flags, storage, CSRF header, weak-password message, timeout behavior, and `/auth/session` 403 remain unreported. GET `/api/v1/auth/session` while logged out returns `401 AUTH_SESSION_EXPIRED`; POST without a valid CSRF cookie/header is rejected first with `403 CSRF_INVALID`, while POST with valid CSRF and no session returns 401. An authenticated forced-password-change session can produce `403 AUTH_PASSWORD_CHANGE_REQUIRED` for either method. Without response body and session/CSRF state, the earlier browser 403 remains unattributed; no auth behavior was changed.
- DOC-11 §4.1 has no DELETE `/roles/{id}` row although T-010 part 1b-1 explicitly requires role deletion. Implemented with `role.manage`; recent-auth is not enforced because the API document marks it only on POST/PUT.

## 8. Known issues
- Angular build warning and npm audit/install-script notices from T-001 remain; no `npm audit fix` was run. Maven reported optional Flyway/Redgate metadata 401 warnings; dependency resolution and tests succeeded.
- Optional Maven metadata 401 and existing npm audit/install-script notices remain.

## 9. Key file map
- `AI_PROJECT_BRIEF.md` — project rules and corrected actual DOC filenames.
- `docs/development-task-backlog.md` — task scope.
- `backend/` — Spring Boot app, profiles, ping, Maven wrapper, and common money/time/contact primitives.
- `backend/src/main/resources/db/migration/` — Flyway schema migrations, including T-004 identity/security schema, T-005 V003 session reauthentication timestamp and V004 consecutive-lockout count; MySQL scripts/configuration and secrets are stored under `~/.local/share/nexalink/` and `~/.config/nexalink/`.
- `backend/src/main/java/com/nexalink/isp/identity/` — password hashing/policy and completed T-005 login/session lifecycle.
- `backend/src/main/java/com/nexalink/isp/identity/api/` and `application/` — T-005 CSRF, auth endpoints, session filter and JDBC authentication service, including password change and reauthentication.
- `backend/src/main/java/com/nexalink/isp/identity/application/PermissionCache.java` — role_version-keyed permission cache extracted for T-010 part 1a-i.
- `backend/src/main/java/com/nexalink/isp/identity/application/Permission.java` — shared top-level effective permission record.
- `backend/src/main/java/com/nexalink/isp/identity/api/RoleQueryController.java` — T-010 read-only role list/detail endpoints and DTOs.
- `backend/src/main/java/com/nexalink/isp/identity/api/RoleCommandController.java` and `backend/src/main/java/com/nexalink/isp/identity/application/RoleAdministrationService.java` — T-010 role write endpoints and transactional rules.
- `backend/src/test/java/com/nexalink/isp/identity/api/RoleQueryControllerTest.java` — DB-backed T-010 role query/command and permission assignment coverage.
- `backend/src/main/java/com/nexalink/isp/security/` — T-006 permission declarations/enforcement, endpoint coverage validation, current-user and role administration rules.
- `backend/src/main/java/com/nexalink/isp/audit/` — T-007 append-only audit writer and DTO-based audit/login-history queries; runtime append-only grant guidance is in DOC-13 §3.4.
- `backend/src/main/java/com/nexalink/isp/identity/bootstrap/` — T-008 command-mode bootstrap provisioning and seeds for sequences and default settings in existing tables.
- `backend/src/test/java/com/nexalink/isp/BootstrapCommandApplicationTest.java` and `backend/src/test/java/com/nexalink/isp/security/EndpointDeclarationWebScanTest.java` — T-008 no-web application startup and web-mode endpoint declaration scan coverage.
- `backend/src/test/java/com/nexalink/isp/identity/application/PermissionCacheTest.java` — T-010 focused cache reuse and role_version refresh unit test.
- `backend/src/test/java/com/nexalink/isp/identity/api/RoleQueryControllerTest.java` — T-010 role list/detail, error, permission, and permission-catalogue integration coverage.
- `backend/src/test/java/com/nexalink/isp/system/api/FrontendSecurityIntegrationTest.java` — T-009 real-HTTP `/` response CSP and built index assertions.
- `backend/src/main/java/com/nexalink/isp/common/api/RequestSecurityFilter.java` — response security headers including D-043 CSP; `backend/src/main/resources/application.yml` serves Angular output from `static/`.
- `frontend/` — Angular app, lockfile, local Bootstrap assets.
- `frontend/src/app/core/` — T-009 auth, permission, CSRF/error handling, session manager and ClearStateService.
- `frontend/src/app/features/auth/` — login and forced password change pages and focused auth-page tests.
- `frontend/src/app/layout/` and `frontend/src/app/shared/` — T-009 authenticated shell and permission directive.
- `frontend/src/app/shared/{data-table,dropdown,modal,pagination,tabs}.component.ts` — T-009 base custom shared components.
- `frontend/src/app/core/toast.service.ts`, `confirm.service.ts`, and `frontend/src/app/shared/*-host.component.ts` — T-009 notifications and confirmation UI.
- `backend/src/main/resources/static/` — frontend production bundle generated at the root by `CI=true npm run build` so Spring serves the index and its relative assets together.
- `docs/decision-log-errata-and-risk-register.md` — decisions; D-041 version policy.

## 10. Deferred fixes (NOT done; before T-011 / go-live)
a) Wrong password in change-password and reauthenticate must count toward lockout (add noRollbackFor so counters survive); a lock ends the user's sessions.
b) Inactive-account status is revealed only after a correct password (locked response accepted as risk D-044).
c) Single-session rule: login ends ALL other sessions of any user and the session of an incoming cookie (DOC-06 section 1).
d) Login input hardening: usernames over 32 chars overflow audit_log.username -> 500; very long passwords; missing fields must return 400, not 500.
e) CSRF and session filters use raw getRequestURI: normalize paths (//api, /./, ;x=1, trailing slash, %2e) with real-HTTP tests.
f) Tests: @PublicEndpoint allowlist (login, csrf, ping only); permission codes exist in DB; denied-user 403; role_version cache invalidation; cookie-flags HTTP test.
g) RequestSecurityFilter runs first so filter-generated 401/403 carry CSP, nosniff, no-store and correlation id; one shared standard JSON error writer.
h) Audit rows use the request correlation id.
i) Session idle/absolute/reauth timeouts must read session.* settings (needed by T-012); clamp idle to absolute.
j) Frontend: error.interceptor must log out only for AUTH_SESSION_EXPIRED, AUTH_SUPERSEDED, AUTHENTICATION_REQUIRED (not on a wrong current password); authGuard calls inject() after await (breaks at first route with data.permission); SessionManager needs a 1-second countdown and server-provided absoluteSecondsRemaining; single-flight CSRF refresh.
k) Smaller: password min/max from settings and 72-byte rule; index.html no-cache; session cookie without Max-Age; public ids instead of sessionId/employeeId in Profile; Permissions-Policy and CORP headers; audit append-only needs a separate DB account (risk for T-038).
T-009 manual acceptance (TC-AUTH-008 Back after logout, cookie flags, CSRF header, timeout test) was never reported; still open.
