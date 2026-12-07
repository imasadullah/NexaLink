# AI DEVELOPMENT PLAYBOOK (VS Code + free AI models)

Purpose: build the ISP ERP (project NexaLink) with free AI models that have small context windows, daily limits, and no memory between sessions, and that you may switch at any time.

The task list is in `docs/development-task-backlog.md` (DOC-18). This playbook explains how to work and holds the reusable prompts. Document names are mapped in `AI_PROJECT_BRIEF.md` §7 (DOC-01 … DOC-19 and CR-001).

## 1. How context is kept (the 3-layer system)

| Layer | File(s) | Size | Loaded |
|---|---|---|---|
| 1. Rules | `AI_PROJECT_BRIEF.md` | ~1.5k words | Every session |
| 2. Memory | `AI_STATE.md` | ≤150 lines | Every session |
| 3. Detail | `docs/*.md` | large | Only the sections the task names (the "Read" column of the task in the backlog) |

The model never has to "remember" anything. Every session starts by reading layers 1 and 2. Every session ends by updating layer 2. A new model therefore continues exactly where the old one stopped.

Golden rules:
1. **One small task per session.** If it needs more than about 5–8 files or one sitting, split it.
2. **Never paste whole documents into chat.** Name the file and section instead (the model reads it with its file tools).
3. **Checkpoint often.** The model updates `AI_STATE.md` after each sub-step, so a sudden limit or crash loses little.
4. **Commit to git after every task** (and before switching model). Git is the second memory.
5. **You are the reviewer.** Free models make mistakes. Use the checklist in §8.

## 2. One-time setup (do this first)

1. Project folder `NexaLink` with `git init`.
2. Put all documentation in `docs/`: the 19 documents (named without number prefixes, for example `development-task-backlog.md`) and `CR-001_Attachments_and_Payment_Receipts.md`. Put `AI_PROJECT_BRIEF.md`, `AI_STATE.md` and this playbook in the repo root.
3. Use an **agent-capable** setup. The model must be able to read files, search the repo, edit files and run terminal commands (for example Cline, Roo Code, Kilo Code, Continue in agent mode, or Copilot agent mode, with a free model or free API key). A plain chat box that cannot touch your files will not work with these prompts.
4. Make the brief load automatically (optional). Copy the content of `AI_PROJECT_BRIEF.md` into your tool's rules file (keep the original too):
   - GitHub Copilot: `.github/copilot-instructions.md`
   - Cline / Roo / Kilo: `.clinerules` (or `.roo/rules`, `.kilocode/rules`)
   - Continue: `.continue/rules/`
   - Cursor-style tools: `.cursorrules` / `.cursor/rules`
   - Generic: `AGENTS.md`
   **Do not put the master prompt (Prompt A) in a rules file.** Rules files load into every message and the model would try to start a task each time.
5. Install on your machine (let a model help, but you do it): JDK (current LTS), Node.js (version supported by Angular 21), Angular CLI, MySQL 8.4 LTS (local, only for development), Git, VS Code extensions (Java pack, Spring Boot tools, Angular Language Service, ESLint, GitLens, a MySQL client).
6. Create `.gitignore` early (build folders, `node_modules`, IDE files, local env files with passwords, attachments/backup test folders).
7. Make your first commit: "Add documentation and AI context files".
8. Keep a plain text file **outside the repo** for secrets (database password etc.). Never paste secrets into AI chats.
9. Review the open questions in `docs/decision-log-errata-and-risk-register.md` §4. Accept the defaults or change them before the related task starts (Q-02 billing model, Q-03 proof by method and Q-13 receipt format matter before Phase 1).
10. If you develop on a Mac or Linux machine: the installer and Windows-service tasks (T-038, tests TC-SYS-001 to 003) can only be verified on Windows. Plan a Windows laptop or virtual machine for the end of Phase 2.

## 3. The per-task loop

1. Open a **new chat** in your agent tool.
2. Paste **Prompt A (master)** from §4 **unchanged**. The model reads `AI_STATE.md`, finds the next task (or the task in progress), reads the right documents, does the task, updates `AI_STATE.md` and gives you a commit command. To pick a specific task, add one line under the prompt: `TASK: T-013`.
3. Answer short questions if it asks any.
4. Run the build and tests yourself (the commands are in `AI_STATE.md` §2, filled in after T-001).
5. For important tasks run **Prompt D** (review) in a *fresh* chat, ideally with a different model.
6. Fix issues. If the model did not update `AI_STATE.md` properly, run **Prompt E**.
7. Commit with the command the model gave you (`git add -A && git commit -m "T-xxx: ..."`). Then start the next task in a **new chat**.

## 4. Prompts

