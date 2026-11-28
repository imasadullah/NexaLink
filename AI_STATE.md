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
- Last completed task: T-004 — identity schema and seed.
- In progress: T-005 — login, sessions, CSRF, lockout, password rules.
- Next 3 tasks: finish T-005 login/sessions/CSRF/lockout/password rules, T-006 authorization framework, T-007 audit and login history services (see `docs/development-task-backlog.md`).

## 4. Completed tasks
- T-001 — Spring Boot/Angular skeleton, loopback service, local Bootstrap assets, Maven Wrapper, pinned versions and corrected DOC map; files under `backend/`, `frontend/`, `.gitignore`, `AI_PROJECT_BRIEF.md`, `docs/decision-log-errata-and-risk-register.md`.
- T-002 — MySQL 8.4.13.1 local installation, env-based JDBC, Flyway V001 base schema, and transactional number allocation; files under `backend/src/main/`, `backend/src/test/`, `backend/pom.xml`, plus local configuration/scripts outside the repo. `./mvnw package` passed with 4 tests against real MySQL.
- T-003 — exact Money, injectable Asia/Karachi BusinessTime, phone/CNIC normalization, standard API errors, correlation/security headers, loopback Host validation, and bounded/whitelisted paging parameters; common API tests. `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package` passed with 16 tests against real MySQL.
- T-004 — V002 identity/security schema, 6 default roles, 103 permissions and 271 role mappings; migration integration test verifies Owner, Cashier, and technician mappings. `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package` passed with 17 tests against real MySQL.
- T-005 partial — password change/history and reauthentication slice; V003, auth service/controller, DB-backed tests; DB-backed `./mvnw package` passed with 27 tests against real MySQL. T-005 remains in progress.
- T-005 partial — bcrypt cost-12 hashing, baseline password policy/reuse, CSRF endpoint/filter, and login/lockout/session creation/authentication/logout/me/session countdown; DB-backed `./mvnw package` passed with 25 tests. Remaining TC-AUTH-001–010 coverage and lifecycle events continue in checkpoint.

## 5. In-progress checkpoint
Task: T-005 — login, sessions, CSRF, lockout, password rules (continued; current slice: password change and reauthentication).
Done: Bcrypt cost-12 hashing, baseline password validation/reuse primitives, public CSRF token endpoint, and double-submit validation for state-changing `/api/v1/` requests are committed. Login/lockout/session creation and invalidation, idle/absolute timeout authentication, login history, auth endpoints/filter, plus password change/history and reauthentication are implemented. Current slice adds the Flyway `reauth_at` column, current plus last-two password history checks, forced-change clearing, ending other sessions on password change, five-minute reauthentication, and DB-backed tests. `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package` passed: 27 tests, zero failures/errors, JAR built against MySQL 8.4.13.1. Working tree was clean at session start; prior checkpoint's uncommitted-file list was stale.
Remaining:
1. Complete session lifecycle audit/history events and verify cookie/API contracts and authentication filter behavior against DOC-06/11/13/15.
2. Complete remaining TC-AUTH-001–010 automated coverage, including forced-change restrictions and session lifecycle edge cases.
3. Keep the unspecified repeated-lockout escalation schedule as an open question; update status/Next 3 only when T-005 acceptance is complete.
4. Commit completed T-005 with a `T-005:` message after its full acceptance suite passes.
Uncommitted files: `AI_STATE.md`, `backend/src/main/resources/db/migration/V003__session_reauthentication.sql`, `backend/src/main/java/com/nexalink/isp/identity/application/AuthService.java`, `backend/src/main/java/com/nexalink/isp/identity/api/AuthController.java`, `backend/src/test/java/com/nexalink/isp/identity/AuthServiceTest.java`.
Current problem: DOC-06 requires lockout duration to increase on repeats but supplies no escalation formula. Login history currently records login failures, success and logout; timeout/supersede events and audit writes are not yet implemented.
Exact next action: complete session lifecycle login-history/audit events and remaining TC-AUTH-001–010 coverage in a later T-005 slice.

## 6. Deviations
- MySQL uses port 49480 because 3306 was occupied. No `.zshrc` change was needed; database variables are loaded from the external mode-600 env file.
- T-003 uses custom validation helpers/exceptions rather than adding Bean Validation, avoiding a dependency and following the existing foundation implementation.
- T-004 also consulted DOC-07 §2 for the documented `DECIMAL(14,2)` money precision example used for optional employee salary; identity-specific requirements came from the task's listed Read sections.

## 7. Open questions
- T-005: DOC-06 §6.2 requires increasing lock duration on repeated lockouts but does not define the schedule; current first lock is 15 minutes. Q-02 (billing model), Q-03 (proof by payment method), Q-13 (receipt format) remain for their documented decision points.

## 8. Known issues
- Angular build warning and npm audit/install-script notices from T-001 remain; no `npm audit fix` was run. Maven reported optional Flyway/Redgate metadata 401 warnings; dependency resolution and tests succeeded.

## 9. Key file map
- `AI_PROJECT_BRIEF.md` — project rules and corrected actual DOC filenames.
- `docs/development-task-backlog.md` — task scope.
- `backend/` — Spring Boot app, profiles, ping, Maven wrapper, and common money/time/contact primitives.
- `backend/src/main/resources/db/migration/` — Flyway schema migrations, including T-004 identity/security schema and T-005 V003 session reauthentication timestamp; MySQL scripts/configuration and secrets are stored under `~/.local/share/nexalink/` and `~/.config/nexalink/`.
- `backend/src/main/java/com/nexalink/isp/identity/` — password hashing/policy and in-progress T-005 login/session lifecycle.
- `backend/src/main/java/com/nexalink/isp/identity/api/` and `application/` — T-005 CSRF, auth endpoints, session filter and JDBC authentication service, including password change and reauthentication.
- `frontend/` — Angular app, lockfile, local Bootstrap assets.
- `docs/decision-log-errata-and-risk-register.md` — decisions; D-041 version policy.
