# ai-agent-context Specification

## Purpose
Give every coding assistant (Claude Code, Codex, Cursor, Copilot, Gemini CLI) the same committed, tool-neutral project context: one root `AGENTS.md`, which `CLAUDE.md` imports, kept short and pointer-based and free of private details while the repo is public.
## Requirements
### Requirement: One tool-neutral context file at the repo root
The repository SHALL have an `AGENTS.md` at its root, with these sections in this order: What this is, Where the decisions are, Commands, Conventions and gotchas, Git workflow, Privacy / do-not-commit rules.

#### Scenario: An assistant opens the repo
- **WHEN** any coding assistant that reads `AGENTS.md` starts work in the repo
- **THEN** it finds the six sections, including which backend is active and how to build and test it

### Requirement: Claude Code reads the same file
`CLAUDE.md` at the repo root SHALL consist of the single line `@AGENTS.md`, plus Claude-specific notes under it only if any exist.

#### Scenario: Claude Code session
- **WHEN** Claude Code loads project memory
- **THEN** it imports `AGENTS.md`, and no shared rule is held only in `CLAUDE.md`

### Requirement: Pointers over copies
`AGENTS.md` SHALL link to committed docs (`README.md`, `ARCHITECTURE.md`, `backend/java25-no-spring/developer-notes.md`, OpenSpec `design.md` files) instead of reproducing them. It SHALL copy content only from sources that are untracked or outside the repo, and only with the maintainer's approval.

#### Scenario: A rule already in developer-notes
- **WHEN** a gotcha is already documented in `developer-notes.md`
- **THEN** `AGENTS.md` refers to that section, in one line at most, rather than restating it

### Requirement: Every claim is sourced
Every command, path and rule in `AGENTS.md` SHALL be traceable to a file in the repo or to an approved maintainer note. Where a doc and the code disagree, `AGENTS.md` SHALL follow the code.

#### Scenario: A doc disagrees with the code
- **WHEN** a README or developer note describes behaviour the code no longer has
- **THEN** `AGENTS.md` describes the code's behaviour

### Requirement: No private details in the public repo
While the repo is public, `AGENTS.md` SHALL NOT contain personal emails, local filesystem paths, secret values, names of private repositories, or details of unpushed private work. It SHALL list the files that must never be committed.

#### Scenario: Secrets section
- **WHEN** a reader checks the privacy section
- **THEN** it names `.env*`, `backend/supabase/.env.local`, the per-tool AI folders and `**/reference/` as do-not-commit, and gives secret names but no values
