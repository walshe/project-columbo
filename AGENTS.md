# AGENTS.md

Context for any coding assistant (Claude Code, Codex, Cursor, Copilot, Gemini CLI) working in this repo.
Keep it short and point to other files. Update it in the same PR as any change that makes it wrong.
`CLAUDE.md` and `GEMINI.md` each import this file (`@AGENTS.md`), so Claude Code and Gemini CLI read the same rules.

## What this is

Project Columbo is a deterministic market-signal engine. It is not a trading bot: it never predicts prices or places trades.
- It ingests daily OHLCV candles, rolls them up into weekly candles, and computes SuperTrend.
- It detects bullish/bearish flips and aggregates market breadth.
- It serves the results over a REST API as JSON, Markdown reports and watchlists.

The repo holds **three independent backends** of the same engine. They share no code, schema or database:

| Backend | Stack | Status |
|---|---|---|
| `backend/java25-no-spring` | Java 25, no framework, Javalin, plain JDBC, Flyway, Postgres | **Active: almost all current work happens here.** CI covers only this module. |
| `backend/java` | Spring Boot, JPA/Hibernate | Original implementation. No work in progress. |
| `backend/supabase` | Postgres + Deno edge functions | Evaluation stack. No work in progress. |

In the active module, MEXC (public klines API, no key) is the only active data source. The Binance and Tiingo clients still exist, but their assets are deactivated (migration `V26`). The API is used by a separate private chart frontend and by an AI agent as a tool.

- Concepts and the invariants every backend keeps: [`ARCHITECTURE.md`](ARCHITECTURE.md)
- Overview and backend index: [`README.md`](README.md)
- Active module:
  - [`backend/java25-no-spring/README.md`](backend/java25-no-spring/README.md): run, env vars, endpoints
  - [`backend/java25-no-spring/developer-notes.md`](backend/java25-no-spring/developer-notes.md): package tour, pipeline, conventions, known gotchas. **Read this before changing code there.**

## Where the decisions are

- **OpenSpec**: lives per backend at `backend/<name>/openspec/`. Work in `backend/java25-no-spring` (`cd` there first); it is the only configured instance. `backend/java/openspec/` holds history only (its `config.yaml` is the empty template), and `backend/supabase` has none.
  - `openspec/specs/`: current specs.
  - `openspec/changes/<name>/`: changes in progress, one folder each, holding `proposal.md`, `design.md`, `specs/` and `tasks.md`.
  - `openspec/changes/archive/<date>-<name>/`: shipped changes. **Their `design.md` files are the main decision record**: read the relevant one before changing an area. Examples:
    - `supertrend-core-java25-rewrite`: why no Spring, why Javalin and plain JDBC.
    - `migrate-to-mexc-provider`
    - `add-asset-venue-routing`
    - `update-supertrend-settings-and-flip-timing`
    - `optimize-pipeline-per-asset-computation`
  - Archiving a change merges its spec deltas into `openspec/specs/` (`openspec archive <name>`). Do it once the change is merged and its post-deploy checks are done.
  - `openspec/config.yaml` holds the module context and per-artifact authoring rules that the OpenSpec CLI adds to every proposal, design, spec and tasks prompt. Update it when a convention changes.
  - The `/opsx:*` commands and OpenSpec skills are generated per tool into gitignored folders, so a fresh clone has none. Generate them from the module directory with `openspec init --tools <tool>` (e.g. `claude`, `codex`, `cursor`, `gemini`; `openspec init --help` lists all). It keeps the existing `config.yaml`. They all read the same rules from `config.yaml` through `openspec instructions`.
- **Work in progress**: run `openspec list` (from the module directory) for open changes and task counts. To resume a change, open its `tasks.md`, or run `openspec instructions apply --change <name>`.
- **Living conventions**: `developer-notes.md`, especially "Known gotchas".
- **History**: `archive/` (pre-OpenSpec planning, stories and the original PRD-era docs) and `backend/java/openspec/changes/archive/`. These no longer describe the current system.
- `.junie/guidelines.md` is Spring Boot guidance for `backend/java` only. It does not apply to the Java 25 module; its first lines say so and point here.

## Commands

The active module is `backend/java25-no-spring`. Run everything from that directory.

| What | Command | Notes |
|---|---|---|
| Fast test suite | `mvn test` | Needs **Docker**: Testcontainers starts Postgres. CI runs this. |
| End-to-end | `mvn verify -Pe2e` | **Slow** (~3–5 min). Builds the app's Docker image and runs Postgres plus WireMock containers. Opt-in, and CI runs it after `test`. |
| Clean test (after switching branch) | `mvn clean test` | See gotchas. |
| Package | `mvn clean package -DskipTests` | |
| Dev run | `docker compose up -d` (Postgres only), then `mvn compile exec:java -Dexec.mainClass=walshe.projectcolumbo.supertrend.Main` | Requires `SUPERTREND_BACKFILL_START` (e.g. `2024-07-01T00:00:00Z`). See the README for the other env vars. |
| Full stack in Docker | `docker compose --profile prod up -d --build` | |
| Validate an OpenSpec change | `openspec validate <name> --strict` | |

