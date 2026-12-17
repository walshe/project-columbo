package walshe.projectcolumbo.supertrend.shared;

import java.util.Locale;

/**
 * The ticker ingestion sends to an asset's market-data source - the provider-native spelling a
 * client would also use against that source's own live API (not TradingView's spelling).
 * Keyed by {@link AssetVenue}, the same key ingestion routes on to pick a market-data client.
 */
public final class ProviderSymbol {

    private ProviderSymbol() {
    }

    /**
     * {@code SPOT}/{@code FUTURES} (Binance): strips {@code '/'} and {@code '-'}, upper-cases, and
     * appends {@code USDT} unless already present - no {@code .P}, which is TradingView-only.
     * {@code MEXC} and {@code EXCHANGE} (Tiingo): the stored symbol is already the exact ticker.
     */
    public static String forVenue(AssetVenue venue, String symbol) {
        return switch (venue) {
            case SPOT, FUTURES -> binance(symbol);
            case MEXC, EXCHANGE -> symbol;
        };
    }

    private static String binance(String symbol) {
        String normalized = symbol.replace("/", "").replace("-", "").toUpperCase(Locale.ROOT);
        return normalized.endsWith("USDT") ? normalized : normalized + "USDT";
    }
}
