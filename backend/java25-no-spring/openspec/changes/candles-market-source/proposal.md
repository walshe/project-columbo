## Why

Monty draws Columbo's candles and SuperTrend in its own chart (Vela). It wants to show which exchange the prices come from, and to attach a live feed from that same source for the forming candle. History still comes from Columbo, so the SuperTrend lines and flips stay aligned with the bars. Columbo already knows each asset's source (`asset.provider`, `asset.venue`, `asset.tradingviewRef`), but `GET /api/v1/candles` exposes it only inside `tradingviewUrl`. Parsing that URL would tie clients to TradingView's symbol conventions (`.P` suffixes, `BRK.A` vs `BRK-A`). The source also varies per asset (MEXC today; Binance spot/futures and Tiingo remain in the model), so clients can't hardcode it.

## What Changes

- `CandlesResponse` gains two fields. Nothing is removed or renamed:
  - `source`: where this asset's candles are ingested from, as a nested object:
    - `provider`: the `Provider` enum name (`MEXC`, `BINANCE`, `TIINGO`)
    - `venue`: the `AssetVenue` enum name (`MEXC`, `SPOT`, `FUTURES`, `EXCHANGE`)
    - `symbol`: the ticker exactly as ingestion sends it to that source's market-data API (e.g. `BTCUSDT` on MEXC, `BRK-A` on Tiingo). This is what a client subscribes to on the source's own live API, not the TradingView spelling.
  - `exchange`: a display name for the exchange, derived by the same rule `TradingViewUrl.generateUrl` uses for its `EXCHANGE:` prefix:
    - `EXCHANGE` venue: the prefix of `tradingviewRef` (e.g. `NASDAQ` from `NASDAQ:AAPL`), or `null` when no verified ref exists
    - every other venue: `provider.name()` (e.g. `MEXC`, `BINANCE`)
- The OpenAPI description of `GET /api/v1/candles` documents both fields.
- Ingestion behaviour, the database, `GET /api/v1/symbols`, and the signals and briefing endpoints are unchanged. The existing columns already hold everything needed.

Example (current data):

```json
{
  "symbol": "BTCUSDT",
  "name": "Bitcoin",
  "assetClass": "CRYPTO",
  "exchange": "MEXC",
  "source": { "provider": "MEXC", "venue": "MEXC", "symbol": "BTCUSDT" },
  "tradingviewUrl": "https://www.tradingview.com/chart/?symbol=MEXC%3ABTCUSDT&interval=1D",
  ...
}
```

## Capabilities

### New Capabilities

_None._

### Modified Capabilities

- `candle-chart-data`: the candles response states where its data comes from (`source`) and which exchange to display (`exchange`). Existing fields are unchanged.

## Impact

- **Code** (`backend/java25-no-spring`): `api/CandlesResponse` (new fields + nested `Source` record), `api/CandlesHandler` (populate fields, OpenAPI text), `shared/TradingViewUrl` (exchange helper shared with `generateUrl`), and the ingestion package (one public helper that gives the provider-facing symbol, which `BinanceMarketDataProvider` already computes internally; refactor only, no behaviour change).
- **API**: additive, non-breaking JSON fields on `GET /api/v1/candles`. Clients that ignore unknown fields are unaffected.
- **Clients**: Monty (`~/dev/monty`) can show `exchange` and subscribe to the live feed using `source`.
- **Out of scope**: adding source/venue to `/api/v1/symbols`, signals or briefings (can follow if Monty needs it in lists); any live or streaming endpoint in Columbo (Monty connects to the source's public live API itself).
