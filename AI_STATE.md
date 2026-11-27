# AI STATE — living handoff file (update at the end of every task and after every sub-step)

Any AI model must be able to continue the project using only: `AI_PROJECT_BRIEF.md`, this file, and the docs sections named in the task (docs/18 "Read" column).
Keep this file SHORT (under ~150 lines). Move old history to the bottom "History" section and trim it.

## 1. Project facts
- Repo root: NexaLink
- Base Java package: not selected (T-001)
- Versions pinned: Java ?, Spring Boot ?, MySQL ?, Node ?, Angular 21.x (T-001 not started)
- Dev OS: macOS
- Documentation: docs/ folder in place. Document map is in AI_PROJECT_BRIEF.md §7 (precedence: DOC-19 > DOC-09–13 > DOC-01–08 > CR-001)

## 2. Commands (fill in after T-001, keep accurate)
- Backend build: unavailable; Java runtime and Maven are not installed
- Backend run: unavailable; Java runtime and Maven are not installed
- Backend tests: unavailable; Java runtime and Maven are not installed
- Frontend install: not established (T-001 not started)
- Frontend run (dev): not established (T-001 not started)
- Frontend build: not established (T-001 not started)
- Frontend tests: not established (T-001 not started)
- Local DB: host=localhost port=3306 schema=? (credentials are NOT stored here; see local env file)

## 3. Status
- Current phase: P0 Foundation
- Last completed task: none
- In progress: T-001 — project skeleton and local serving (blocked before implementation)
- Next 3 tasks: T-001, T-002, T-003 (see docs/development-task-backlog.md)

## 4. Completed tasks (one line each: ID — what — key files)
(none yet)

## 5. In-progress checkpoint (rewrite after each sub-step)
Task: T-001 — project skeleton and local serving
Done so far: Read task rules and cited sections; confirmed the repository has documentation only and the worktree is clean.
Remaining:
1. Confirm the concrete Java LTS, Spring Boot, MySQL, and Angular 21 patch versions to pin; repository documents give selection policies but no exact versions.
2. Establish an Angular 21 compatible Node/npm toolchain, then create frontend with locally bundled Bootstrap CSS and Bootstrap Icons.
3. Create Spring Boot module skeleton, profiles, loopback server configuration, ping endpoint, frontend-to-backend build copy, and .gitignore.
4. Run builds, tests, local serving, ping, and bind checks; fill actual commands and versions.
Uncommitted files: AI_STATE.md
Known problem right now: No Java runtime or Maven; global Angular CLI is 18.2.5 and reports installed Node 24.18.0 unsupported. Picking unrecorded exact dependency/runtime versions would violate the repository-only source-of-truth and no-invention rules.

## 6. Deviations from docs (must be approved by the user, then recorded as an erratum in docs/19)
(none)

## 7. Open questions (for the user)
- T-001: Which exact current-LTS Java, Spring Boot, MySQL 8.4, Angular 21, and compatible Node/npm versions should be pinned? DOC-04 and DOC-05 specify selection policies, not exact releases; local environment has no Java/Maven and only Angular CLI 18.2.5.
Defaults in use for open questions are listed in docs/19 §4. Q-02 (billing model), Q-03 (proof by payment method) and Q-13 (receipt format) should be confirmed before Phase 1 starts.

## 8. Known issues / technical debt
(none)

## 9. Key file map (add as the project grows)
- `docs/development-task-backlog.md` — task definitions and acceptance criteria.

## 10. History (trimmed)
(none)
