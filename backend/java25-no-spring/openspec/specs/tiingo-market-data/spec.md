# tiingo-market-data Specification

## Purpose
Ingest real-equity daily candles from Tiingo (adjusted prices, dollar-notional volume). Tiingo assets are currently deactivated.
## Requirements
### Requirement: Real-equity asset onboarding via Tiingo
The system SHALL support onboarding assets sourced from Tiingo as real, exchange-traded equities — distinct from the existing tokenized Binance STOCK/ETF assets. Each Tiingo-sourced asset SHALL be stored with `provider = TIINGO`, `asset_class = STOCK`, `venue = EXCHANGE`, and a populated human-readable `name`. Onboarding a Tiingo asset SHALL NOT deactivate, modify, or otherwise affect any existing tokenized Binance asset for the same underlying company — both SHALL be able to exist as independent, simultaneously active rows.

#### Scenario: A Tiingo asset and its tokenized Binance counterpart coexist
- **WHEN** a Tiingo-sourced asset is onboarded for a company that already has an active tokenized Binance asset (e.g. real `AAPL` alongside the existing tokenized `AAPLUSDT`)
- **THEN** both rows remain active and independently ingested, with no deduplication or linkage between them

#### Scenario: A Tiingo asset is onboarded with a populated display name
- **WHEN** a Tiingo-sourced asset is inserted
- **THEN** its `name` column is populated with the company's real display name, not left null

### Requirement: Tiingo daily candle retrieval uses split/dividend-adjusted prices
The system SHALL fetch daily OHLC candles for Tiingo-sourced assets using Tiingo's split/dividend-adjusted price fields (`adjOpen`/`adjHigh`/`adjLow`/`adjClose`/`adjVolume`), not the raw unadjusted fields, so a stock split or dividend event does not appear as a discontinuous price jump in the stored candle series.

#### Scenario: A split event does not create a false price gap
- **WHEN** a Tiingo-sourced asset's underlying company undergoes a stock split during the ingested date range
- **THEN** the candles persisted for that asset reflect Tiingo's split-adjusted values, not the raw pre-adjustment prices

### Requirement: Tiingo API authentication
The system SHALL authenticate all requests to Tiingo's API using an API key sourced from the `TIINGO_API_KEY` environment variable, consistent with how other provider and ingestion configuration is sourced from the environment in this system.

#### Scenario: Missing API key
- **WHEN** `TIINGO_API_KEY` is not configured in the environment
- **THEN** the system starts without constructing a Tiingo client or routing the `EXCHANGE` venue, and never sends an unauthenticated Tiingo request (see `market-data-ingestion`: Tiingo assets can be deactivated without a required credential)

### Requirement: Candle volume is dollar-notional value, consistent across providers
The system SHALL store each candle's `volume` as the dollar-notional value traded (price times shares/units traded) regardless of which provider it was sourced from, so that a cross-provider comparison or aggregation of `volume` (e.g. a liquidity ranking) is meaningful.

#### Scenario: A Tiingo-sourced candle's volume is dollar-notional, not a raw share count
- **WHEN** a daily candle is ingested for a Tiingo-sourced (`EXCHANGE`-venue) asset
- **THEN** its stored `volume` equals the split/dividend-adjusted shares traded multiplied by the split/dividend-adjusted close price, not the raw share count alone

#### Scenario: Historical Tiingo candles are corrected to the same convention
- **WHEN** a Tiingo-sourced candle was ingested before this convention was established
- **THEN** its stored `volume` is corrected (via a one-time migration) to the dollar-notional value derived from its own already-adjusted stored close price

