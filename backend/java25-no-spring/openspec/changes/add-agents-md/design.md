## Context

The repo is public and has no AI context file. Project knowledge is in several places:
- `README.md`, `ARCHITECTURE.md`, and `backend/java25-no-spring/{README.md,developer-notes.md}`;
- three per-backend OpenSpec instances. Many shipped changes in `backend/java25-no-spring/openspec/changes/` were never archived, so their `design.md` files are the decision record;
- a Spring-only `.junie/guidelines.md`;
- gitignored per-tool folders such as `.claude/` and `.gemini/`. These hold commands and skills, not prose notes;
- the maintainer's own assistant notes, which live outside the repo.

There are almost no decision comments in the code: one `TODO` in `backend/java` and one `NOTE:` in `backend/supabase`. Decisions live in the OpenSpec designs.

## Goals / Non-Goals

**Goals:**
- One root `AGENTS.md` of about 150 lines or fewer. From it alone, a newcomer assistant can tell which module is active, which commands to run, where decisions are recorded, and what never to commit.
- `CLAUDE.md` is exactly `@AGENTS.md`.
- Every claim is sourced from the repo, or from a maintainer note the maintainer approved.

**Non-Goals:**
- Fixing the stale docs listed in D5. That is a separate follow-up.
- Archiving shipped OpenSpec changes.
- Removing `.junie/guidelines.md` or committing any notes files.

## Decisions

**D1: `AGENTS.md` at the root, with `CLAUDE.md` as a one-line import.**
`AGENTS.md` is the cross-tool convention; Codex, Cursor, Copilot and Gemini CLI read it. The `@AGENTS.md` import gives Claude Code the same content.
- *Rejected:* separate `GEMINI.md`, `.cursorrules` or Copilot files, because they drift apart. Symlinks, because they break on Windows checkouts and in some tools.

**D2: Point to committed docs instead of copying them.**
`developer-notes.md` is large and maintained, so `AGENTS.md` links to its sections. It repeats only rules an assistant must not miss, in one line each.

**D3: Copy shared rules from notes that aren't in the repo, with the maintainer's approval.**
These rules don't appear in any committed file:
- PR readiness: all of `gh pr checks` must pass, the `pr_agent` comment must be read, and `/review` re-triggers it.
- JDK 25 versus a default JDK 21.
- `mvn clean test` after switching branches, because stale compiled migrations break tests.
- Verify non-routine SQL against a real Postgres.
- `@OpenApi` annotations are the only API docs, and an agent consumes them.
- Library pragmatism.
- Testcontainers state is shared within a test class.
- The javalin-testtools raw-body pitfall.
- The branch → OpenSpec → self-review → squash-merge → archive workflow.

Personal details and step-by-step history are left out.

**D4: Privacy rules for a public repo.**
`AGENTS.md` does not include:
- personal emails or local paths;
- secret values (it gives secret names only);
- names or details of private repositories, unpublished work or third-party proprietary material.

Consumers of the API are described generically. The file lists the do-not-commit paths: `.env*`, `backend/supabase/.env.local`, the per-tool AI folders, `**/reference/` and build output.

**D5: When docs and code disagree, `AGENTS.md` follows the code.**
These conflicts were found and are left for a follow-up:
- **Module README:**
  - It calls `TIINGO_API_KEY` required, but `Main.java` treats it as optional.
  - It never mentions MEXC, the only active provider, or `SUPERTREND_MEXC_BASE_URL`.
  - It says the e2e test stubs only Binance.
- **`developer-notes.md`:** the `Provider`/`AssetVenue` lists leave out `MEXC`, and the opening describes Binance + Tiingo.
- **Root `README.md` / `ARCHITECTURE.md`:**
  - They name Binance as the data source and SuperTrend(10, 2). The active module uses MEXC and (10, 3.0).
  - They say one run per (provider, timeframe). Since `V20`, it is one run per timeframe.
- **`candles-market-source/tasks.md`:** task 4.1 is unticked, although the suite passed.

**D6: Add `backend/java25-no-spring/openspec/config.yaml`.**
Git history shows that no OpenSpec config with content has ever existed. The only one, now `backend/java/openspec/config.yaml`, has always been the `openspec init` template. So every proposal in this module started without project context.
- The new file gives a short `context:` that points to `AGENTS.md` and `developer-notes.md`.
- Its `rules:` record conventions the module already follows. Examples: rejected alternatives in designs; `@OpenApi` and doc updates, a full test run and a post-deploy check in tasks; no private details.
- *Rejected:* a root-level config, because the root has no OpenSpec instance. Filling in `backend/java`'s config, because that backend has no active work.

## Risks / Trade-offs

- [`AGENTS.md` drifts like the README did] → It stays pointer-based, and it states that it must be updated in the same PR as any change that makes it wrong.
- [A tool ignores `AGENTS.md`] → `CLAUDE.md` imports it. Other tools can be pointed at it later.

## Migration Plan

1. Branch `docs/agents-md` from an up-to-date `main`.
2. Add `AGENTS.md`, `CLAUDE.md` and this change's OpenSpec files.
3. Open a PR, let `pr_agent` review it, then squash-merge.

Rollback is deleting the files.
