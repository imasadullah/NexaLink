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
- Last completed task: T-008 — bootstrap-admin command and command-mode startup acceptance (E-17).
- In progress: T-009 — frontend shell and core services.
- Next 3 tasks: T-009 frontend shell and core services, T-010 user and role management API, T-011 user and role management UI and profile.

## 4. Completed tasks
- T-009 partial — auth/core services, authenticated shell, permission directive, 60-second session warning, accessible toast/confirm and shared field/status/empty/loading components. Component spec added; frontend tests pass (7 tests), build succeeds with initial bundle warning. Files under `frontend/src/app/`; generated browser bundle is ignored. Commands: `CI=true npm run build`, `npm test -- --watch=false`.
- T-009 shared component slice — added standalone DataTable, Pagination, Modal, Tabs, and Dropdown with focused tests. `CI=true npm run build` succeeded (617.38 kB; configured budget warning), `npm test -- --watch=false` passed (9 tests), MySQL-backed `./mvnw package` passed (46 tests), and `git diff --check` passed. Manual real-backend login/session acceptance remains open; no new dependencies or docs deviations.
- T-001 — Spring Boot/Angular skeleton, loopback service, local Bootstrap assets, Maven Wrapper, pinned versions and corrected DOC map; files under `backend/`, `frontend/`, `.gitignore`, `AI_PROJECT_BRIEF.md`, `docs/decision-log-errata-and-risk-register.md`.
- T-002 — MySQL 8.4.13.1 local installation, env-based JDBC, Flyway V001 base schema, and transactional number allocation; files under `backend/src/main/`, `backend/src/test/`, `backend/pom.xml`, plus local configuration/scripts outside the repo. `./mvnw package` passed with 4 tests against real MySQL.
- T-003 — exact Money, injectable Asia/Karachi BusinessTime, phone/CNIC normalization, standard API errors, correlation/security headers, loopback Host validation, and bounded/whitelisted paging parameters; common API tests. `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package` passed with 16 tests against real MySQL.
- T-004 — V002 identity/security schema, 6 default roles, 103 permissions and 271 role mappings; migration integration test verifies Owner, Cashier, and technician mappings. `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package` passed with 17 tests against real MySQL.
- T-005 — login, sessions, CSRF, lockout and password rules; V003/V004, identity auth service/controller/filter, DB-backed auth tests, DOC-10/18/19 updates. Final `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package` passed with 32 tests against MySQL 8.4.13.1. TC-AUTH-008/010 and auth audit wiring are assigned to T-009/T-006/T-007 by E-15.
- T-006 — permission annotations and MVC enforcement, endpoint declaration startup validation, CurrentUser scopes, recent-auth enforcement, role-version keyed permission cache, service-level grant/dependency/protected-role rules; 37 tests pass and package built against MySQL 8.4.13.1.
- T-007 — transaction-bound audit event writing and auth lifecycle wiring; paginated/filterable audit and login-history queries with `audit.view`; append-only MySQL grant guidance; query integration tests. `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package` passed with 43 tests against real MySQL; JAR built.
- T-008 — no-web `bootstrap-admin` command, transactional business and Owner creation, force-change password, recovery-code hash, secret-free audit, and rerun refusal. Seeds all 11 DOC-09 sequences and every DOC-09 default setting in existing tables; MySQL test asserts values, first customer number, and provisioning invariants. Updated DOC-18 and E-16 in DOC-19. `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package` passed with 44 tests against `nexalink_test`.
- T-008 E-17 acceptance follow-up — web-only controllers, filters, interceptors, exception advice, endpoint scan, security headers, and loopback Host validation load only in servlet mode; full no-web startup test and web-mode undeclared-endpoint scan test added. DOC-18 requires command-mode startup; DOC-19 records E-17. DB-backed package passed with 46 tests and built the JAR against `nexalink_test`; no bootstrap provisioning was run.

