# weekly-briefing Specification

## Purpose
The weekly trend and pullback briefing endpoints: each owns a distinct thesis and tolerates asset classes with no active assets.
## Requirements
### Requirement: Weekly briefing endpoints tolerate an asset class with no active assets
The system SHALL successfully compose a weekly briefing report (`POST /api/v1/weekly-trend-briefing` and `POST /api/v1/weekly-pullback-briefing`) even when one or more of the briefed asset classes (`CRYPTO`, `ETF`, `STOCK`) has zero active assets, rather than throwing an unhandled exception.

#### Scenario: An asset class with no active assets renders as "no snapshot yet"
- **WHEN** a briefed asset class has zero active assets (so no market breadth snapshot exists for it)
- **THEN** the report's regime-read section renders that asset class as "no snapshot yet" instead of the request failing

#### Scenario: A briefing request succeeds when only one asset class has active assets
- **WHEN** only `CRYPTO` has active assets and `ETF`/`STOCK` have none
- **THEN** both `POST /api/v1/weekly-trend-briefing` and `POST /api/v1/weekly-pullback-briefing` return 200 with a non-blank Markdown body

### Requirement: Each weekly briefing endpoint owns a distinct headline thesis with no duplicated candidate lists
`POST /api/v1/weekly-trend-briefing` and `POST /api/v1/weekly-pullback-briefing` SHALL NOT render the same underlying candidate list under different section titles. The trend briefing SHALL headline confluence (W1 and D1 currently aligned) and SHALL NOT render retest candidates. The pullback briefing SHALL remain the sole endpoint reporting retest candidates (W1 aligned, D1 recently counter-flipped).

#### Scenario: The trend briefing does not render retest candidates
- **WHEN** `POST /api/v1/weekly-trend-briefing` composes its report for an asset class
- **THEN** the response contains a "Confluence" section for that class but no "Retest" section

#### Scenario: The pullback briefing is the sole source of retest candidates
- **WHEN** a caller wants assets whose W1 trend is intact but whose D1 has recently flipped counter to it
- **THEN** `POST /api/v1/weekly-pullback-briefing` is the endpoint that reports them, with its `watch:` provisional-divergence annotations intact

