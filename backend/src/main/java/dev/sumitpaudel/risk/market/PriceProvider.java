package dev.sumitpaudel.risk.market;

import java.time.LocalDate;
import java.util.List;

public interface PriceProvider {

    /** Weekly dividend-adjusted closes, oldest first. */
    PriceSeries fetchWeekly(String symbol);

    DataSource source();

    enum DataSource {
        ALPHA_VANTAGE,
        SIMULATED
    }

    record PricePoint(LocalDate weekEnding, double adjustedClose) {
    }

    record PriceSeries(String symbol, List<PricePoint> points, DataSource source) {
    }
}
