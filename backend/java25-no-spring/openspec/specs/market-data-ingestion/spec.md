# market-data-ingestion Specification

## Purpose
Fetch finalized D1 candles per active asset from the provider for its venue, persist them idempotently, isolate per-asset failures, roll D1 up to W1, and run one ingestion at a time per timeframe.
## Requirements
### Requirement: Daily candle fetch from the asset's provider
The system SHALL fetch daily OHLC candles per active asset from that asset's configured provider (Binance's public klines API, Tiingo's daily prices API, or MEXC's public klines API), routed to the venue (`SPOT`, `FUTURES`, `EXCHANGE`, or `MEXC`) configured for that asset, using an incremental time window computed from each asset's last stored D1 close time (or the configured backfill-start date if no candles are stored yet) through the current UTC-midnight boundary. Spot and futures are separate Binance products with separate hosts and separate klines paths; `EXCHANGE` routes to Tiingo; `MEXC` routes to MEXC's own klines endpoint, covering CRYPTO, STOCK, and ETF asset classes through that single venue. An asset's venue determines both which provider and which endpoint its candles come from.

#### Scenario: Incremental fetch for an asset with existing candles
- **WHEN** ingestion runs for an asset that already has D1 candles stored
- **THEN** the system requests only candles with open time after the asset's last stored close time, up to the current UTC-midnight boundary, from that asset's configured venue

#### Scenario: Initial backfill for an asset with no candles
- **WHEN** ingestion runs for an asset with no D1 candles stored yet
- **THEN** the system requests candles starting from the configured backfill-start date, from that asset's configured venue

#### Scenario: A MEXC asset in the same run as a dormant Binance/Tiingo asset is fetched independently
- **WHEN** an ingestion run includes at least one active `MEXC`-venue asset, with no active `SPOT`/`FUTURES`/`EXCHANGE`-venue assets remaining
- **THEN** the `MEXC` asset is fetched from MEXC's klines endpoint, and the run completes without requiring a Binance or Tiingo client to be configured

### Requirement: Idempotent candle persistence
The system SHALL persist candles keyed uniquely by `(asset, timeframe, close_time)`. Re-ingesting a candle that already exists with identical OHLC values SHALL be a no-op; re-ingesting with different values SHALL update the stored row and log a warning identifying the revision — the system SHALL never insert a duplicate row for the same key.

#### Scenario: Re-ingesting identical data is a no-op
- **WHEN** a candle is ingested whose `(asset, timeframe, close_time)` already exists with identical OHLC values
- **THEN** no database write occurs and no warning is logged

#### Scenario: Re-ingesting revised data updates and warns
- **WHEN** a candle is ingested whose `(asset, timeframe, close_time)` already exists but with different OHLC values
- **THEN** the stored row is updated to the new values and a warning is logged identifying the asset, timeframe, and close time

### Requirement: Per-asset error isolation
A provider error for one asset SHALL NOT abort ingestion for other assets in the same run. The system SHALL record an error count and a truncated sample of errors on the run record, and SHALL continue processing remaining assets.

#### Scenario: One asset's provider error does not block others
- **WHEN** Binance returns an error for one asset during a run covering multiple assets
- **THEN** ingestion continues for the remaining assets, and the failed asset is counted in the run's error count with its error captured in the error sample

### Requirement: Invalid-symbol assets are deactivated
When a provider (MEXC or Binance, which share the invalid-symbol error shape) responds with an invalid-symbol error for an asset, the system SHALL mark that asset inactive so future runs skip it, rather than repeatedly failing on it.

#### Scenario: Asset deactivated after invalid-symbol response
- **WHEN** the asset's provider responds with its invalid-symbol error code for that asset's symbol
- **THEN** the system marks that asset inactive and does not include it in subsequent ingestion runs

### Requirement: D1-to-W1 rollup
The system SHALL derive weekly (W1) candles from finalized D1 candles by grouping into Monday-start weeks, emitting a W1 candle only when exactly 7 source D1 candles are present for that week and the last of those 7 is finalized.

#### Scenario: Complete week produces a W1 candle
- **WHEN** exactly 7 finalized D1 candles exist for a Monday-start week for an asset
- **THEN** the system emits one W1 candle for that week (open = first day's open, close = last day's close, high = week max, low = week min, volume = week sum)

#### Scenario: Incomplete week produces no W1 candle
- **WHEN** fewer than 7 D1 candles exist for a given week, or the 7th candle is not yet finalized
- **THEN** the system does not emit a W1 candle for that week

### Requirement: Backfill window sufficient for W1 warm-up
The system SHALL validate at startup that the configured backfill-start date provides at least 20 weekly candles (147 days) of history, and SHALL fail to start if it does not — since W1 SuperTrend's ATR(10) requires that much warm-up history on rolled-up weekly candles.

#### Scenario: Startup fails with insufficient backfill window
- **WHEN** the configured backfill-start date is less than 147 days before the current date
- **THEN** the system fails to start with an explicit error identifying the shortfall

### Requirement: Per-asset venue routing
Every asset SHALL have a venue (`SPOT`, `FUTURES`, `EXCHANGE`, or `MEXC`) determining which market data client its candles are fetched from. Venue SHALL be a property of the asset, independent of its asset class — an asset class does not uniquely determine venue. `MEXC` SHALL be used for assets sourced from MEXC's klines API, regardless of whether the asset's class is `CRYPTO`, `STOCK`, or `ETF`.

