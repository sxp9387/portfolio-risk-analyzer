package dev.sumitpaudel.risk.market;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import dev.sumitpaudel.risk.market.PriceProvider.PriceSeries;

class SimulatedPriceProviderTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-09T15:00:00Z"), ZoneOffset.UTC);
    private final SimulatedPriceProvider provider = new SimulatedPriceProvider(clock);

    @Test
    void producesFiveYearsOfWeeklyPricesEndingLastFriday() {
        PriceSeries series = provider.fetchWeekly("VTI");

        assertThat(series.source()).isEqualTo(PriceProvider.DataSource.SIMULATED);
        assertThat(series.points()).hasSize(261);
        assertThat(series.points().get(260).weekEnding()).isEqualTo(LocalDate.of(2026, 12, 4));
        assertThat(series.points()).allSatisfy(p -> {
            assertThat(p.weekEnding().getDayOfWeek()).isEqualTo(DayOfWeek.FRIDAY);
            assertThat(p.adjustedClose()).isPositive();
        });
    }

    @Test
    void isRepeatablePerSymbolAndDiffersAcrossSymbols() {
        assertThat(provider.fetchWeekly("AAPL")).isEqualTo(provider.fetchWeekly("AAPL"));
        assertThat(provider.fetchWeekly("AAPL").points()).isNotEqualTo(provider.fetchWeekly("MSFT").points());
    }
}