### Prompt A — master prompt (use this every time; never edit it)
(Last deliberate edit: SANDBOX RULE added and the build/test steps made conditional, because the Codex sandbox cannot run Maven or MySQL.)

```
You are a senior engineer on the ISP ERP project in this repository. You have NO memory of earlier sessions. The repository files are the only source of truth. Do exactly one task per session, then stop.

SANDBOX RULE: If Maven or MySQL cannot run in your sandbox, do NOT run them and do NOT stop. Never run ./mvnw without a goal. Write the code carefully, re-read it once for compile errors, and give me the exact DB-backed command: cd backend && set -a; . "$HOME/.config/nexalink/db.env"; set +a; ./mvnw package. This project uses Jackson 3: never import com.fasterxml.jackson.databind (use jsonPath / JsonPath.read in tests). Every MockMvc request in tests sends the header Host: localhost.

DOCUMENT MAP (documents are in the docs/ folder; any reference like DOC-06, docs/06 or "docs/13 §4" means the file below)
DOC-01 project-charter.md
DOC-02 business-requirements-document.md
DOC-03 software-requirements-specification.md
DOC-04 system-architecture-document.md
DOC-05 single-laptop-deployment-architecture.md
DOC-06 user-and-role-management-specification.md
DOC-07 database-design-plan.md
DOC-08 backup-and-restore-architecture.md
DOC-09 reference-data-validation-and-status-models.md
DOC-10 data-dictionary-and-erd.md
DOC-11 api-specification.md
DOC-12 role-permission-matrix.md
DOC-13 backend-implementation-guide.md
DOC-14 frontend-and-ux-specification.md
DOC-15 security-and-data-protection.md
DOC-16 licensing-and-integration-specification.md
DOC-17 test-strategy-and-test-catalogue.md
DOC-18 development-task-backlog.md
DOC-19 decision-log-errata-and-risk-register.md
CR-001 the attachments and payment receipts change request (file name starts with CR-001 in docs/)
If a mapped file is missing or has a slightly different name, search docs/ for the closest match and tell me. Do not guess its content.

STEP 1 - LOAD CONTEXT (in this order, before doing anything else)
1. Read AI_PROJECT_BRIEF.md completely. Its hard rules are binding.
2. Read AI_STATE.md completely.
3. Run: git status, git log -5 --oneline, git diff --stat. If there are uncommitted changes, compare them with the "In-progress checkpoint" in AI_STATE.md.

STEP 2 - DECIDE WHAT TO DO
- If the checkpoint shows a task in progress, CONTINUE that task. First check git status and the checkpoint. Run the build and tests only if your sandbox can; otherwise skip them and say so in one line. Do not redo finished work.
- Otherwise take the FIRST task listed under "Next 3 tasks" in AI_STATE.md.
- If AI_STATE.md and the real code disagree, tell me in 3 lines and continue with the safest interpretation.
- If I add a line starting with "TASK:" below this prompt, do that task instead.

STEP 3 - LOAD THE TASK
- Open docs/development-task-backlog.md (DOC-18). Read its section 2 (rules) and ONLY the row of your task in section 4.
- Read ONLY the documents and sections listed in that row's "Read" column, using the DOCUMENT MAP above. Do not read other documents unless you need a specific fact; if you do, tell me which file/section and why.
- If documents disagree, precedence is: DOC-19 errata > DOC-09 to DOC-13 > DOC-01 to DOC-08 > CR-001.
- Inspect existing code only where the task touches it (search first, do not read the whole repo).

STEP 4 - WORK
- Reply first with a plan of at most 8 lines (files to create/change, order, tests). Then proceed immediately, unless the plan conflicts with a hard rule or the documents, in which case stop and ask me.
- Write migrations and tests first for data and algorithms, then domain, repository, service, controller (or the frontend pieces), then permission declarations and role tests.
- Follow the brief strictly: no new dependencies, DTOs only, backend authorization, Flyway migrations only, exact decimals, no secrets, fake data only, no scope creep, no refactoring outside the task.
- After EACH finished sub-step, update the "In-progress checkpoint" in AI_STATE.md (task, done so far, remaining as a numbered list, uncommitted files, current problem, exact next action).
- If the task is clearly too large (more than about 8 files), do the first coherent part, record the split in AI_STATE.md, and stop there.
- If a requirement is missing, ambiguous, or conflicts with a hard rule: do not invent it. Record it under "Open questions" in AI_STATE.md, choose the safest minimal option or stop that part, and tell me.
- Run the build and tests only if the sandbox can. Never claim a result you did not see. If you cannot run something, say so in one line and give me the exact command.

STEP 5 - FINISH (always, even if the task is only partly done)
1. Update AI_STATE.md: Status (last completed task, in progress), a one-line entry under "Completed tasks" with key files, commands (if new), deviations, open questions, known issues, key file map, and the updated "Next 3 tasks". If the task is not finished, say so in the checkpoint instead of marking it completed. Keep the file under 150 lines.
2. Reply with: (a) what you changed (file list only, no full file dumps), (b) how I verify it (exact commands/steps), (c) what is NOT done, (d) any deviation or question, (e) the git commit command with message "T-xxx: short description".
3. Stop. Do not start the next task in this session.

CONTEXT-LIMIT RULE: if you notice the conversation is getting long, or you are told you are near a limit, immediately do STEP 5 (update AI_STATE.md and give me the commit command), then stop.
```

