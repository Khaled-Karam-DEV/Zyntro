---
description: Zyntro workspace rules — persistent Obsidian knowledge base, quota-first phase workflow, and mandatory pre-merge two-pass audit gate
---

# Zyntro Project Rules

These rules apply permanently across all conversations and all models in this repository.

## Persistent Obsidian Engineering Knowledge Base (Quota-First Context Boot)
The authoritative engineering knowledge base lives in Obsidian at `C:\Users\pc\Documents\Obsidian Vault\E commerce app\`:
- `C:\Users\pc\Documents\Obsidian Vault\E commerce app\INDEX.md` — Central navigation hub & verification status rules.
- `C:\Users\pc\Documents\Obsidian Vault\E commerce app\CURRENT_STATE.md` — Exact current Git branch/`HEAD`, verified live inventory, and next action.
- `C:\Users\pc\Documents\Obsidian Vault\E commerce app\PROJECT_OPERATING_MANUAL.md` — Tech stack & versions, system architecture, DB/Redis/Typesense/API maps, UI/RTL invariants, skills registry, and 7-step phase lifecycle.
- `C:\Users\pc\Documents\Obsidian Vault\E commerce app\ROADMAP.md` — All 14 phases, dependencies, verification matrix, and tracked `M-*` milestones.
- `C:\Users\pc\Documents\Obsidian Vault\E commerce app\DECISION_LOG.md` — Locked Architectural Decision Records (`ADR-*`).
- `C:\Users\pc\Documents\Obsidian Vault\E commerce app\LESSONS_LEARNED.md` — Past audit bugs, security rules, race fixes, and PowerShell/Flutter/Next.js gotchas.
- `C:\Users\pc\Documents\Obsidian Vault\E commerce app\Phases\` — Detailed architecture & execution specs for `Phase 00` through `Phase 13`.

### Mandatory Quota-Saving Boot Rule
- At the start of any phase task or model switch, **read `CURRENT_STATE.md`, `PROJECT_OPERATING_MANUAL.md`, `LESSONS_LEARNED.md`, and the target `Phases\Phase XX - ....md` file FIRST** using `read_file`.
- **Do NOT waste quota scanning the entire repository** to rediscover tech versions, packages, endpoints, schemas, or Redis keys already documented in `PROJECT_OPERATING_MANUAL.md`. Only open specific source files required for the active task.
- Always distinguish strictly between **Pending**, **Implemented**, **Tested**, **Reviewed (2-Pass Audit)**, and **Merged** work. Never claim something is completed without verifying it.

## Mandatory 7-Step Phase Execution Workflow
1. **Context Boot:** Read the Obsidian files above and load only the relevant `SKILL.md` entries listed in `PROJECT_OPERATING_MANUAL.md`.
2. **Phase Branch Creation:** Work on one dedicated branch per phase (`phase-7`, `phase-8`, etc.) branched from clean `main`. Do **not** create Pull Requests (solo workflow).
3. **Brainstorming & Edge-Case Gate (STOP FOR APPROVAL):** Before writing feature code for a new phase, brainstorm the scope across Backend + DBs + Web + Mobile, edge cases, failure modes, and any deferred `M-*` milestones. Present the plan to the user and **wait for explicit approval** before coding.
4. **Implementation & Testing:** Reuse existing shared DRY helpers (`ProductProjectionSupport`, `SearchCriteriaSupport`, `SpecValidationService`, `CatalogValidationSupport`, `useCatalogSearch`, `ZyntroApiClient`), maintain bilingual EN/AR + Western digits (`0-9`) + `dir="ltr"` tech tokens, and verify with `mvn test`, `npm.cmd run lint`, `npm.cmd run build`, `flutter analyze`, and `flutter test`.
5. **Mandatory Pre-Merge Audit Gate (STOP FOR APPROVAL):** Run the Two-Pass Practical Codebase Audit below before merging into `main`.
6. **Merge & Push Gate (ALWAYS ASK FIRST):** **Always ask the user** before merging a phase branch into `main` or pushing any branch to `origin`.
   - **Mandatory Pre-Commit / Pre-Push Secret & Artifact Gate:** Before **every** `git commit` or `git push`, verify zero sensitive files (`.env`, `.pem`, `.key`, `*credential*`, `*secret*`, `*.keystore`) or build noise (`tsconfig.tsbuildinfo`) are staged (`git diff --cached --name-only`), and scan staged diffs (`git diff --cached`) for secret/token patterns (`sk_`, `pk_`, `AKIA`, `ghp_`, `eyJ`, hardcoded passwords). Never push if anything sensitive matches.
7. **Post-Phase Obsidian Knowledge Base Sync:** Whenever a phase finishes and merges, immediately:
   1. Update its `Phases\Phase XX - ....md` document.
   2. Update `CURRENT_STATE.md`.
   3. Update `ROADMAP.md`.
   4. Record new architectural decisions in `DECISION_LOG.md`.
   5. Record reusable lessons and bug fixes in `LESSONS_LEARNED.md`.
   6. Update `PROJECT_OPERATING_MANUAL.md` if architecture, endpoints, schemas, or conventions changed.
   7. Verify that all Obsidian documentation links and statuses are 100% consistent without duplicating large blocks across files.

### Swarm Execution Playbook (When User Explicitly Invokes `/swarm`)
- **Recommended Phases:** Use `/swarm` only when explicitly invoked by the user (best for large 3-surface phases: **Phases 09, 10, 11, 13**; prefer Single Agent / `Orchestrator` on **Phases 07, 08, 12** to save quota).
- **Contract First:** Complete Step 2 Brainstorming and lock exact REST JSON DTO field names in `Phases\Phase XX - ....md` **before** spawning workers — never brainstorm inside a swarm.
- **Directory Sharding & Quota-Smart Models:** Partition `workspace: "share"` workers strictly by folder (`backend/` vs. `web/` vs. `mobile/`) so merges into `phase-X` are conflict-free; instruct every worker brief to read `PROJECT_OPERATING_MANUAL.md`, `LESSONS_LEARNED.md`, and `Phases\Phase XX` first instead of scanning unrelated folders; optionally pin lighter models (e.g., Hydrogen) to UI workers while keeping Coordinator + Backend ACID logic on high-reasoning models.
- **Cleanup & Unified Audit:** Merge verified worker branches into `phase-X`, `kill` finished workers so temporary `swarm-*` git worktrees do not linger, and run the **Pre-Merge Two-Pass Audit** as **one unified pass** across integrated `phase-X`.

## Mandatory Pre-Merge Audit Gate
Before merging any phase branch into `main`, **always stop, ask the user first**, and run a **two-pass practical codebase audit**:
- **Practical scope:** No new abstractions the user didn't ask for, and no rewriting working code just to make it cleaner. The smallest change that solves the problem is the right one.

### Before You Start
Read the README, package manifests, config and deployment files, and entry points, then report:
- Detected stack (language, framework, package manager)
- What the app does (1–2 sentences)
- Exposure (public internet, internal, or local only — and what it is based on; assume public if unsure)
- Sensitive data handled (payments, personal data, auth tokens, or none)
- Build, test, and lint commands found and which ones will verify changes
- Test coverage summary (if none exist, never call a change "safe" or "functionally equivalent"; flag riskiest changes and missing quick tests)
- Directories covered vs. skipped (skip generated, vendored, and build-output directories; prioritize auth, user input, payments, and external calls)

### Pass 1: Find and Report (Read-Only, No Code Changes)
Number every finding (`S1`, `S2`, `D1`, ...) and report **one table per section**, sorted by severity (`Critical`, `High`, `Medium`, `Low`), with:
- **Where** (file and line)
- **What and why it matters** (1–2 sentences)
- **Severity** & **Confidence** (`Confirmed` vs. `Suspected`)
- **Suggested fix** and whether it changes behavior

Only report verified findings you read and traced (no unverified pattern matches):
1. **Security** (priority): hardcoded secrets (check git history + flag rotation), injection/validation gaps, broken auth/authorization (IDOR), sensitive data in logs/localStorage/URLs/errors, unsafe execution, overly open CORS, missing CSRF.
2. **Dependencies**: run package manager vulnerability scans (`npm audit`, Maven/Flutter equivalents) + list outdated packages (current -> latest, marking major upgrades).
3. **Duplication and reuse**: copy-pasted logic/UI likely to drift and cause bugs.
4. **Obvious cleanups**: dead code, unused imports/variables, overly long multi-job functions, misleading names (no architectural proposals).
5. **Health checks**: missing error handling around network/IO, obvious performance issues (N+1 queries, unpaginated large lists), and other brief risks.

End Pass 1 with a short priority list of what to fix first and **stop to wait for the user's explicit approval by finding number**.

### Pass 2: Fix (Only Approved Findings)
- Create/use a clean branch and make **one separate commit per group**:
  1. **Security fixes** (state exact caller/user behavior changes)
  2. **Dependencies** (patch and minor updates + lockfile only; defer major upgrades with a one-line migration note)
  3. **Cleanups** (only approved ones; must not change behavior)
- Run build and tests after each group and report exact commands and output. Stop immediately if a command fails or if anything `Critical` is discovered during fixes.
- Do not change business logic without asking; flag large rewrites or breaking upgrades and leave them alone.
- End with the Final Summary (fixed security findings + behavior changes, secrets needing rotation, packages updated/deferred, cleanups applied, verified vs. unverified items, and open decisions).