#### Scenario: A crypto asset can be futures-only
- **WHEN** a `CRYPTO`-class asset is only listed on Binance futures, not spot
- **THEN** its venue is `FUTURES`, and ingestion fetches it from the futures endpoint despite its class being `CRYPTO`

#### Scenario: A MEXC-sourced stock and a MEXC-sourced crypto asset share one venue
- **WHEN** a `STOCK`-class asset and a `CRYPTO`-class asset are both sourced from MEXC
- **THEN** both have venue `MEXC` and are both fetched via `MexcMarketDataProvider`, unlike Binance where asset class and venue can diverge (spot vs. futures) or Tiingo where `EXCHANGE` is reserved for real equities only

### Requirement: Single-flight ingestion run lock is provider-agnostic
The system SHALL allow at most one ingestion pipeline run per timeframe to be in the `RUNNING` state at any time, independent of any provider concept. A request to start a run for a timeframe that already has a `RUNNING` run SHALL be rejected, regardless of how either run was triggered.

#### Scenario: A second trigger for the same timeframe is rejected while one is running
- **WHEN** an ingestion run for a timeframe is `RUNNING` and a new run is requested for that same timeframe
- **THEN** the new request is rejected with an already-running error, not accepted to run concurrently

#### Scenario: The ingestion trigger endpoint does not accept a provider parameter
- **WHEN** `POST /api/v1/internal/ingestion/run` is called
- **THEN** its request body accepts only an optional `timeframe` field; any provider-scoping of the triggered run is not possible, since a single run always processes every active asset regardless of provider

### Requirement: Candle and indicator upserts are atomic under concurrent writes
The system SHALL persist a candle or indicator result for a given `(asset, timeframe, close_time)` via a single atomic database operation, such that two concurrent writes for the same key converge to a consistent final state rather than one of them failing with a constraint-violation error.

#### Scenario: Two concurrent upserts for the same new key both succeed
- **WHEN** two concurrent writes attempt to persist a candle (or indicator result) for the same asset, timeframe, and close time that does not yet have a stored row
- **THEN** exactly one insert and one update occur (or one insert and one no-op if the values are identical), and neither write raises an unhandled constraint-violation error

### Requirement: A zero-candle fetch during an expected window is logged
The system SHALL log a warning when a market data provider is queried for an asset's candles during a window where new data was expected (i.e. the asset was not already fully up to date) but the provider returns zero candles, distinguishing this case from "already up to date" in the logs.

#### Scenario: A provider returns an empty but valid response
- **WHEN** ingestion fetches candles for an asset whose last stored close time is before the current fetch window's end, and the provider's response contains zero candles
- **THEN** a warning is logged identifying the asset, distinct from the debug-level "no new candles required" case for an asset that was already caught up

### Requirement: Per-asset pipeline computation uses a bounded number of database connections
The system SHALL perform all database operations for a single asset's per-run indicator or signal-state computation using one reused database connection, regardless of how many individual rows that asset's computation needs to read or write in that run.

#### Scenario: A backfill requiring many new rows for one asset does not multiply connection acquisitions
- **WHEN** an asset's per-run computation needs to persist many new rows (e.g. during a historical backfill covering many days)
- **THEN** the number of database connections acquired for that asset's computation does not scale with the number of rows persisted

### Requirement: Binance is crypto-only; real equities are sourced from Tiingo
The system SHALL NOT source STOCK or ETF asset data from Binance's tokenized perpetual contracts. Binance-provider assets SHALL be limited to the `CRYPTO` asset class, capped at a fixed maximum count by earliest onboarding order. Tiingo-provider assets SHALL likewise be capped at a fixed maximum count by earliest onboarding order.

#### Scenario: A previously-onboarded tokenized STOCK/ETF asset is deactivated
- **WHEN** a Binance-provider asset has asset class `STOCK` or `ETF`
- **THEN** it is deactivated (not deleted), preserving its historical data

#### Scenario: Onboarding beyond the cap deactivates the newest excess assets, not the earliest
- **WHEN** more than the capped number of assets exist for a provider
- **THEN** the assets retained active are the ones with the earliest insertion order (lowest id), and the excess (most recently added) are deactivated

### Requirement: Binance and Tiingo assets can be deactivated without a required credential
The system SHALL NOT require `TIINGO_API_KEY` to be configured at startup once no active asset uses the `EXCHANGE` venue. When `TIINGO_API_KEY` is absent, the system SHALL start successfully without constructing a Tiingo client or an `EXCHANGE` entry in the venue-routing map.

#### Scenario: Startup succeeds with Tiingo fully dormant
- **WHEN** `TIINGO_API_KEY` is not set in the environment and no active asset has venue `EXCHANGE`
- **THEN** the application starts successfully and ingestion runs complete without attempting to construct or call a Tiingo client

#### Scenario: Startup still supports Tiingo when reactivated
- **WHEN** `TIINGO_API_KEY` is set in the environment
- **THEN** a Tiingo client is constructed and wired to the `EXCHANGE` venue exactly as before, so reactivating Tiingo-provider assets requires no code change — only setting the key and flipping `active` back to true

