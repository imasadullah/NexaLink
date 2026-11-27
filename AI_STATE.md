# AI STATE — living handoff

## 1. Project facts and pinned versions
- Repo root: NexaLink; base Java package: `com.nexalink.isp` (T-001).
- Runtime/build pins: Temurin JDK `21.0.13.1+2` (macOS aarch64, installed at `~/.local/share/nexalink/jdks/jdk-21.0.13.1+2`); Maven Wrapper `3.3.4`; Maven distribution `3.10.2`; Spring Boot `4.2.0`.
- Frontend pins: Node `24.18.0`, npm `11.16.0` (already installed); Angular CLI/build `21.2.31`; Angular framework/compiler `21.2.26`; Bootstrap `5.3.9`; Bootstrap Icons `1.13.2`. Exact packages and full transitive resolution are recorded in `frontend/package-lock.json`.
- Database pin for T-002: MySQL `8.4.13.1` (not installed yet; latest exact update in the official release notes on 2026-11-24).
- Official version sources: [Temurin release](https://github.com/adoptium/temurin21-binaries/releases/tag/jdk-21.0.13.1%2B2), [Adoptium support](https://adoptium.net/support), [Spring Boot releases](https://github.com/spring-projects/spring-boot/releases), [Spring Boot requirements](https://docs.spring.io/spring-boot/system-requirements.html), [Maven release history](https://maven.apache.org/docs/history.html), [Maven Wrapper releases](https://github.com/apache/maven-wrapper/releases), [Angular compatibility](https://angular.dev/reference/versions), [Angular CLI npm](https://www.npmjs.com/package/@angular/cli), [Bootstrap npm](https://www.npmjs.com/package/bootstrap), [Bootstrap Icons npm](https://www.npmjs.com/package/bootstrap-icons), [MySQL 8.4 release notes](https://dev.mysql.com/doc/relnotes/mysql/8.4/en/).
- Temurin archive SHA-256 matched Adoptium's official sidecar: `48067f2b7c958ed104a9d8a5749be7d25220b0a356b4d2d1bcfaab3e16ad0b14`.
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
- Backend run: from `backend/`, `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev`; stop with Ctrl-C.
- Local verification: `curl -i http://127.0.0.1:8080/`; `curl http://127.0.0.1:8080/api/v1/system/ping`; `lsof -nP -iTCP:8080 -sTCP:LISTEN`.
- Frontend dev server: from `frontend/`, `npm start`.
- Local DB (T-002): host `localhost`, port `3306`, schema and credentials configured outside the repository.

## 3. Status
- Current phase: P0 Foundation.
- Last completed task: T-001 — project skeleton, local page and ping (backend/frontend builds and tests, local run, ping and loopback bind verified).
- In progress: none.
- Next 3 tasks: T-002, T-003, T-004 (see `docs/development-task-backlog.md`).

## 4. Completed tasks
- T-001 — Spring Boot/Angular skeleton, loopback service, local Bootstrap assets, Maven Wrapper, pinned versions and corrected DOC map; files under `backend/`, `frontend/`, `.gitignore`, `AI_PROJECT_BRIEF.md`, `docs/decision-log-errata-and-risk-register.md`.

## 5. In-progress checkpoint
Task: none. T-001 complete.
Done: app listens on `127.0.0.1:8080`; `GET /` returned 200 and NexaLink HTML; ping returned `{"status":"OK"}`; `lsof` showed `127.0.0.1:8080`. Server stopped after check.
Remaining: none for T-001.
Uncommitted files: see `git status`.
Current problem: Angular production bundle is 504.22 kB, 4.22 kB above the generated 500 kB warning budget; build succeeds. `npm ci` reports 16 moderate audit findings and 5 install-script approvals pending; not changed in T-001.
Exact next action: start T-002 only in the next session; use its DOC-18 Read column.

## 6. Deviations
- None. D-041 records exact version pinning and reviewed upgrades.

## 7. Open questions
- No T-001 questions. Q-02 (billing model), Q-03 (proof by payment method), Q-13 (receipt format) remain for their documented decision points.

## 8. Known issues
- Build warning and npm audit/install-script notices are recorded above; no `npm audit fix` was run.

## 9. Key file map
- `AI_PROJECT_BRIEF.md` — project rules and corrected actual DOC filenames.
- `docs/development-task-backlog.md` — task scope.
- `backend/` — Spring Boot app, profiles, ping, Maven wrapper.
- `frontend/` — Angular app, lockfile, local Bootstrap assets.
- `docs/decision-log-errata-and-risk-register.md` — decisions; D-041 version policy.
