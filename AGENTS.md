---
description: Zyntro workspace rules — mandatory pre-merge two-pass audit gate and phase branch workflow
---

# Zyntro Project Rules

These rules apply permanently across all conversations in this repository.

## Git Branching Workflow
- Work on one dedicated branch per phase (`phase-3`, `phase-4`, etc.).
- Do **not** create Pull Requests (solo workflow).
- **Always ask the user** before pushing a branch to `origin` or merging a phase branch into `main`.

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
