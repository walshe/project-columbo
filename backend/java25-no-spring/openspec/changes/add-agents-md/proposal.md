## Why

The repo has no AI context file that every coding assistant reads. Project knowledge sits in several places:
- `README.md`, `ARCHITECTURE.md` and `backend/java25-no-spring/developer-notes.md`;
- three OpenSpec instances;
- an obsolete, Spring-only `.junie/guidelines.md`;
- gitignored per-tool folders (`.claude/`, `.gemini/`);
- one developer's private assistant memory.

An assistant that lands here (Claude, Codex, Cursor, Copilot, Gemini CLI) doesn't know three things:
- which backend is active;
- where the decisions are recorded;
- the build gotchas, such as needing JDK 25 while the default JDK is 21, and needing `mvn clean` after switching branches.

The repo is public, so this file also has to say what must never be committed.

## What Changes

- Add a root `AGENTS.md`, the tool-neutral convention. It has six short sections:
  - What this is
  - Where the decisions are
  - Commands
  - Conventions and gotchas
  - Git workflow
  - Privacy / do-not-commit rules

  It points to committed docs instead of copying them. It copies in only shared rules from untracked or out-of-repo notes, and only with the maintainer's OK.
- Add a root `CLAUDE.md` containing the single line `@AGENTS.md`, so Claude Code reads the same file. No `CLAUDE.md` exists today, so nothing needs migrating.
- Leave `GEMINI.md`, `.cursorrules` and `.github/copilot-instructions.md` uncreated: Codex, Cursor, Copilot and Gemini CLI read `AGENTS.md` directly or can be pointed at it.
- No code, schema, API or CI changes.

## Capabilities

### New Capabilities
- `ai-agent-context`: a single committed, tool-neutral context file at the repo root, which every assistant-specific file defers to. It covers what the file contains, how it stays short and pointer-based, and what it must never contain while the repo is public.

### Modified Capabilities
<!-- None: no runtime behaviour changes. -->

## Impact

- New files: `/AGENTS.md`, `/CLAUDE.md`.
- No effect on the `backend/java25-no-spring` build or tests. CI path filters (`backend/java25-no-spring/src/**`, `pom.xml`) don't match, so neither `test` nor `e2e` runs. `pr_agent` still reviews the PR.
- This change lives in `backend/java25-no-spring/openspec`, the only OpenSpec instance with active work, even though its output is at the repo root. The repo root has no OpenSpec instance of its own.
- Branch: `docs/agents-md`, cut from an up-to-date `main`. This change's OpenSpec files are committed alongside.