### Prompt B — Resume or new model (use after a limit, crash, or model switch, if you want a checked handoff)

The master prompt already resumes an in-progress task, so you can simply paste Prompt A into the new model. Use Prompt B when you want the new model to explain what it understood before touching anything.

```
You are taking over the ISP ERP project mid-stream from another AI model. You have no memory of earlier work; the repository is the only truth. Document names are mapped in AI_PROJECT_BRIEF.md section 7.

1. Read AI_PROJECT_BRIEF.md (binding rules).
2. Read AI_STATE.md. Focus on "In-progress checkpoint", "Open questions" and "Next 3 tasks".
3. Run: git status and git log -5 --oneline, and git diff --stat. Summarize in 5 lines what is committed vs uncommitted.
4. Run the build and the tests (commands are in AI_STATE.md section 2). If no commands are recorded yet (before T-001 is done), skip this step and say so.
5. Do NOT start new work and do NOT redo finished work. Tell me: (a) your understanding of the current task and what remains, (b) any inconsistency between AI_STATE.md and the real code, (c) your proposed next step.
Wait for my "go". Then continue with the rules of the master prompt (Prompt A), checkpointing in AI_STATE.md after each sub-step.
```

### Prompt C — (removed; the letter is kept so references elsewhere stay valid)

### Prompt D — Review (fresh chat, ideally a different model; do it for important tasks)

Find the commit to review with `git log -5 --oneline`. By default the prompt reviews the last commit.

```
You are a strict code reviewer for the ISP ERP project. Read AI_PROJECT_BRIEF.md first (its section 7 maps the document names). Then review the changes of the last task using: git diff HEAD~1..HEAD   (if I give you another commit range, use that; if the work is uncommitted, use git diff).
Task being reviewed: [T-ID]. Its scope and "Done when" criteria are in docs/development-task-backlog.md (DOC-18); read only that task's row and the documents it lists.
Check and report PASS/FAIL with file and line for each:
1. Any violation of the brief's hard rules (list each).
2. Authorization: every endpoint has a permission declaration matching DOC-12; data scope applied in services; a test exists for denial.
3. Financial correctness (if relevant): exact decimals, no edit/delete of confirmed records, transactions, lock order, ledger entry, idempotency, transaction-time prices stored, algorithm matches DOC-13 section 4.
4. Security: input validation per DOC-09, no SQL built from strings, no secrets/logging of sensitive data, no entities returned to the client, file upload rules.
5. Migrations: new file only, never editing old ones, columns match DOC-10.
6. API: paths, fields, error codes and money-as-string match DOC-11.
7. Tests: do they test behavior and failure cases, not just the happy path?
8. Scope creep, dead code, new dependencies not approved.
9. Mismatch with the task's "Done when" criteria.
Output: a short list of problems ordered by severity, each with a suggested fix. Do not change code unless I ask.
```

### Prompt E — Session wrap-up / emergency handoff (use when a limit is near or the model forgot to update state)

```
Stop coding. Update AI_STATE.md now so another model can continue without you:
- Section 3 Status (last completed task, in progress)
- Section 5 In-progress checkpoint: exactly what is done, what remains (as a numbered list), which files are uncommitted, the current known problem, and the exact next action
- Sections 6, 7, 8 (deviations, open questions, known issues)
- Section 2 commands if any changed
Keep the file under 150 lines. Then list the git commands I should run to save the work. Reply with only that list.
```

### Prompt F — Bug fix

```
Read AI_PROJECT_BRIEF.md and AI_STATE.md first (document names are mapped in the brief, section 7). Then read only: [DOC SECTIONS if relevant].
BUG: [what you did / what you expected / what happened, plus error text or log lines (no secrets)].
Steps: (1) find the cause by reading the relevant code and reproducing with a test if possible; (2) write a failing test first; (3) fix minimally; (4) run all tests of the affected module; (5) update AI_STATE.md (known issues). Do not change unrelated code. Reply with the file list, how to verify, and the commit command.
```

### Prompt G — One-off task that is not in the backlog (rare)

