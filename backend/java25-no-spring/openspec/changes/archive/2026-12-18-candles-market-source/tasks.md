## 1. Shared helpers

- [x] 1.1 Add `TradingViewUrl.exchange(Provider, AssetVenue, String tradingviewRef)` (null provider/venue → null; EXCHANGE → ref prefix before first `:` or null when ref is null/blank/has no `:`; else `provider.name()`)
- [x] 1.2 Refactor `TradingViewUrl.generateUrl` so its non-EXCHANGE prefix comes from `exchange(...)`; existing `TradingViewUrlTest` passes unchanged
- [x] 1.3 Unit tests for `exchange`: MEXC, Binance SPOT, Binance FUTURES, EXCHANGE with ref (`NASDAQ:AAPL` → `NASDAQ`), EXCHANGE without ref (null and blank → null), plus a check that for each non-null `generateUrl` result the decoded `watchlistSymbol` starts with `exchange + ":"`
- [x] 1.4 Add `shared.ProviderSymbol.forVenue(AssetVenue, String)` with an exhaustive switch: SPOT/FUTURES → Binance normalization (moved from `BinanceMarketDataProvider.normalizeSymbol`); MEXC/EXCHANGE → unchanged
- [x] 1.5 Make `BinanceMarketDataProvider` use `ProviderSymbol.forVenue` for the symbol it sends (delegate `normalizeSymbol` or replace its call sites); existing `BinanceMarketDataProviderTest` normalization cases pass unchanged
- [x] 1.6 Unit tests for `ProviderSymbol.forVenue`, one per provider/venue: MEXC `BTCUSDT` → `BTCUSDT` and `AAPLONUSDT` → `AAPLONUSDT`; SPOT `BTC` → `BTCUSDT` and `btc-usdt` → `BTCUSDT`; FUTURES `BITO` → `BITOUSDT` (no `.P`); EXCHANGE `BRK-A` → `BRK-A`

## 2. Response and handler

- [x] 2.1 Add `String exchange` and nested `record Source(Provider provider, AssetVenue venue, String symbol)` to `CandlesResponse` (after `timeframe`, before `tradingviewUrl`); require `source` non-null; document both in the record Javadoc
- [x] 2.2 Populate both in `CandlesHandler.toResponse` from the loaded `Asset`: `TradingViewUrl.exchange(asset.provider(), asset.venue(), asset.tradingviewRef())` and `new Source(asset.provider(), asset.venue(), ProviderSymbol.forVenue(asset.venue(), asset.symbol()))`
- [x] 2.3 Extend the `@OpenApi` description of `GET /api/v1/candles` to explain `exchange` (derivation, nullability) and `source` (`symbol` is the provider-native ticker for that source's live API, not the TradingView spelling)

## 3. Integration tests

- [x] 3.1 `CandlesHandlerIntegrationTest`: candles for a MEXC asset return `exchange: "MEXC"` and `source: {provider: MEXC, venue: MEXC, symbol: <asset symbol>}`
- [x] 3.2 `CandlesHandlerIntegrationTest`: an EXCHANGE/TIINGO asset with `tradingviewRef` `NASDAQ:AAPL` returns `exchange: "NASDAQ"` and `source.provider: "TIINGO"`; one without a ref returns `exchange: null` (key present, not omitted), `tradingviewUrl: null`, and the full `source` (`{provider: TIINGO, venue: EXCHANGE, symbol: <asset symbol>}`), not just a non-null object
- [x] 3.3 Assert existing fields (`symbol`, `name`, `assetClass`, `timeframe`, `tradingviewUrl`, `hasMore`, `candles`, freshness) keep their values in the updated tests
- [x] 3.4 OpenAPI test (if one already covers `/api/v1/candles`): description mentions `exchange` and `source`

## 4. Verify

- [x] 4.1 Run the full `java25-no-spring` test suite green
- [x] 4.2 Run the app locally and spot-check `GET /api/v1/candles?symbol=BTCUSDT&timeframe=D1` shows the example `exchange`/`source` (confirmed working by the maintainer, 2026-12-18)
