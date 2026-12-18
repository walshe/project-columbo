## 1. Approvals before writing

- [x] 1.1 Show the maintainer the D3 list of rules copied from out-of-repo notes, and get an OK or edits for each
- [x] 1.2 Confirm the D4 privacy calls: API consumers described generically, unpublished work not mentioned

## 2. Branch

- [x] 2.1 `git switch main && git pull --ff-only`, and confirm the tree is clean
- [x] 2.2 `git switch -c docs/agents-md`

## 3. Write the files

- [x] 3.1 Write `/AGENTS.md` with the six sections in spec order, about 150 lines or fewer, pointing to committed docs (D2, D5)
- [x] 3.2 Under Commands: give the java25 `mvn test` / `mvn verify -Pe2e` / dev run / compose commands, and flag that Docker is required, that e2e is slow, that `TIINGO_API_KEY` is optional, and that `pr_agent` is paid
- [x] 3.3 Under Conventions and gotchas: give the ARCHITECTURE invariants in one line each, the approved D3 rules, and pointers to developer-notes "Known gotchas"
- [x] 3.4 Under Git workflow: branch prefixes (`feat/`, `fix/`, `chore/`, `docs/`), `type(java25): summary` commits, squash-merge, PR checks, `/review`
- [x] 3.5 Under Privacy: the do-not-commit list and secret names without values
- [x] 3.6 Write `/CLAUDE.md` as exactly `@AGENTS.md`

## 4. Check

- [x] 4.1 Re-check every command and path in `AGENTS.md` against the repo, and grep it for `/Users/`, `@gmail`, private repo names and key-like strings
- [x] 4.2 Show the maintainer the notes inventory (tracked, untracked, ignored, and what was taken from each), the D6 conflicts, and what was left out for privacy

## 5. Commit

- [x] 5.1 `git add AGENTS.md CLAUDE.md` only (OpenSpec files in a second commit, per maintainer), commit as `docs: add tool-neutral AGENTS.md and CLAUDE.md import`, and confirm `git show --stat HEAD` lists exactly those two files
- [x] 5.2 Stop and ask before pushing or opening a PR (maintainer approved push + PR, including these OpenSpec files)
