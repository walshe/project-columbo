## Context

`GET /api/v1/candles` (`CandlesHandler`, `CandlesResponse`) returns one asset's stored candles plus metadata. The asset row (`persistence.Asset`) already carries everything needed to describe the data source: `provider`, `venue` and `tradingviewRef`. Today the endpoint exposes this only indirectly, through `tradingviewUrl`, which `shared.TradingViewUrl.generateUrl` builds as:

- `EXCHANGE` venue: the verified `tradingviewRef` verbatim (e.g. `NASDAQ:AAPL`), or no URL when there is no ref.
- any other venue: `provider.name() + ":" + symbol` (with `USDT` appended if missing, and `.P` for `FUTURES`).

What ingestion actually sends to each source (checked in `ingestion/`):

| Venue (routing key) | Client | Symbol sent |
|---|---|---|
| `MEXC` | `MexcMarketDataProvider` | `asset.symbol()` verbatim (already the exact MEXC ticker, e.g. `AAPLONUSDT`) |
| `SPOT` / `FUTURES` | `BinanceMarketDataProvider` | `normalizeSymbol(asset.symbol())`: strip `/` and `-`, upper-case, append `USDT` unless present. Same for spot and futures, with no `.P` (that is a TradingView-only suffix) |
| `EXCHANGE` | `TiingoMarketDataProvider` | `asset.symbol()` verbatim (URL-encoded only for transport, e.g. `BRK-A`) |

`CandleIngestionService` picks the client by `asset.venue()` (`providersByVenue`), not by `asset.provider()`. So the provider-facing symbol is a function of venue.

The `api` package currently depends on `shared` (for `TradingViewUrl`) but not on `ingestion`.

## Goals / Non-Goals

**Goals:**
- Add `exchange` and `source { provider, venue, symbol }` to the candles response, without changing any existing field.
- Make it impossible for `exchange` to disagree with the prefix inside `tradingviewUrl`.
- Make it impossible for `source.symbol` to disagree with what ingestion sends.

**Non-Goals:**
- Exposing source/venue on `/api/v1/symbols`, signals or briefings.
- Any live/streaming endpoint, or proxying the source's live API.
- Changing ingestion behaviour, the database, or fixing the TradingView symbol spelling (see Risks).

## Decisions

### D1. `exchange` derivation lives in `TradingViewUrl`, and `generateUrl` uses it

Add `public static String exchange(Provider provider, AssetVenue venue, String tradingviewRef)` to `shared.TradingViewUrl`:
- null `provider` or `venue` → `null`
- `EXCHANGE` → `null` if the ref is null/blank or has no `:`, else the text before the first `:`
- otherwise → `provider.name()`

`generateUrl`'s non-EXCHANGE branch builds its prefix from `exchange(...)` instead of calling `provider.name()` itself. The EXCHANGE branch keeps using the full ref (its prefix is by definition what `exchange` returns). The two can then only change together.

*Alternative considered:* parse the prefix out of the generated URL with `watchlistSymbol`. Rejected. It is null whenever the URL is null (e.g. a null timeframe), and it round-trips through URL encoding for no benefit.

### D2. Provider-facing symbol: one helper in `shared`, used by both ingestion and the API

Add `shared.ProviderSymbol.forVenue(AssetVenue venue, String symbol)`:
- `SPOT`, `FUTURES` → Binance normalization (the current body of `BinanceMarketDataProvider.normalizeSymbol`, moved here)
- `MEXC`, `EXCHANGE` → `symbol` unchanged

`BinanceMarketDataProvider.normalizeSymbol` delegates to it (or its callers switch to the helper), so the bytes Binance ingestion sends and `source.symbol` come from the same method. This moves code without changing behaviour, so the existing `BinanceMarketDataProviderTest` normalization cases must still pass unchanged.

The helper switches on **venue**, the same key ingestion routes on. The `switch` is exhaustive over `AssetVenue`, so adding a venue fails compilation until its symbol rule is decided.

*Alternatives considered:*
- Return `asset.symbol()` for everything. Rejected: it is wrong for any Binance asset stored without the `USDT` suffix, and the request explicitly asks for what is actually sent.
- Put the helper in `ingestion` and import it from `api`. Rejected: it adds an `api → ingestion` dependency the codebase doesn't have today. `shared` is already the common home (`TradingViewUrl`, the enums).
- Add a method to the `MarketDataProvider` interface and look up the provider instance in the handler. Rejected: the handler would need the provider instances wired in, which is heavier than a pure function for a static rule.

### D3. Response shape

`CandlesResponse` gains, after `timeframe` and before `tradingviewUrl`:
- `String exchange`: nullable, always serialised (explicit `null`, not omitted, matching `tradingviewUrl`'s behaviour)
- `Source source`: nested `record Source(Provider provider, AssetVenue venue, String symbol)`, all non-null. `source` itself is required non-null in the compact constructor.

Enums serialise as their names, as `assetClass` already does. Record component order sets JSON field order, which is cosmetic for clients but keeps the response readable. The only constructor caller is `CandlesHandler.toResponse`.

### D4. Documentation

The `@OpenApi` description on `getCandles` gains a short paragraph on `exchange` (display label; tradingviewRef prefix for real equities, else provider; null when no verified ref) and `source` (`symbol` is the provider-native ticker for subscribing to that source's own live API, not the TradingView spelling; the forming candle from such a feed is the client's to draw and never stored by Columbo). The `CandlesResponse` Javadoc `@param` list documents both fields. The OpenAPI annotations are this module's only API docs: no standalone markdown API reference exists for `java25-no-spring`.

## Risks / Trade-offs

- **TradingView spelling vs ingestion spelling diverge slightly for Binance** → `generateUrl` appends `USDT` but doesn't strip `-`/`/` or upper-case, whereas ingestion does. Pre-existing and out of scope. This change keeps `source.symbol` tied to ingestion and `exchange` tied to the URL prefix, so neither field inherits the other's quirk. Noted for a possible follow-up.
- **`exchange` for EXCHANGE venue without a ref is null** → intentional: a guessed exchange would be worse than none (the same reasoning `generateUrl` documents). Clients fall back to `source.provider` for a label if they need one.
- **MEXC tokenized equities show `exchange: "MEXC"`, not NASDAQ** → correct: the prices are MEXC's token prices, not the underlying listing.
- **The provider-native symbol doesn't guarantee that live-API subscription works** (e.g. MEXC websocket channels may want a different case or format than REST klines) → `source.symbol` is defined as what ingestion's REST call sends. Any further mapping a live feed needs belongs to the client and its source's docs.

## Migration Plan

Additive JSON fields only; no DB migration, no config. Deploy as usual; rollback is a plain revert. Clients that ignore unknown fields are unaffected.

## Open Questions

None blocking.
