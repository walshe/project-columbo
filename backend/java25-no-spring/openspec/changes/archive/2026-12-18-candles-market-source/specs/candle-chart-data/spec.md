## ADDED Requirements

### Requirement: Candles response identifies its data source
`GET /api/v1/candles` SHALL include a `source` object with `provider` (the asset's `Provider` enum name), `venue` (the asset's `AssetVenue` enum name) and `symbol`. `source.symbol` SHALL be the identifier ingestion sends to that source's market-data API for this asset, produced by the same code path ingestion uses, and not `asset.symbol` copied blindly. `source` SHALL be present for every successful (200) response.

#### Scenario: MEXC asset
- **WHEN** candles are requested for `BTCUSDT` (provider MEXC, venue MEXC)
- **THEN** `source` is `{ "provider": "MEXC", "venue": "MEXC", "symbol": "BTCUSDT" }`

#### Scenario: Tokenized equity on MEXC
- **WHEN** candles are requested for `AAPLONUSDT` (provider MEXC, venue MEXC)
- **THEN** `source.provider` is `MEXC` and `source.symbol` is `AAPLONUSDT`

#### Scenario: Binance asset whose stored symbol lacks the quote suffix
- **WHEN** candles are requested for a SPOT or FUTURES asset whose stored symbol is `BTC`
- **THEN** `source.symbol` is `BTCUSDT`, the symbol Binance ingestion actually requests

#### Scenario: Real equity on Tiingo
- **WHEN** candles are requested for an EXCHANGE-venue asset with provider TIINGO and stored symbol `BRK-A`
- **THEN** `source` is `{ "provider": "TIINGO", "venue": "EXCHANGE", "symbol": "BRK-A" }`

### Requirement: Candles response names the display exchange
`GET /api/v1/candles` SHALL include `exchange`, derived by the same rule that picks the `EXCHANGE:` prefix of `tradingviewUrl`. For an EXCHANGE-venue asset, it SHALL be the part of `tradingviewRef` before the first `:`, or `null` when the asset has no verified (non-blank) `tradingviewRef`. For every other venue, it SHALL be `provider.name()`. Whenever `tradingviewUrl` is non-null, `exchange` SHALL equal the exchange prefix inside it.

#### Scenario: MEXC asset
- **WHEN** candles are requested for a MEXC-venue asset
- **THEN** `exchange` is `"MEXC"`

#### Scenario: Binance spot or futures asset
- **WHEN** candles are requested for a SPOT or FUTURES asset with provider BINANCE
- **THEN** `exchange` is `"BINANCE"`

#### Scenario: Real equity with a verified ref
- **WHEN** candles are requested for an EXCHANGE-venue asset whose `tradingviewRef` is `NASDAQ:AAPL`
- **THEN** `exchange` is `"NASDAQ"` and `source.provider` is `TIINGO`

#### Scenario: Real equity without a verified ref
- **WHEN** candles are requested for an EXCHANGE-venue asset with no `tradingviewRef`
- **THEN** `exchange` is `null`, `tradingviewUrl` is `null`, and `source` is still present

### Requirement: Existing candles fields are unchanged
Every field already in the `GET /api/v1/candles` response (`symbol`, `name`, `assetClass`, `timeframe`, `tradingviewUrl`, `hasMore`, `candles`, `supertrend`, `signals`, `lastIngestionAt`, `candlesThrough`, `stale`) SHALL keep its name, type and meaning.

#### Scenario: Existing client
- **WHEN** a client that ignores unknown fields calls `GET /api/v1/candles`
- **THEN** it receives the same values for every pre-existing field as before this change

### Requirement: Source fields are documented in OpenAPI
The OpenAPI description of `GET /api/v1/candles` SHALL document `exchange` (display label, nullable, how it is derived) and `source` (provider, venue, and that `symbol` is the provider-native ticker for subscribing to that source's own live API, not the TradingView spelling).

#### Scenario: Fields described in OpenAPI document
- **WHEN** a client fetches the OpenAPI document
- **THEN** the `GET /api/v1/candles` description explains `exchange` and `source`, including when `exchange` is null