- **Toolchain**: JDK 25 (Temurin) and Maven 3.9.x, pinned in `.sdkmanrc`.
- **No linter or formatter** is configured.
- **Live and paid services:**
  - Tests never call real market-data providers; e2e stubs them with WireMock.
  - A running app calls MEXC's public API.
  - `TIINGO_API_KEY` is **optional**: Tiingo is only used if it is set.
  - The `pr_agent` review bot runs on a paid LLM key (a repo secret) on every PR open and every `/review` comment.
- **Other backends:**
  - `backend/java`: see its README (Docker Compose).
  - `backend/supabase`: `supabase start`, then `deno test tests/ --allow-all`.

## Conventions and gotchas

**Engine invariants** (details in `ARCHITECTURE.md`):
- Compute only on finalized candles.
- Anchor signals to the candle close time, in UTC.
- Upserts are idempotent on `(asset, timeframe, close_time)`.
- Only one pipeline run per timeframe at a time.

**Java 25 module:**
- `Main.main()` is the whole composition root; there is no DI container. Wire new services and handlers there.
- **JDK version**: a machine's default `java` may be JDK 21, which fails with "release version 25 not supported". Point `JAVA_HOME` at a JDK 25, or run `sdk env`.
- **Run `mvn clean test` after switching branches.** Compiled Flyway migrations left in `target/classes/db/migration` from another branch break migration tests on this one.
- **API docs are the `@OpenApi` annotations on each handler.** They are the only API reference, and an AI agent reads them, so every endpoint and parameter needs a full description: format, example, default, and edge cases such as an empty result. `OpenApiDocumentationIntegrationTest` checks that endpoints are documented.
- **Library policy**: prefer JDK facilities, but a small, established library is fine when it's the pragmatic choice (Jackson, Flyway, HikariCP and SLF4J are in use). Don't hand-roll a parser or serializer just to avoid a dependency.
- **Verify non-routine SQL/DDL against a real Postgres** (Testcontainers or `psql`) before writing it into a design. Example: an enum `::text` cast is not `IMMUTABLE`, so it can't be used in an index expression. Likewise, check a library's real runtime behaviour (`javap -p -c`) when its docs disagree with what you observe.
- **Tests:**
  - A test class's `@Container` Postgres is shared by all its test methods. Queries that read across all assets will see other tests' rows, so isolate them with a separate timeframe or an explicit `DELETE`.
  - javalin-testtools `client.post(path, obj)` always JSON-serializes `obj`. Use `client.request(path, b -> b.post(RequestBody.create(...)))` to send a raw body.
- **Enum query params** need `config.validation.register(...)` in `ApiServer`. Otherwise the request fails with a 500 at request time.
- More, including stored gaps never self-filling and the W1 open-time display rule: `developer-notes.md` → "Known gotchas" and "Domain conventions".

## Git workflow

- **Branches**: one branch per change, off an up-to-date `main`, named `feat/…`, `fix/…`, `chore/…` or `docs/…`.
- **Commits**: Conventional Commits with a module scope, e.g. `feat(java25): add GET /api/v1/candles chart-ready OHLC endpoint`, `fix(java25): …`, `perf(java25): …`, `docs: …`.
- **Feature flow**: OpenSpec propose, then implement against `tasks.md` (ticking tasks off), then self-review, then open a PR to `main`.
- **Before calling a PR ready**:
  - Run `gh pr checks <n>`. Every check must pass: `test`, `e2e` and `pr_agent`.
  - Read the `pr_agent` review comment. It is noisy but has caught real bugs. Verify a finding is wrong before dismissing it.
  - `pr_agent` only reviews when a PR is opened or reopened. Comment `/review` to make it look at newer commits.
- **Merge**: the maintainer confirms the merge, and PRs are **squash-merged** with the branch deleted. Afterwards, do any post-deploy checks and archive the OpenSpec change (`openspec archive <name>`).
- **Images**: a push to `main` that touches the module builds and publishes the Docker image to GHCR (`docker-publish.yml`).

## Privacy / do-not-commit rules

**This repository is public.**

- **Never commit:**
  - `.env` and `.env.*`, and `backend/supabase/.env.local`.
  - Any API key, token, password or Supabase service-role key.
  - Per-tool AI folders: `.claude/`, `.gemini/`, `.qwen/`, `.junie/`, `.codex/`, `.cursor/`, and a `.github/` that `openspec init` creates inside a backend folder. The one exception is the legacy tracked `.junie/guidelines.md`.
  - IDE folders (`.idea/` beyond what is already tracked, `.vscode/`).
  - `**/reference/` (large local data dumps).
  - Build output (`**/target/`, `**/build/`).
- **Secret names in use** (values live only in local `.env` files and repo secrets): `TIINGO_API_KEY`, `COINGECKO_API_KEY`, `SUPABASE_SERVICE_ROLE_KEY`, `DEEPSEEK_API_KEY` (a CI secret).
- **Never write any of these** into code, docs, OpenSpec files, commit messages or PR text:
  - personal emails or local filesystem paths;
  - names or details of private repositories or unpublished work;
  - client names;
  - third-party proprietary material.
- Stage files by name, not with `git add -A`, so ignored-but-present or untracked notes don't slip in.
