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
- Last completed task: T-007 — audit and login-history services.
- In progress: T-008 — bootstrap-admin core complete; reference-data seeds remain blocked by missing schemas and decisions.
- Next 3 tasks: T-008 reference-data seed follow-up, T-009 frontend shell and core services, T-010 user and role management API (see `docs/development-task-backlog.md`).

## 4. Completed tasks
- T-001 — Spring Boot/Angular skeleton, loopback service, local Bootstrap assets, Maven Wrapper, pinned versions and corrected DOC map; files under `backend/`, `frontend/`, `.gitignore`, `AI_PROJECT_BRIEF.md`, `docs/decision-log-errata-and-risk-register.md`.
- T-002 — MySQL 8.4.13.1 local installation, env-based JDBC, Flyway V001 base schema, and transactional number allocation; files under `backend/src/main/`, `backend/src/test/`, `backend/pom.xml`, plus local configuration/scripts outside the repo. `./mvnw package` passed with 4 tests against real MySQL.
- T-003 — exact Money, injectable Asia/Karachi BusinessTime, phone/CNIC normalization, standard API errors, correlation/security headers, loopback Host validation, and bounded/whitelisted paging parameters; common API tests. `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package` passed with 16 tests against real MySQL.
- T-004 — V002 identity/security schema, 6 default roles, 103 permissions and 271 role mappings; migration integration test verifies Owner, Cashier, and technician mappings. `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package` passed with 17 tests against real MySQL.
- T-005 — login, sessions, CSRF, lockout and password rules; V003/V004, identity auth service/controller/filter, DB-backed auth tests, DOC-10/18/19 updates. Final `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package` passed with 32 tests against MySQL 8.4.13.1. TC-AUTH-008/010 and auth audit wiring are assigned to T-009/T-006/T-007 by E-15.
- T-006 — permission annotations and MVC enforcement, endpoint declaration startup validation, CurrentUser scopes, recent-auth enforcement, role-version keyed permission cache, service-level grant/dependency/protected-role rules; 37 tests pass and package built against MySQL 8.4.13.1.
- T-007 — transaction-bound audit event writing and auth lifecycle wiring; paginated/filterable audit and login-history queries with `audit.view`; append-only MySQL grant guidance; query integration tests. `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package` passed with 43 tests against real MySQL; JAR built.
- T-008 (partial) — no-web `bootstrap-admin` command, transactional business and Owner creation, force-change password, recovery-code hash, secret-free provisioning audit, rerun refusal test. `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package` passed with 44 tests against real MySQL; JAR built. Reference-data seeds beyond roles/permissions remain incomplete because their tables and exact default settings/number sequences are not yet defined.

## 5. In-progress checkpoint
Task: T-008 — bootstrap-admin command and recovery code (incomplete).
Done: Added no-web command mode; transactionally create the business and first Owner, force password change, assign seeded ISP Owner role, hash and store a recovery code, and write a secret-free `SYSTEM_PROVISIONED` audit event. Added a MySQL-backed provisioning test for role assignment, secret hash storage, secret-free audit, and refusal on repeat initialization. Final `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package` passed with 44 tests and built the JAR.
Remaining:
1. Define/add the schema and exact seed values for payment methods, attachment categories, complaint categories, units, and initial number sequences before extending bootstrap seeding.
2. Resolve which documented business/default settings are required for first-run provisioning.
3. Complete T-008 integration verification once those schemas/defaults exist.
Uncommitted files: `AI_STATE.md`, `backend/src/main/java/com/nexalink/isp/IspApplication.java`, `backend/src/main/java/com/nexalink/isp/identity/bootstrap/BootstrapAdminCommand.java`, `backend/src/main/java/com/nexalink/isp/identity/bootstrap/BootstrapAdminService.java`, and `backend/src/test/java/com/nexalink/isp/identity/bootstrap/BootstrapAdminServiceTest.java`.
Current problem: DOC-09 §7.2/7.4/7.5/7.6 requires additional reference seeds but V001/V002 do not define their tables, and exact initial number sequence/default setting values are not available in the task's listed schema. Avoided inventing schemas or values. V002 already seeds roles and permissions.
Exact next action: resolve or implement the owning reference-data schemas and defaults, then add the corresponding bootstrap seed operations and tests.

## 6. Deviations
- MySQL uses port 49480 because 3306 was occupied. No `.zshrc` change was needed; database variables are loaded from the external mode-600 env file.
- T-003 uses custom validation helpers/exceptions rather than adding Bean Validation, avoiding a dependency and following the existing foundation implementation.
- T-004 also consulted DOC-07 §2 for the documented `DECIMAL(14,2)` money precision example used for optional employee salary; identity-specific requirements came from the task's listed Read sections.
- T-006 auth lifecycle endpoints use an empty permission declaration (authenticated session required) because the seeded catalogue has no auth-specific permission. Spring Boot's framework `BasicErrorController` is the sole scan exclusion; all application endpoints require an explicit declaration.
- T-007 one-off instruction replaces the T-006 empty-permission convention with `@AuthenticatedOnly`; existing `audit_log` schema is reused, so this slice needs no migration.
- T-008 is partial: no reference data tables are present for payment methods, attachment categories, complaint categories, or units, and no initial number-sequence/default-setting values are established. Those seeds were not guessed or placed into unrelated tables.

## 7. Open questions
- T-005 lockout schedule and acceptance sequencing are resolved by D-042/E-15 in DOC-19. Q-02 (billing model), Q-03 (proof by payment method), Q-13 (receipt format) remain for their documented decision points.
- T-008: Which task owns the missing payment method, attachment category, complaint category, and unit schemas? What exact initial number sequence names/prefixes and first-run business/system default settings should bootstrap seed?

## 8. Known issues
- Angular build warning and npm audit/install-script notices from T-001 remain; no `npm audit fix` was run. Maven reported optional Flyway/Redgate metadata 401 warnings; dependency resolution and tests succeeded. T-008 bootstrap is incomplete pending reference schemas/defaults.

## 9. Key file map
- `AI_PROJECT_BRIEF.md` — project rules and corrected actual DOC filenames.
- `docs/development-task-backlog.md` — task scope.
- `backend/` — Spring Boot app, profiles, ping, Maven wrapper, and common money/time/contact primitives.
- `backend/src/main/resources/db/migration/` — Flyway schema migrations, including T-004 identity/security schema, T-005 V003 session reauthentication timestamp and V004 consecutive-lockout count; MySQL scripts/configuration and secrets are stored under `~/.local/share/nexalink/` and `~/.config/nexalink/`.
- `backend/src/main/java/com/nexalink/isp/identity/` — password hashing/policy and completed T-005 login/session lifecycle.
- `backend/src/main/java/com/nexalink/isp/identity/api/` and `application/` — T-005 CSRF, auth endpoints, session filter and JDBC authentication service, including password change and reauthentication.
- `backend/src/main/java/com/nexalink/isp/security/` — T-006 permission declarations/enforcement, endpoint coverage validation, current-user and role administration rules.
- `backend/src/main/java/com/nexalink/isp/audit/` — T-007 append-only audit writer and DTO-based audit/login-history queries; runtime append-only grant guidance is in DOC-13 §3.4.
- `backend/src/main/java/com/nexalink/isp/identity/bootstrap/` — T-008 command-mode bootstrap provisioning; additional reference seeds are pending missing schema/defaults.
- `frontend/` — Angular app, lockfile, local Bootstrap assets.
- `docs/decision-log-errata-and-risk-register.md` — decisions; D-041 version policy.
