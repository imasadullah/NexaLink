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
- Last completed task: T-002 — MySQL, Flyway V001, base tables and number allocation.
- In progress: T-003 — common foundation (error and headers slice complete; Host/paging remain).
- Next 3 tasks: T-003 completion, T-004, T-005 (see `docs/development-task-backlog.md`).

## 4. Completed tasks
- T-001 — Spring Boot/Angular skeleton, loopback service, local Bootstrap assets, Maven Wrapper, pinned versions and corrected DOC map; files under `backend/`, `frontend/`, `.gitignore`, `AI_PROJECT_BRIEF.md`, `docs/decision-log-errata-and-risk-register.md`.
- T-002 — MySQL 8.4.13.1 local installation, env-based JDBC, Flyway V001 base schema, and transactional number allocation; files under `backend/src/main/`, `backend/src/test/`, `backend/pom.xml`, plus local configuration/scripts outside the repo. `./mvnw package` passed with 4 tests against real MySQL.
- T-003 partial — exact Money, business time, phone/CNIC normalization, standard API error response and handler, correlation/security headers, and focused tests. Baseline package passed with 9 tests; full T-003 acceptance remains unfinished.

## 5. In-progress checkpoint
Task: T-003 — common foundation. This task is split because its acceptance scope crosses more than one small implementation slice.
Done so far: read DOC-18 §2 and the T-003 row, DOC-13 §2, §3.1, §3.3, and DOC-11 §1–2; implemented exact Money, injectable Asia/Karachi BusinessTime, Pakistani phone/CNIC normalization, standard API error body/handler, correlation ID, API cache-control and security headers. Latest `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package`: BUILD SUCCESS, 11 tests passed against the real MySQL test schema. Implementation uses the task's own validation exception; no dependency added.
Remaining:
1. Implement loopback Host validation and paging helpers with focused tests.
2. Rerun `set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package` after full T-003 implementation.
3. Mark T-003 complete and advance Next 3 tasks only after all acceptance items pass.
Uncommitted files: `AI_STATE.md`, `backend/src/main/java/com/nexalink/isp/common/api/ApiErrorResponse.java`, `ApiValidationException.java`, `ApiExceptionHandler.java`, `RequestSecurityFilter.java`, and `backend/src/test/java/com/nexalink/isp/common/api/ApiExceptionHandlerTest.java`.
Current problem: loopback Host validation and paging helpers remain; T-003 is intentionally incomplete because its scope spans more than one small implementation slice. The MVC test slice required explicit imports for the existing Clock and new cross-cutting components. The project does not currently include Jakarta Bean Validation; custom `ApiValidationException` avoids adding a dependency.
Exact next action: implement loopback Host validation and paging helpers with focused tests.

## 6. Deviations
- MySQL uses port 49480 because 3306 was occupied. No `.zshrc` change was needed; database variables are loaded from the external mode-600 env file.

## 7. Open questions
- No new T-002 questions. Q-02 (billing model), Q-03 (proof by payment method), Q-13 (receipt format) remain for their documented decision points.

## 8. Known issues
- Angular build warning and npm audit/install-script notices from T-001 remain; no `npm audit fix` was run. Maven reported optional Flyway/Redgate metadata 401 warnings; dependency resolution and tests succeeded.

## 9. Key file map
- `AI_PROJECT_BRIEF.md` — project rules and corrected actual DOC filenames.
- `docs/development-task-backlog.md` — task scope.
- `backend/` — Spring Boot app, profiles, ping, Maven wrapper, and common money/time/contact primitives.
- `backend/src/main/resources/db/migration/` — Flyway schema migrations; MySQL scripts/configuration and secrets are stored under `~/.local/share/nexalink/` and `~/.config/nexalink/`.
- `frontend/` — Angular app, lockfile, local Bootstrap assets.
- `docs/decision-log-errata-and-risk-register.md` — decisions; D-041 version policy.
