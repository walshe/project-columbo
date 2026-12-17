package walshe.projectcolumbo.supertrend.shared;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ProviderSymbolTest {

    @Test
    void mexcSymbolIsSentVerbatim() {
        assertThat(ProviderSymbol.forVenue(AssetVenue.MEXC, "BTCUSDT")).isEqualTo("BTCUSDT");
        assertThat(ProviderSymbol.forVenue(AssetVenue.MEXC, "AAPLONUSDT")).isEqualTo("AAPLONUSDT");
    }

    @Test
    void binanceSpotSymbolIsNormalizedAsIngestionSendsIt() {
        assertThat(ProviderSymbol.forVenue(AssetVenue.SPOT, "BTC")).isEqualTo("BTCUSDT");
        assertThat(ProviderSymbol.forVenue(AssetVenue.SPOT, "BTCUSDT")).isEqualTo("BTCUSDT");
        assertThat(ProviderSymbol.forVenue(AssetVenue.SPOT, "btc-usdt")).isEqualTo("BTCUSDT");
        assertThat(ProviderSymbol.forVenue(AssetVenue.SPOT, "btc/usdt")).isEqualTo("BTCUSDT");
    }

    @Test
    void binanceFuturesSymbolGetsUsdtButNoTradingViewDotP() {
        assertThat(ProviderSymbol.forVenue(AssetVenue.FUTURES, "BITO")).isEqualTo("BITOUSDT");
        assertThat(ProviderSymbol.forVenue(AssetVenue.FUTURES, "BITOUSDT")).isEqualTo("BITOUSDT");
    }

    @Test
    void tiingoSymbolIsSentVerbatimNotTradingViewSpelling() {
        assertThat(ProviderSymbol.forVenue(AssetVenue.EXCHANGE, "BRK-A")).isEqualTo("BRK-A");
        assertThat(ProviderSymbol.forVenue(AssetVenue.EXCHANGE, "AAPL")).isEqualTo("AAPL");
    }
}