```
Read AI_PROJECT_BRIEF.md and AI_STATE.md first (document names are mapped in the brief, section 7). Read ONLY these document sections: [LIST].
TASK: [title]
GOAL: [one or two sentences]
IN SCOPE: [items]
OUT OF SCOPE: [items]
ACCEPTANCE CRITERIA: [items]
REQUIRED TESTS: [items]
Follow the working rules of the master prompt (plan of at most 8 lines, checkpoint after each sub-step, no new dependencies, no invented requirements, run the build and tests, update AI_STATE.md, give me the commit command, then stop).
```
If the one-off task changes a requirement, ask Claude to write a change request and an erratum for `decision-log-errata-and-risk-register.md` first.

## 5. Token-saving rules

- New chat per task. Long chats waste tokens and degrade quality.
- Name sections (for example "DOC-10 §8"), never paste whole documents.
- Keep `AI_STATE.md` under 150 lines and the brief unchanged unless you really change a rule.
- Ask for diffs/file lists, not full file dumps, in replies.
- Tell the model "do not print unchanged files".
- Prefer tasks that touch few files. If a task is too big, the model splits it (for example: migration → entity/repository → service → controller → tests → frontend list → frontend form) and records the split in `AI_STATE.md`.
- When the model starts rambling or repeating, stop, run Prompt E, and open a new chat.
- Use the stronger model (or the one with the biggest free allowance) for hard tasks (login, billing, payments, backup/restore, security) and for review, and a lighter one for repetitive CRUD and screens.

## 6. Switching models or limits reached

1. Run Prompt E in the current chat if it still responds. If not, skip.
2. Commit what exists (even broken work: use a `wip:` commit or a branch).
3. Open the new model. Paste **Prompt A** (it continues an in-progress task by itself), or Prompt B if you want a checked summary first.
4. Compare its summary or plan with what you know. Correct anything wrong.
5. Different models vary in strictness. Keep rules in the rules file and the brief, not in chat. Run Prompt D with the new model on the first task it completes.

Daily limits and model availability change often. Check each provider's current free limits yourself, and keep two or three alternative models configured in your VS Code tool.

## 7. Where tasks and documents come from

- **Tasks:** `docs/development-task-backlog.md` (DOC-18) is the single source of truth. Do not keep a second task list anywhere else.
- **Which documents a task needs:** the "Read" column of that task in the backlog.
- **If documents disagree:** DOC-19 errata win, then DOC-09 to DOC-13, then DOC-01 to DOC-08, then CR-001.
- **If something is missing:** the model must record it as an open question in `AI_STATE.md` and ask you. Add the answer to DOC-19 (decision or erratum).

## 8. Your review checklist (use for every task)

1. Does the build pass? Do the tests pass **when you run them**?
2. Does the app still start? Does login still work (after T-005)?
3. Any new dependency in the build files? Was it approved?
4. Any new Flyway file? Was an old migration edited? (it must never be)
5. Any endpoint without a permission declaration, or with a permission different from DOC-12?
6. Does any response return an entity, a password hash or a token? Are money values strings in JSON?
7. Any `float`/`double` money, or any update/delete of confirmed financial data or append-only tables?
8. Any secret, password, or token in code, tests, logs, or commits?
9. Frontend: any permission logic only in the UI? Any data left in browser storage after logout? Any Bootstrap JavaScript or Angular Material?
10. Did `AI_STATE.md` get updated truthfully, and was the work committed with a `T-xxx:` message?

## 9. Git discipline

- Branch per phase (`phase-0-foundation`) or work on `main` with small commits.
- Commit after every task: `T-005: login, sessions and lockout`. You run the commit, the model only gives you the command.
- Tag milestones (`p0-done`, `p1-done`).
- If a model breaks something, `git diff` shows it and `git restore` undoes it. Do not let a model run destructive git or database commands without you reading them first.

## 10. Safety notes when using free models

- Free tiers may use your prompts to improve their models. **Never paste real customer data, passwords, tokens or CNIC numbers.** Use fake data in tests.
- Do not let an agent run commands you do not understand, especially deletions, database drops, or anything touching the real client laptop.
- Keep the real client database out of development entirely.
- Do not give the agent your real `.env` or secrets file. Give it a template with fake values.

## 11. When to come back to Claude

- Reviewing the first versions of hard modules (login and sessions, billing, payments, backup/restore crypto, restore orchestration, licensing).
- After T-001 to T-003: send the changes for a first review.
- Settling open questions and updating the decision log.
- Writing the delivery-time documents at the end (installation guide, user manual, administrator manual, troubleshooting guide, disaster recovery plan, deployment checklist).
- Writing a change request when a requirement changes.