## 5. In-progress checkpoint
Task: T-009 — frontend shell and core services (in progress).
Done so far: Added in-memory auth profile models/service, CSRF interceptor that attaches the token to every state-changing request and refreshes/retries once after `CSRF_INVALID`, auth error handling for session expiry/forced password change, permission lookup/directive, route guard that blocks direct navigation during forced password change, login/password-change/logout routes, authenticated sidebar/topbar shell, session warning (DOC-14 §4.1's 60 seconds), and accessible toast/confirm hosts and services. Added standalone FormField, StatusBadge, EmptyState, LoadingState, DataTable, Pagination, Modal, Tabs, and Dropdown components plus focused shared-component tests. DataTable supports server-driven sort signals and loading/empty states; pagination emits page/page-size changes; the dialog, tabs, and action menu expose ARIA roles and state. Login backend errors use the same generic message for wrong password and unknown user (`AUTH_INVALID_CREDENTIALS`, confirmed in backend service/advice). No browser storage or Bootstrap JavaScript is used.
Remaining:
1. Complete manual login/logout against the real backend; verify state clearing, Back behavior, and timeout warning/continue/expiry. DOC-14 §4.1 requires a 60-second warning lead time.
2. Record acceptance results and finish T-009. Do not start T-010.
Verification: `CI=true npm run build` succeeded (617.38 kB; 500 kB budget warning); `npm test -- --watch=false` passed (9 tests); `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package` passed (46 tests against `nexalink_test`); `git diff --check` passed. Maven emitted optional Flyway metadata 401 warnings. A direct JAR launch could not connect to local MySQL in this sandbox (`SocketException: Operation not permitted`); the Browser runtime reported no available browser, so the UI acceptance remains outstanding.
Uncommitted files: `AI_STATE.md` (this checkpoint update only); the worktree was clean before this update despite the stale file list below.
Current problem: T-009 remains incomplete pending manual real-backend UI acceptance; sandbox networking prevented the app from reaching MySQL and no browser was available.
Exact next action: with local MySQL running, from `backend/` run `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev`, open `http://127.0.0.1:8080/` in a browser, then verify login/logout, Back, and the 60-second timeout warning/continue/expiry. Record results and finish T-009; do not start T-010.

## 6. Deviations
- MySQL uses port 49480 because 3306 was occupied. No `.zshrc` change was needed; database variables are loaded from the external mode-600 env file.
- T-003 uses custom validation helpers/exceptions rather than adding Bean Validation, avoiding a dependency and following the existing foundation implementation.
- T-004 also consulted DOC-07 §2 for the documented `DECIMAL(14,2)` money precision example used for optional employee salary; identity-specific requirements came from the task's listed Read sections.
- Auth lifecycle endpoints use `@AuthenticatedOnly` because the seeded catalogue has no auth-specific permission. Spring Boot's framework `BasicErrorController` is the sole scan exclusion; all application endpoints require an explicit declaration.
- T-007 reused the existing `audit_log` schema, so that slice needed no migration.
- T-008 bootstrap seeds the number sequences and default settings documented in DOC-09 §4–5. Payment method/charge type, attachment category, and complaint category reference tables and seeds are assigned by E-16 to T-013, T-020, and T-041 respectively; units and item categories are fixed code enums.
- T-008 E-17 startup test selects the same command-mode application configuration as `bootstrap-admin` but omits the provisioning argument from `run`, so startup is verified without executing interactive provisioning.

## 7. Open questions
- T-005 lockout schedule and acceptance sequencing are resolved by D-042/E-15 in DOC-19. Q-02 (billing model), Q-03 (proof by payment method), Q-13 (receipt format) remain for their documented decision points.
- No unresolved T-008 questions. DOC-09 describes `attachments.strip_gps_exif` as true for customer-related attachments and false for technician site photos; bootstrap stores the general default as `true`. Context-specific enforcement belongs with attachment handling.

## 8. Known issues
- Angular build warning and npm audit/install-script notices from T-001 remain; no `npm audit fix` was run. Maven reported optional Flyway/Redgate metadata 401 warnings; dependency resolution and tests succeeded.
- T-009 build remains above the configured initial-bundle warning budget (617.38 kB / 500 kB); the build completed successfully. Real-backend manual acceptance remains outstanding because the sandbox blocked app-to-MySQL networking and no browser was available.

## 9. Key file map
- `AI_PROJECT_BRIEF.md` — project rules and corrected actual DOC filenames.
- `docs/development-task-backlog.md` — task scope.
- `backend/` — Spring Boot app, profiles, ping, Maven wrapper, and common money/time/contact primitives.
- `backend/src/main/resources/db/migration/` — Flyway schema migrations, including T-004 identity/security schema, T-005 V003 session reauthentication timestamp and V004 consecutive-lockout count; MySQL scripts/configuration and secrets are stored under `~/.local/share/nexalink/` and `~/.config/nexalink/`.
- `backend/src/main/java/com/nexalink/isp/identity/` — password hashing/policy and completed T-005 login/session lifecycle.
- `backend/src/main/java/com/nexalink/isp/identity/api/` and `application/` — T-005 CSRF, auth endpoints, session filter and JDBC authentication service, including password change and reauthentication.
- `backend/src/main/java/com/nexalink/isp/security/` — T-006 permission declarations/enforcement, endpoint coverage validation, current-user and role administration rules.
- `backend/src/main/java/com/nexalink/isp/audit/` — T-007 append-only audit writer and DTO-based audit/login-history queries; runtime append-only grant guidance is in DOC-13 §3.4.
- `backend/src/main/java/com/nexalink/isp/identity/bootstrap/` — T-008 command-mode bootstrap provisioning and seeds for sequences and default settings in existing tables.
- `backend/src/test/java/com/nexalink/isp/BootstrapCommandApplicationTest.java` and `backend/src/test/java/com/nexalink/isp/security/EndpointDeclarationWebScanTest.java` — T-008 no-web application startup and web-mode endpoint declaration scan coverage.
- `frontend/` — Angular app, lockfile, local Bootstrap assets.
- `frontend/src/app/core/` — T-009 auth, permission, CSRF/error handling, session manager and ClearStateService.
- `frontend/src/app/layout/` and `frontend/src/app/shared/` — T-009 authenticated shell and permission directive.
- `frontend/src/app/shared/{data-table,dropdown,modal,pagination,tabs}.component.ts` — T-009 base custom shared components.
- `frontend/src/app/core/toast.service.ts`, `confirm.service.ts`, and `frontend/src/app/shared/*-host.component.ts` — T-009 notifications and confirmation UI.
- `backend/src/main/resources/static/browser/` — frontend production bundle generated by `CI=true npm run build`.
- `docs/decision-log-errata-and-risk-register.md` — decisions; D-041 version policy.
